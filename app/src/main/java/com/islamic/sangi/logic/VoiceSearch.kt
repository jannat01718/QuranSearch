package com.islamic.sangi.logic

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.islamic.sangi.R

/** HTML voice-search `candidates(q)`: filler words, Arabic prefixes / aliases and progressive trimming of a spoken query. */
object VoiceQuery {
    private val FILL: Set<String> = ("কোথায় আছে কি কী কিভাবে কীভাবে পড়ো পড়ুন পড় পড়ে শোনাও শোনান শুনাও দেখাও দেখান দেখি খুঁজো খুঁজুন খোঁজো " +
        "খুঁজে খুজে দাও দিন চাই চালাও করো করুন বলো বলুন সম্পর্কে নিয়ে বিষয়ে এর একটা একটি আমাকে আমার আমি প্লিজ সার্চ ওপেন").split(" ").toSet()

    private val EN_FILL: Set<String> = ("show me find search read play recite open please where is are what does say says about " +
        "verse verses ayah ayahs the a an i want to tell can you").split(" ").toSet()

    private val AR_ALIAS_EN = mapOf(
        "اية الكرسي" to "ayatul kursi", "ايه الكرسي" to "ayatul kursi", "الكرسي" to "ayatul kursi", "كرسي" to "ayatul kursi",
        "الصلاه" to "salah", "صلاه" to "salah", "الصلوه" to "salah",
        "الزكاه" to "zakah", "زكاه" to "zakah",
    )

    private val AR_PRE = setOf("سوره", "اية", "ايه")
    private val AR_ALIAS = mapOf(
        "اية الكرسي" to "আয়াতুল কুরসি", "ايه الكرسي" to "আয়াতুল কুরসি", "الكرسي" to "আয়াতুল কুরসি", "كرسي" to "আয়াতুল কুরসি",
        "الصلاه" to "সালাত", "صلاه" to "সালাত", "الصلوه" to "সালাত",
        "الزكاه" to "যাকাত", "زكاه" to "যাকাত",
    )

    private val arMarks = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val arAlef = Regex("[\\u0622\\u0623\\u0625\\u0671]")
    private val punct = Regex("[।?!,.;:\"'\u201C\u201D\u2018\u2019]")
    private val spaces = Regex("\\s+")
    private val arabic = Regex("[\\u0600-\\u06FF]")

    /** HTML arN: Arabic letters without marks, alef and ta-marbuta / alef-maqsura folded. */
    private fun arN(t: String): String = t.replace(arMarks, "").replace(arAlef, "\u0627").replace('\u0629', '\u0647').replace('\u0649', '\u064A')

    fun candidates(q: String): List<String> {
        val english = !AppLang.isBn
        val alias = if (english) AR_ALIAS_EN else AR_ALIAS
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        fun add(c: String) {
            val s = c.replace(spaces, " ").trim()
            if (s.isNotEmpty() && seen.add(s) && out.size < 9) out += s
        }
        val base = q.replace(punct, " ").replace(spaces, " ").trim()
        var words = base.split(" ")
        if (arabic.containsMatchIn(base)) {
            add(q.trim())
            alias[arN(base)]?.let(::add)
            words = words.filter { arN(it) !in AR_PRE }
            alias[arN(words.joinToString(" "))]?.let(::add)
        } else {
            words = words.filter { if (english) it.lowercase() !in EN_FILL else it !in FILL }
            add(words.joinToString(" "))
            add(q.trim())
        }
        add(words.joinToString(" "))
        for (i in 1 until words.size) add(words.take(words.size - i).joinToString(" "))
        for (i in 1 until words.size) add(words.drop(i).joinToString(" "))
        return out
    }
}

enum class VoiceMode { Idle, Live, Processing, Searching, Error }

/**
 * HTML voice sheet engine (`start` / `stop` / onresult / onerror). Android [SpeechRecognizer] instead of the browser one.
 * Needs the RECORD_AUDIO permission (the sheet asks for it).
 *
 * Flow: listening -> (end of speech) processing -> final result -> a [SUBMIT_DELAY_MS] countdown ([countdown] 1f..0f) ->
 * [onSubmit] with the best guess and the other guesses ([alternatives]). The person can cancel the countdown, edit the text
 * or tap "খুঁজুন" at once. If no final result comes within [RESULT_TIMEOUT_MS] the partial text is used.
 */
