package com.islamic.sangi.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.wifi.WifiManager
import android.util.Log
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.islamic.sangi.logic.AdhanPlayer
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ======================================================================
// AudioScreen: PART 2 - PAGE LOGIC (engine, view model, state; formerly logic/AudioPage.kt)
// ======================================================================
// ======================================================================
// QuranAudio
// ======================================================================
/**
 * What the Quran Audio page shows. Mirrors the HTML state object `st` plus the facts read from the `<audio>` element.
 *
 *  - [reciter] = index in [AudioReciters.all], [surah] = 1..114 (both are saved, HTML `aqState`).
 *  - [hasSource] = HTML `A.getAttribute("src")`: a surah was opened at least once.
 *  - [playing] = HTML `!A.paused && !A.ended`. It is also true while the file is still loading and about to start.
 *  - [loading] = the spinner on the play buttons (HTML `ld`).
 *  - [bad] = HTML `bad`: no server could play it ("Can't play").
 *  - [hiddenReciters] = HTML `c.x`: reciters the mp3quran API has no recording for.
 *  - [shuffle] / [speed] = HTML `st.shuf` / `st.spd` (saved). [favorites] = HTML `FV` (surah numbers, in the order added),
 *    [mark] = HTML `MK` (the one saved place). The buttons for them are on the Home player.
 *  - [apiRev] counts how often the API answer changed the addresses (row durations are looked up again then, HTML `times()`).
 */
data class AudioState(
    val reciter: Int = 0,
    val surah: Int = 1,
    val repeat: Boolean = false,
    val hasSource: Boolean = false,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val bad: Boolean = false,
    val hiddenReciters: Set<Int> = emptySet(),
    val shuffle: Boolean = false,
    val speed: Float = 1f,
    val favorites: List<Int> = emptyList(),
    val mark: AudioMark? = null,
    val apiRev: Int = 0,
)

/** HTML `MK`: surah [n], reciter index [r], second [t] where the person put the bookmark. */
data class AudioMark(val n: Int, val r: Int, val t: Int)

/** Position and length of the file that is open, in milliseconds (0 = unknown). Used by the player bar. */
data class AudioProgress(val positionMs: Int = 0, val durationMs: Int = 0)

/**
 * Android side of js/14-quran-audio.js: the hidden `<audio id="aqAudio">` and everything that drives it.
 *
 * App-wide object (not per screen) so the recitation keeps playing while the person moves between pages, and so the
 * Home player can use it later. Call everything from the main thread (UI and ViewModels do).
 *
 * Covers: reciter / surah state and its saving, mp3quran API lookup, URL list with fallback server, play / pause,
 * previous / next, repeat, seek, auto-advance, retry on errors, one-sound-at-a-time with the adhan, speed, shuffle,
 * favorites, bookmark, remembered surah durations ([AudioDurations]), audio focus, the notification + background
 * service ([QuranAudioService]), and retry when the network is back.
 */
object QuranAudio {
    private const val PREFS = "quran_audio"
    private const val API_URL = "https://www.mp3quran.net/api/v3/reciters?language=eng"

    /** A file that is not ready after this long counts as an error (next address, then "Can't play"). */
    private const val PREPARE_TIMEOUT_MS = 30_000L

    /** How often the same address is tried again after the stream breaks; refilled after [TRIES_RESET_MS] of good playing. */
    private const val MAX_SAME_URL_TRIES = 2
    private const val TRIES_RESET_MS = 10_000

