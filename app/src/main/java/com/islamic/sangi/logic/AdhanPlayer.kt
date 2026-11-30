package com.islamic.sangi.logic

import com.islamic.sangi.R
import com.islamic.sangi.ui.screens.QuranAudio
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Plays and stops the adhan sounds.
 *
 *  - "adhan"   -> the adhan recording shipped inside the app (res/raw/adhan_normal.mp3, and adhan_fajr.mp3 for Fajr if that file exists).
 *  - "default" -> soft chime, "bell" -> bell: synthesised by [ToneSynth].
 *  - "custom"  -> the audio file the person chose, copied into the app's private storage.
 *  - "silent"  -> nothing.
 *
 * [playing] is true while a file is playing (the person's own file or the adhan recording inside the app), and it is
 * what shows the "Stop Adhan" card on the Adhan page. The built-in tones last about 3 s and never show the card.
 *
 * Call everything from the main thread (UI and ViewModels do).
 */
object AdhanPlayer {
    /** Largest audio file the person may choose. */
    const val MAX_FILE_BYTES = 15L * 1024 * 1024

    private val main = Handler(Looper.getMainLooper())
    private val mediaAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /** Prayer-time alerts play on the alarm volume, so a low media volume does not hide the adhan. */
    private val alarmAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /** Attributes of the sound that is playing / about to play; set by [play]. */
    private var attrs: AudioAttributes = mediaAttrs

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private var media: MediaPlayer? = null
    private var track: AudioTrack? = null
    private var trackEnd: Runnable? = null

    /** True when the sound failed AFTER [play] had already returned true (async prepare error and the chime failed too). */
    private var failedLate = false

    /** Read once by [AdhanService]: it then replaces the silent notification with an audible one. */
    fun consumeLateFailure(): Boolean { val f = failedLate; failedLate = false; return f }

    fun customFile(c: Context): File = File(c.applicationContext.filesDir, "adhan_custom")

    /** A saved, non-empty file of the person exists. */
    fun hasCustom(c: Context): Boolean = customFile(c).let { it.isFile && it.length() > 0L }

    /**
     * Starts a sound. Returns true when a sound was started (false for "silent" or when nothing could play).
     * The caller picks which sound: for a preview it is the one just tapped, for alerts the saved one.
     * [alarm] = true for a prayer-time alert (alarm volume); previews on the pages use the media volume.
     */
    fun play(c: Context, sound: String, alarm: Boolean = false, fajr: Boolean = false): Boolean {
        if (sound == "silent") return false
        failedLate = false
        stop()
        QuranAudio.pause() // the Quran recitation yields to the adhan
        attrs = if (alarm) alarmAttrs else mediaAttrs
        val app = c.applicationContext
        if (sound == "adhan") return startRaw(app, fajr) || startTone("chime")
        if (sound == "custom" && hasCustom(app)) {
            // if the file cannot be played, fall back to the chime
            return startFile(app) || startTone("chime")
        }
        return startTone(if (sound == "bell") "bell" else "chime")
    }

    /** True while any sound (own file or built-in tone) is still playing. The alert service stops when this turns false. */
    fun isActive(): Boolean = media != null || track != null

    /** Stops the sound (also ends a running built-in tone, so two sounds never overlap). */
    fun stop() {
        releaseMedia()
        stopTrack()
    }

    // ---------------------------------------------------------------- the person's own file

    /** The adhan recording inside the app. Fajr uses res/raw/adhan_fajr if the project has it, otherwise the normal one. */
    private fun startRaw(app: Context, fajr: Boolean): Boolean {
        var id = 0
        if (fajr) id = app.resources.getIdentifier("adhan_fajr", "raw", app.packageName)
        if (id == 0) id = R.raw.adhan_normal
        return startFile(app, id)
    }

    /** [rawId] = 0 plays the person's own file; otherwise a raw resource of the app. */
    private fun startFile(app: Context, rawId: Int = 0): Boolean {
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(attrs)
            mp.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK) // keeps the CPU on while a long file plays with the screen off
            if (rawId != 0) {
                app.resources.openRawResourceFd(rawId).use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            } else {
                mp.setDataSource(customFile(app).absolutePath)
            }
            mp.setOnPreparedListener { p -> if (media === p) p.start() }
            mp.setOnCompletionListener { p -> if (media === p) releaseMedia() }
            mp.setOnErrorListener { p, _, _ ->
                if (media === p) {
                    releaseMedia()
                    if (!startTone("chime")) failedLate = true // same fallback as a rejected au.play(); service is told if it fails too
                }
                true
            }
            media = mp
            _playing.value = true
            mp.prepareAsync()
            true
        } catch (e: Exception) {
            if (media === mp) media = null
            _playing.value = false
            try { mp.release() } catch (ignored: Exception) {}
            false
        }
    }

    private fun releaseMedia() {
        val mp = media
        media = null
        _playing.value = false
        if (mp != null) {
            try { mp.setOnPreparedListener(null); mp.setOnCompletionListener(null); mp.setOnErrorListener(null) } catch (ignored: Exception) {}
            try { mp.release() } catch (ignored: Exception) {}
        }
    }

    // ---------------------------------------------------------------- built-in tones

    private fun startTone(kind: String): Boolean {
        stopTrack()
        var t: AudioTrack? = null
        try {
            val pcm = ToneSynth.pcm(kind)
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(ToneSynth.SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val created = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            t = created
            if (created.write(pcm, 0, pcm.size) != pcm.size) {
                created.release()
                return false
            }
            created.play()
            track = created
            val end = Runnable { if (track === created) stopTrack() }
            trackEnd = end
            // release after the sound has been played out (+0.4 s for the device's output latency)
            main.postDelayed(end, ToneSynth.durationMs(kind) + 400L)
            return true
        } catch (e: Exception) {
            try { t?.release() } catch (ignored: Exception) {}
            return false
        }
    }

    private fun stopTrack() {
        trackEnd?.let { main.removeCallbacks(it) }
        trackEnd = null
        val t = track
        track = null
        if (t != null) {
            try { t.stop() } catch (ignored: Exception) {}
            try { t.release() } catch (ignored: Exception) {}
        }
    }
}