class VoiceController(private val ctx: Context, private val onSubmit: (String) -> Unit) {
    companion object {
        const val SUBMIT_DELAY_MS = 1800L
        const val RESULT_TIMEOUT_MS = 8000L
        const val SILENCE_MS = 1100L
    }

    var mode by mutableStateOf(VoiceMode.Idle)
        private set
    @StringRes
    var message by mutableStateOf(R.string.vs_idle)
        private set
    /** What was heard (also what the text field shows). */
    var text by mutableStateOf("")

    /** Other guesses of the engine (the first one is [text]); the sheet shows them as chips to fix a misheard word. */
    var alternatives by mutableStateOf<List<String>>(emptyList())
        private set

    /** 1f -> 0f while the auto-search countdown runs, null when no countdown is running. */
    var countdown by mutableStateOf<Float?>(null)
        private set

    /** True when the mic permission was refused for good (the sheet then shows a "settings" button). */
    var needSettings by mutableStateOf(false)
        private set

    /** The voice language of the app language: Bengali or English. The other choice is always Arabic. */
    val appVoice: String = if (AppLang.isBn) "bn-BD" else "en-US"

    var lang: String = prefs().getString("lang", null).let { if (it == "ar-SA") "ar-SA" else appVoice }
        private set

    val supported: Boolean = SpeechRecognizer.isRecognitionAvailable(ctx)