    /** HTML `SPD`: the speed button goes through these in this order. */
    val SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.75f)
    private val apiHost = Regex("^https://[\\w.-]*mp3quran\\.net/")
    private val murattal = Regex("murattal", RegexOption.IGNORE_CASE)
    private val hafs = Regex("hafs", RegexOption.IGNORE_CASE)
    private val mujawwad = Regex("mujawwad", RegexOption.IGNORE_CASE)

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val attrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var app: Context? = null

    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(AudioProgress())
    val progress: StateFlow<AudioProgress> = _progress.asStateFlow()

    private var player: MediaPlayer? = null
    private var prepared = false
    private var lastPos = 0

    /** Position where the file was last (re)opened: the retry budget refills once playing has moved [TRIES_RESET_MS] past it. */
    private var retryBase = 0

    /** HTML `U` (the urls of the open surah), `ui` (which one is in use), `tries`. */
    private var urls: List<String> = emptyList()
    private var ui = 0
    private var tries = 0

    /** HTML `gt`: a newer go() makes an older, still waiting one give up. */
    private var gen = 0

    /** HTML `pend` (start here, ms), `pf` (start at this fraction, used when the reciter changes), `rs` (resume point after "Can't play"). */
    private var pend = 0
    private var pf = 0f
    private var rs = 0

    /** True when the file should start as soon as it is ready (HTML: play() was called). */
    private var wantPlay = true

    private var apiJob: Job? = null
    private var apiLoaded = false
    private var apiT = 0L

    /** Audio focus (HTML has none; a native app must not talk over other apps' sound). */
    private var focusRequest: AudioFocusRequest? = null

    /** True when a pause was caused by a transient focus loss (another app's short sound), not by the person. */
    private var pausedByFocus = false

    /** Keeps Wi-Fi at full speed while a recitation plays with the screen off (the wake lock only keeps the CPU awake). */
    private var wifiLock: WifiManager.WifiLock? = null

    @Suppress("DEPRECATION")
    private fun holdWifi(on: Boolean) {
        try {
            if (on) {
                if (wifiLock == null) {
                    val wm = app?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "quran_audio").apply { setReferenceCounted(false) }
                }
                if (wifiLock?.isHeld == false) wifiLock?.acquire()
            } else if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        } catch (e: Exception) {
            // no Wi-Fi service / permission: playback goes on without the lock
            Log.w("QuranAudio", "no Wi-Fi service / permission: playback goes on without the lock", e)
        }
    }
    /** Headphones / Bluetooth leaving: pause instead of letting the recitation jump out of the speaker. */
    private var noisyRegistered = false
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && _state.value.playing) pause()
        }
    }

    private fun watchNoisy(on: Boolean) {
        val a = app ?: return
        try {
            if (on && !noisyRegistered) {
                a.registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
                noisyRegistered = true
            } else if (!on && noisyRegistered) {
                a.unregisterReceiver(noisyReceiver)
                noisyRegistered = false
            }
        } catch (e: Exception) {
            Log.w("QuranAudio", "becoming-noisy receiver could not be changed", e)
        }
    }

    /** Everything that must be held only while sound is (about to be) playing: Wi-Fi lock and the headphone watcher. */
    private fun holdPlayback(on: Boolean) {
        holdWifi(on)
        watchNoisy(on)
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByFocus = false
                pauseInternal(abandon = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.playing) {
                    pausedByFocus = true
                    pauseInternal(abandon = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try { player?.setVolume(0.25f, 0.25f) } catch (e: Exception) { /* ignore */ }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try { player?.setVolume(1f, 1f) } catch (e: Exception) { /* ignore */ }
                if (pausedByFocus) {
                    pausedByFocus = false
                    play()
                }
            }
        }
    }

    // ---------------------------------------------------------------- start up

    /** Reads the saved state (HTML `aqState` and `aqApi`). Safe to call more than once. */
    fun attach(c: Context) {
        if (app != null) return
        val a = c.applicationContext
        app = a
        AudioDurations.attach(a)
        val sp = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var r = sp.getInt("r", 0)
        if (r !in AudioReciters.all.indices) r = 0
        var n = sp.getInt("n", 1)
        if (n !in 1..114) n = 1
        try {
            val o = JSONObject(sp.getString("api", "{}") ?: "{}")
            AudioReciters.all.forEachIndexed { i, rc ->
                val v = o.optString(i.toString(), "")
                if (apiHost.containsMatchIn(v)) rc.api = v
            }
        } catch (e: Exception) {
            // a damaged value is ignored, like the HTML try / catch
            Log.w("QuranAudio", "a damaged value is ignored, like the HTML try / catch", e)
        }
        val fav = ArrayList<Int>()
        try {
            val arr = JSONArray(sp.getString("fav", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val v = arr.optInt(i, 0)
                if (v in 1..114 && v !in fav) fav.add(v)
            }
        } catch (e: Exception) {
            // a damaged list is ignored
            Log.w("QuranAudio", "a damaged list is ignored", e)
        }
        var mark: AudioMark? = null
        try {
            val o = JSONObject(sp.getString("mark", "") ?: "")
            val mn = o.optInt("n", 0)
            val mr = o.optInt("r", -1)
            val mt = o.optInt("t", -1)
            if (mn in 1..114 && mr in AudioReciters.all.indices && mt >= 0) mark = AudioMark(mn, mr, mt)
        } catch (e: Exception) {
            // no bookmark, or a damaged one (HTML: MK = null)
            Log.w("QuranAudio", "no bookmark, or a damaged one (HTML: MK = null)", e)
        }
        val spd = sp.getFloat("spd", 1f)
        _state.value = AudioState(
            reciter = r, surah = n, repeat = sp.getBoolean("rep", false),
            shuffle = sp.getBoolean("shuf", false), speed = if (spd in SPEEDS) spd else 1f,
            favorites = fav, mark = mark,
        )
    }

    private fun save() {
        val s = _state.value
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putInt("r", s.reciter)?.putInt("n", s.surah)?.putBoolean("rep", s.repeat)
            ?.putBoolean("shuf", s.shuffle)?.putFloat("spd", s.speed)?.apply()
    }

    // ---------------------------------------------------------------- addresses

    /** HTML `urls(n)`: the api server first (when it differs), then the fixed one. */
    fun urlsFor(n: Int, reciter: Int = _state.value.reciter): List<String> {
        loadApi()
        return buildUrls(n, reciter)
    }

    /** Same list, but never asks the API: safe to call while the screen is being drawn. */
    fun peekUrls(n: Int, reciter: Int = _state.value.reciter): List<String> = buildUrls(n, reciter)

    private fun buildUrls(n: Int, reciter: Int): List<String> {
        val c = AudioReciters.all[reciter]
        val file = n.toString().padStart(3, '0') + ".mp3" // never String.format: some locales use other digits
        val api = c.api
        val bases = if (api != null && api != c.fallback) listOf(api, c.fallback) else listOf(c.fallback)
        return bases.filterNotNull().map { it + file }
    }

    /** HTML `loadApi()`: asks the mp3quran API once (again after 15 s if it failed) which servers have each reciter. */
    private fun loadApi(): Job? {
        apiJob?.let { if (it.isActive) return it }
        if (apiLoaded) return null
        if (System.currentTimeMillis() - apiT < 15_000L) return null
        apiT = System.currentTimeMillis()
        val job = scope.launch {
            try {
                val json = withContext(Dispatchers.IO) { JSONObject(download(API_URL)) }
                applyApi(json)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // HTML: apiReq = null, so a later call may try again
                Log.w("QuranAudio", "HTML: apiReq = null, so a later call may try again", e)
            }
        }
        apiJob = job
        return job
    }

    private fun download(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode !in 200..299) throw IOException("api")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun applyApi(j: JSONObject) {
        // an answer without a reciter list is a failed answer: apiLoaded stays false, so a later call asks again
        val list = j.optJSONArray("reciters")
        if (list == null || list.length() == 0) throw IOException("api: no reciters")
        for (i in 0 until list.length()) {
            val x = list.optJSONObject(i) ?: continue
            val name = x.optString("name", "")
            val moshaf = x.optJSONArray("moshaf") ?: continue
            for (c in AudioReciters.all) {
                if (!c.matches(name)) continue
                for (k in 0 until moshaf.length()) {
                    val m = moshaf.optJSONObject(k) ?: continue
                    val server = m.optString("server", "")
                    if (m.optInt("surah_total", 0) != 114 || server.isEmpty()) continue
                    val base = if (server.endsWith("/")) server else "$server/"
                    // https + mp3quran.net only: the same rule the saved value must pass in attach()
                    if (!apiHost.containsMatchIn(base)) continue
                    val mn = m.optString("name", "")
                    val score = (if (murattal.containsMatchIn(mn)) 2 else 0) +
                        (if (hafs.containsMatchIn(mn)) 1 else 0) -
                        (if (mujawwad.containsMatchIn(mn)) 3 else 0)
                    if (score > (c.score ?: -9)) {
                        c.score = score
                        c.api = base
                    }
                }
            }
        }
        apiLoaded = true
        val saved = JSONObject()
        val hidden = HashSet<Int>()
        AudioReciters.all.forEachIndexed { i, c ->
            c.api?.let { saved.put(i.toString(), it) }
            c.unavailable = c.api == null && c.fallback == null
            if (c.unavailable) hidden.add(i)
        }
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString("api", saved.toString())?.apply()
        _state.update { s ->
            s.copy(hiddenReciters = hidden, reciter = if (s.reciter in hidden) 0 else s.reciter, apiRev = s.apiRev + 1)
        }
        save()
    }

    // ---------------------------------------------------------------- what the buttons do

    /** HTML `tog()`: the play / pause button (also the hero button and the row of the surah that is open). */
    fun toggle() {
        val s = _state.value
        when {
            s.bad -> {
                apiT = 0L
                go(s.surah, true, rs)
            }
            !s.hasSource -> go(s.surah, true, markStartMs(s))
            s.playing -> pause()
            else -> play()
        }
    }

    /** HTML `go(n, auto, at)`: open surah [n]; [auto] = start playing; [at] = start position in ms. */
    fun go(n: Int, auto: Boolean = true, at: Int = 0) {
        val k = ++gen
        _state.update { it.copy(surah = n, bad = false) }
        pf = 0f
        save()
        urls = urlsFor(n)
        ui = 0
        pend = if (at > 0) at else 0
        if (urls.isNotEmpty()) {
            start(auto)
            return
        }
        // no address yet: the reciter has no fixed server and the API has not answered
        release()
        holdPlayback(false)
        _state.update { it.copy(hasSource = false, playing = false, loading = auto) }
        val job = loadApi()
        scope.launch {
            job?.join()
            if (k != gen) return@launch
            urls = urlsFor(n)
            if (urls.isNotEmpty()) {
                start(auto)
            } else {
                rs = if (at > 0) at else 0
                _state.update { it.copy(bad = true, loading = false) }
            }
        }
    }

    /** HTML `step(d, wrap)`. */
    fun step(d: Int, wrap: Boolean) {
        var n = _state.value.surah + d
        if (_state.value.shuffle && d > 0) {
            // HTML: a random surah, never the one that is open
            do {
                n = 1 + Random.nextInt(114)
            } while (n == _state.value.surah)
        }
        if (n < 1 || n > 114) {
            if (!wrap) return
            n = (n + 113) % 114 + 1
        }
        go(n, true)
    }

    /** HTML `nav(d)`: Previous restarts the surah when more than 3 s have played. */
    fun nav(d: Int) {
        if (d < 0 && _state.value.hasSource && currentPos() > 3000) {
            seekTo(0)
            return
        }
        step(d, true)
    }

    fun toggleRepeat() {
        val v = !_state.value.repeat
        _state.update { it.copy(repeat = v) }
        try {
            player?.isLooping = v
        } catch (e: Exception) {
            // player in a state that cannot loop: the new value is used when the next file opens
            Log.w("QuranAudio", "player in a state that cannot loop: the new value is used when the next file opens", e)
        }
        save()
    }

    /** HTML chip click: another reciter. A surah that is open continues at the same fraction, with the new voice. */
    fun selectReciter(i: Int) {
        val s = _state.value
        if (i == s.reciter || i !in AudioReciters.all.indices) return
        val was = s.playing || s.bad
        val p = _progress.value
        val f = if (p.durationMs > 0) p.positionMs.toFloat() / p.durationMs else 0f
        _state.update { it.copy(reciter = i) }
        save()
        if (s.hasSource) {
            go(s.surah, was)
            pf = f
        }
    }

    /** HTML `tog()` when nothing is open yet: continue at the bookmark when it is this surah of this reciter. */
    private fun markStartMs(s: AudioState): Int {
        val m = s.mark
        return if (m != null && m.n == s.surah && m.r == s.reciter) m.t * 1000 else 0
    }

    /** HTML shuffle button. */
    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
        save()
    }

    /** HTML speed button: next value of [SPEEDS]. A file that is playing changes speed at once. */
    fun cycleSpeed() {
        val cur = _state.value.speed
        val v = SPEEDS[(SPEEDS.indexOf(cur) + 1) % SPEEDS.size]
        _state.update { it.copy(speed = v) }
        save()
        val p = player
        if (p != null && prepared && _state.value.playing) applySpeed(p)
    }

    /**
     * Sets the speed of a player. Called only right after `start()` or while the file plays: on some Android versions
     * changing the speed of a paused MediaPlayer starts it.
     */
    private fun applySpeed(p: MediaPlayer) {
        try {
            p.playbackParams = PlaybackParams().setSpeed(_state.value.speed)
        } catch (e: Exception) {
            // this file / device cannot change speed: it plays at 1x
            Log.w("QuranAudio", "this file / device cannot change speed: it plays at 1x", e)
        }
    }

    /** HTML heart button. Returns true when the surah was added (the page shows "Added to favorites"). */
    fun toggleFavorite(): Boolean {
        val n = _state.value.surah
        val list = _state.value.favorites
        val added = n !in list
        val next = if (added) list + n else list - n
        _state.update { it.copy(favorites = next) }
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString("fav", JSONArray(next).toString())?.apply()
        return added
    }

    /** HTML bookmark button: saves the place (surah, reciter, second) or removes it. Returns true when it was saved. */
    fun toggleMark(): Boolean {
        val s = _state.value
        val m = s.mark
        val saved = !(m != null && m.n == s.surah && m.r == s.reciter)
        val next = if (saved) AudioMark(s.surah, s.reciter, currentPos() / 1000) else null
        _state.update { it.copy(mark = next) }
        val e = app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
        if (next == null) e?.remove("mark") else e?.putString("mark", JSONObject().put("n", next.n).put("r", next.r).put("t", next.t).toString())
        e?.apply()
        return saved
    }

    fun play() {
        val p = player ?: return
        AdhanPlayer.stop() // HTML: starting one <audio> pauses the others
        wantPlay = true
        requestFocus()
        ensureService()
        if (prepared) {
            try {
                p.start()
            } catch (e: Exception) {
                onError(p)
                return
            }
            applySpeed(p)
            holdPlayback(true)
            _state.update { it.copy(playing = true, loading = false) }
            tick()
        } else {
            holdPlayback(true)
            _state.update { it.copy(playing = true, loading = true) }
        }
    }

    /** Also called by [AdhanPlayer] when an adhan starts (the person's own choice: focus is given up). */
    fun pause() = pauseInternal(abandon = true)

    /** [abandon] = false when the pause is only a transient focus loss, so focus is kept to hear [AudioManager.AUDIOFOCUS_GAIN]. */
    private fun pauseInternal(abandon: Boolean) {
        val p = player ?: return
        wantPlay = false
        if (prepared) {
            try {
                if (p.isPlaying) p.pause()
            } catch (e: Exception) {
                // already stopped
                Log.w("QuranAudio", "already stopped", e)
            }
        }
        _state.update { it.copy(playing = false, loading = false) }
        tick()
        holdPlayback(false)
        if (abandon) {
            pausedByFocus = false
            abandonFocus()
        }
    }

    /** Notification "Close" or swipe: stop, drop the open file, keep surah and reciter. The service ends with it. */
    fun close() {
        gen++ // a go() that still waits for the API gives up
        wantPlay = false
        pausedByFocus = false
        release()
        holdPlayback(false)
        abandonFocus()
        pend = 0
        pf = 0f
        rs = 0
        lastPos = 0
        _progress.value = AudioProgress()
        _state.update { it.copy(hasSource = false, playing = false, loading = false, bad = false) }
    }

    // ---------------------------------------------------------------- audio focus (the HTML has none)

    private fun requestFocus() {
        val a = app ?: return
        val am = a.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusListener, main)
            .build()
        focusRequest = req
        am.requestAudioFocus(req) // best-effort: playback still starts even when focus is refused
    }

    private fun abandonFocus() {
        val a = app ?: return
        val req = focusRequest ?: return
        focusRequest = null
        try {
            (a.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.abandonAudioFocusRequest(req)
        } catch (e: Exception) {
            // ignore
            Log.w("QuranAudio", "ignore", e)
        }
    }

    /** Keeps the recitation going with the app closed / the screen off (foreground service + notification). */
    private fun ensureService() {
        val a = app ?: return
        QuranAudioService.start(a)
    }

    /** HTML `window.addEventListener("online", ...)`: retry once the network is back, only while "Can't play" is shown. */
    fun retryIfOnline() {
        main.post {
            if (!_state.value.bad) return@post
            apiT = 0L
            go(_state.value.surah, false, rs)
        }
    }

    /** HTML `(st.spd % 1 ? st.spd : st.spd.toFixed(1)) + "x"`. Never String.format (some locales print other digits). */
    fun speedLabel(v: Float): String {
        val whole = v == v.toInt().toFloat()
        return if (whole) "${v.toInt()}.0x" else "${v}x"
    }

    fun seekTo(ms: Int) {
        val p = player ?: return
        if (!prepared) return
        val d = _progress.value.durationMs
        val at = if (d > 0) ms.coerceIn(0, d) else ms.coerceAtLeast(0)
        try {
            p.seekTo(at)
            lastPos = at
            _progress.update { it.copy(positionMs = at) }
        } catch (e: Exception) {
            // the file is not ready for seeking
            Log.w("QuranAudio", "seek failed", e)
        }
    }

    // ---------------------------------------------------------------- the player

    private fun start(auto: Boolean) {
        tries = 0
        wantPlay = auto
        if (auto) AdhanPlayer.stop()
        open(urls[0])
    }

    /** Sets the source of a new MediaPlayer (HTML `A.src = ...`). */
    private fun open(url: String) {
        val a = app ?: return
        release()
        _progress.value = AudioProgress(pend, 0) // a retry keeps showing where the person was
        lastPos = 0
        val p = MediaPlayer()
        player = p
        main.postDelayed(prepareWatchdog, PREPARE_TIMEOUT_MS)
        _state.update { it.copy(hasSource = true, playing = wantPlay, loading = wantPlay, bad = false) }
        try {
            p.setAudioAttributes(attrs)
            p.setWakeMode(a, PowerManager.PARTIAL_WAKE_LOCK)
            p.isLooping = _state.value.repeat
            p.setOnPreparedListener { onPrepared(it) }
            p.setOnCompletionListener { onCompleted(it) }
            p.setOnErrorListener { pl, _, _ ->
                onError(pl)
                true
            }
            p.setOnInfoListener { pl, what, _ ->
                onInfo(pl, what)
                false
            }
            p.setDataSource(url)
            p.prepareAsync()
        } catch (e: Exception) {
            onError(p)
        }
    }

    private fun onPrepared(p: MediaPlayer) {
        if (player !== p) return
        main.removeCallbacks(prepareWatchdog)
        prepared = true
        val d = try { p.duration } catch (e: Exception) { 0 }
        try {
            if (pend > 0 && d > 0 && pend < d) {
                p.seekTo(pend)
                lastPos = pend
            } else if (pf > 0f && d > 0) {
                lastPos = (pf * d).toInt()
                p.seekTo(lastPos)
            }
        } catch (e: Exception) {
            // start from the beginning
            Log.w("QuranAudio", "start from the beginning", e)
        }
        pend = 0
        pf = 0f
        retryBase = lastPos
        _progress.value = AudioProgress(lastPos, if (d > 0) d else 0)
        // HTML loadedmetadata: remember the length for the row of this surah
        if (d > 0) urls.getOrNull(ui)?.let { AudioDurations.put(AudioDurations.key(it), AudioDurations.fmt(d)) }
        if (wantPlay) {
            AdhanPlayer.stop()
            requestFocus()
            ensureService()
            try {
                p.start()
            } catch (e: Exception) {
                onError(p)
                return
            }
            applySpeed(p)
            holdPlayback(true)
            _state.update { it.copy(playing = true, loading = false) }
        } else {
            holdPlayback(false)
            _state.update { it.copy(playing = false, loading = false) }
        }
        tick()
    }

    /** HTML `ended`: the next surah (a repeating file never ends, MediaPlayer loops it). */
    private fun onCompleted(p: MediaPlayer) {
        if (player !== p) return
        _state.update { it.copy(playing = false) }
        if (!_state.value.repeat) step(1, true)
    }

    private fun onInfo(p: MediaPlayer, what: Int) {
        if (player !== p) return
        when (what) {
            MediaPlayer.MEDIA_INFO_BUFFERING_START -> setLoading(true)
            MediaPlayer.MEDIA_INFO_BUFFERING_END -> setLoading(false)
        }
    }

    /** Fires when a file stays "not ready" for [PREPARE_TIMEOUT_MS]: handled like any other error of that file. */
    private val prepareWatchdog = Runnable {
        val p = player
        if (p != null && !prepared) onError(p)
    }

    /**
     * HTML `error` handler: when the stream broke while playing try the same address again ([MAX_SAME_URL_TRIES] times in a
     * row), then the next address, and at last show "Can't play". The place is kept in [rs] for the retry button.
     * It never changes [wantPlay]: a recitation the person paused stays paused, one that was playing goes on.
     */
    private fun onError(p: MediaPlayer) {
        if (player !== p) return
        // lastPos is 0 right after a reopen, [pend] still holds the place: the bigger one is where the person really was
        val t = maxOf(lastPos, pend)
        if (t > 1000) pend = t
        if (t > 1000 && tries < MAX_SAME_URL_TRIES) {
            tries++
            open(urls[ui])
        } else if (ui < urls.size - 1) {
            ui++
            open(urls[ui])
        } else {
            release()
            rs = if (t > 1000) t else 0
            holdPlayback(false)
            _state.update { it.copy(bad = true, playing = false, loading = false) }
        }
    }

    private fun setLoading(v: Boolean) {
        _state.update { if (it.loading == v) it else it.copy(loading = v) }
    }

    private fun release() {
        val p = player
        player = null
        prepared = false
        main.removeCallbacks(ticker)
        main.removeCallbacks(prepareWatchdog)
        if (p != null) {
            try {
                p.setOnPreparedListener(null)
                p.setOnCompletionListener(null)
                p.setOnErrorListener(null)
                p.setOnInfoListener(null)
            } catch (e: Exception) {
                // ignore
                Log.w("QuranAudio", "ignore", e)
            }
            try {
                p.release()
            } catch (e: Exception) {
                // ignore
                Log.w("QuranAudio", "ignore", e)
            }
        }
    }

    private fun currentPos(): Int {
        val p = player ?: return 0
        if (!prepared) return 0
        return try { p.currentPosition } catch (e: Exception) { lastPos }
    }

    // ---------------------------------------------------------------- progress (HTML timeupdate)

    private val ticker = object : Runnable {
        override fun run() {
            val p = player
            if (p != null && prepared) {
                val pos = try { p.currentPosition } catch (e: Exception) { lastPos }
                val d = try { p.duration } catch (e: Exception) { 0 }
                lastPos = pos
                if (tries > 0 && pos - retryBase > TRIES_RESET_MS) tries = 0
                _progress.value = AudioProgress(pos, if (d > 0) d else 0)
            }
            if (_state.value.playing) main.postDelayed(this, 250L)
        }
    }

    private fun tick() {
        main.removeCallbacks(ticker)
        main.post(ticker)
    }
}