    private var rec: SpeechRecognizer? = null
    private var sent = false
    private var lastDenied = false
    private val main = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val left = deadline - SystemClock.uptimeMillis()
            if (left <= 0) {
                countdown = null
                fire()
            } else {
                countdown = (left.toFloat() / SUBMIT_DELAY_MS).coerceIn(0f, 1f)
                main.postDelayed(this, 40)
            }
        }
    }
    private var deadline = 0L

    private fun prefs() = ctx.getSharedPreferences("voice_search", Context.MODE_PRIVATE)

    fun setLang(l: String) {
        lang = l
        prefs().edit().putString("lang", l).apply()
    }

    private fun set(m: VoiceMode, @StringRes msg: Int) {
        mode = m
        message = msg
    }

    fun reset() {
        stop()
        text = ""
        alternatives = emptyList()
        countdown = null
        needSettings = false
        lastDenied = false
        if (supported) set(VoiceMode.Idle, R.string.vs_idle) else set(VoiceMode.Error, R.string.vs_nosup)
    }

    /** [permanent] = the system will not ask again (the sheet then offers the app settings). */
    fun denied(permanent: Boolean = false) {
        lastDenied = true
        needSettings = permanent
        set(VoiceMode.Error, R.string.vs_denied)
    }

    /** The person typed in the box: stop listening and the countdown, keep the text. */
    fun typed() {
        cancelCountdown()
        if (rec != null) {
            stop()
            if (!lastDenied) set(VoiceMode.Idle, R.string.vs_idle)
        } else if (mode == VoiceMode.Searching || mode == VoiceMode.Processing) {
            set(VoiceMode.Idle, R.string.vs_idle)
        }
    }

    /** "বাতিল": stop the auto-search, keep the text so it can be fixed or searched by hand. */
    fun cancelCountdown() {
        main.removeCallbacks(tick)
        main.removeCallbacks(timeout)
        countdown = null
        sent = true // a late result of the old recognizer must not start it again
        if (mode == VoiceMode.Searching) set(VoiceMode.Idle, R.string.vs_idle)
    }

    /** Take another guess of the engine as the text; the person then searches by hand. */
    fun pick(alt: String) {
        cancelCountdown()
        text = alt
    }

    /** The countdown ended: stop the engine and hand the text over. */
    private fun fire() {
        val t = text.trim()
        if (t.isEmpty()) return
        main.removeCallbacks(timeout)
        sent = true
        stopEngineOnly()
        onSubmit(t)
    }

    private fun startCountdown() {
        main.removeCallbacks(tick)
        deadline = SystemClock.uptimeMillis() + SUBMIT_DELAY_MS
        countdown = 1f
        set(VoiceMode.Searching, R.string.vs_search)
        main.postDelayed(tick, 40)
    }

    /** No final result in time: use what was heard so far, or say nothing was heard. */
    private val timeout = Runnable {
        if (mode != VoiceMode.Live && mode != VoiceMode.Processing) return@Runnable
        stopEngineOnly()
        if (text.trim().isNotEmpty()) {
            sent = true
            startCountdown()
        } else {
            set(VoiceMode.Error, R.string.vs_nospeech)
        }
    }

    private fun stopEngineOnly() {
        val r = rec
        rec = null
        if (r != null) {
            try { r.cancel() } catch (_: Exception) {}
            try { r.destroy() } catch (_: Exception) {}
        }
    }

    fun toggle() {
        if (mode == VoiceMode.Live && rec != null) {
            set(VoiceMode.Processing, R.string.vs_process)
            rec?.stopListening()
        } else start()
    }

    private var retries = 0

    fun start(keepRetries: Boolean = false) {
        if (!keepRetries) retries = 0
        if (!supported) {
            set(VoiceMode.Error, R.string.vs_nosup)
            return
        }
        stop()
        sent = false
        lastDenied = false
        needSettings = false
        alternatives = emptyList()
        countdown = null
        val me = try { SpeechRecognizer.createSpeechRecognizer(ctx) } catch (_: Throwable) { null }
        if (me == null) {
            set(VoiceMode.Error, R.string.vs_fail)
            return
        }
        rec = me
        me.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (rec !== me) return
                text = ""
                set(VoiceMode.Live, R.string.vs_listen)
                main.removeCallbacks(timeout)
                main.postDelayed(timeout, RESULT_TIMEOUT_MS + 6000) // nobody speaks: the engine's own no-speech error comes first
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            /** Speech is over: say so at once, and wait for the final result no longer than [RESULT_TIMEOUT_MS]. */
            override fun onEndOfSpeech() {
                if (rec !== me || mode != VoiceMode.Live) return
                set(VoiceMode.Processing, R.string.vs_process)
                main.removeCallbacks(timeout)
                main.postDelayed(timeout, RESULT_TIMEOUT_MS)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                if (rec !== me) return
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (t.isNotEmpty()) text = t
            }

            override fun onResults(results: Bundle?) {
                if (rec !== me) return
                main.removeCallbacks(timeout)
                val all = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val t = all.firstOrNull().orEmpty()
                if (t.isEmpty()) {
                    // a partial text may still be on screen: use it instead of saying "nothing heard"
                    if (text.trim().isNotEmpty() && !sent) { sent = true; startCountdown() }
                    else set(VoiceMode.Error, R.string.vs_nospeech)
                    return
                }
                text = t
                alternatives = all.drop(1).take(4)
                if (!sent) {
                    sent = true
                    startCountdown()
                }
            }

            override fun onError(error: Int) {
                if (rec !== me) return
                main.removeCallbacks(timeout)
                val heard = text.trim()
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // something was heard before the engine gave up: keep it, let the person fix or search it
                        if (heard.isNotEmpty() && !sent) {
                            sent = true
                            stopEngineOnly()
                            startCountdown()
                            return
                        }
                        R.string.vs_nospeech
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { lastDenied = true; needSettings = true; R.string.vs_denied }
                    SpeechRecognizer.ERROR_AUDIO -> R.string.vs_audio
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> R.string.vs_network
                    12, 13 -> R.string.vs_lang // ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE (API 31)
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        // the old session is still closing (fast language switch): try once more shortly
                        if (retries < 2) {
                            retries++
                            stopEngineOnly()
                            main.postDelayed({ if (mode != VoiceMode.Searching) start(keepRetries = true) }, 350)
                            return
                        }
                        R.string.vs_busy
                    }
                    SpeechRecognizer.ERROR_CLIENT -> {
                        // the service dropped us (seen on MIUI): do not hang on "listening" - retry once, else show the error
                        if (rec === me && !sent && retries < 1) {
                            retries++
                            stopEngineOnly()
                            main.postDelayed({ start(keepRetries = true) }, 250)
                            return
                        }
                        R.string.vs_fail
                    }
                    else -> R.string.vs_fail
                }
                set(VoiceMode.Error, msg)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // stop quickly after the person goes quiet (the engine's default can be several seconds in Bangla)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 500L)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        try {
            me.startListening(intent)
        } catch (_: Throwable) {
            set(VoiceMode.Error, R.string.vs_fail)
        }
    }

    /** HTML stop(): abort and forget the recognizer (late callbacks of the old one are ignored). */
    fun stop() {
        main.removeCallbacksAndMessages(null)
        countdown = null
        stopEngineOnly()
        if (mode == VoiceMode.Live || mode == VoiceMode.Processing || mode == VoiceMode.Searching) mode = VoiceMode.Idle
    }
}
