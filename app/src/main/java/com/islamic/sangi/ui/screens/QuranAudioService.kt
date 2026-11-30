package com.islamic.sangi.ui.screens

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.util.Log
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import com.islamic.sangi.MainActivity
import com.islamic.sangi.R
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.QuranIndex
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// ======================================================================
// QuranAudioService
// ======================================================================
/**
 * Background piece: keeps the recitation going (and controllable) with the app closed or the screen off.
 * The HTML has no equivalent (a browser tab simply keeps playing); this mirrors what a native media app does:
 * a foreground service (type mediaPlayback) that owns a platform [MediaSession] (play/pause/seek/skip, also usable
 * from a Bluetooth headset or a watch) and a notification built with [Notification.MediaStyle] (previous / play-pause /
 * next). It never decides what to play: all of that stays in [QuranAudio]; this class only reflects its state.
 *
 * Lifecycle: started by [QuranAudio] the moment a surah begins playing ([start]); stays in the foreground while
 * playing, drops to a plain (dismissible) notification while paused with a surah still open, and stops itself the
 * moment nothing is open any more (HTML `A.getAttribute("src")` false) or the notification's "Close" action is used.
 */
class QuranAudioService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collectJob: Job? = null
    private var progressJob: Job? = null
    private var session: MediaSession? = null
    private var lastWasForeground = false

    /** Where the session thinks the file is: [basePos] ms at [baseTime] (elapsedRealtime), moving at the speed when playing. */
    private var basePos = 0L
    private var baseTime = 0L
    private var metaDuration = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val s = MediaSession(this, "quran_audio")
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                // HTML `tog()`, minus the "already playing" branch (play() is never sent then)
                val st = QuranAudio.state.value
                if (st.bad || !st.hasSource) QuranAudio.toggle() else if (!st.playing) QuranAudio.play()
            }
            override fun onPause() {
                if (QuranAudio.state.value.playing) QuranAudio.pause()
            }
            override fun onSkipToPrevious() = QuranAudio.nav(-1)
            override fun onSkipToNext() = QuranAudio.nav(1)
            override fun onSeekTo(pos: Long) = QuranAudio.seekTo(pos.toInt())
        })
        s.isActive = true
        session = s
        // Reflect QuranAudio as long as the service lives; render() decides foreground vs. plain vs. stop.
        collectJob = scope.launch {
            QuranAudio.state.collectLatest { st ->
                render(st)
            }
        }
        // A seek (in the app, or from the notification) or a newly known length: tell the session at once, so the
        // notification's bar is right. Normal playing is extrapolated by the system, so nothing is sent for it.
        progressJob = scope.launch {
            QuranAudio.progress.collect { p ->
                val st = QuranAudio.state.value
                if (!st.hasSource || session == null) return@collect
                if (p.durationMs.toLong() != metaDuration) pushMeta(st)
                val now = SystemClock.elapsedRealtime()
                val expected = if (st.playing && !st.loading) basePos + ((now - baseTime) * st.speed).toLong() else basePos
                if (abs(p.positionMs - expected) > 1500L) pushState(st, p.positionMs.toLong())
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService() promises that startForeground() follows within seconds, whatever the state is now
        // (a pause or an error may have come in between). Only the plain start has that promise; the button intents do not.
        if (intent?.action == null) promote(QuranAudio.state.value)
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> QuranAudio.toggle()
            ACTION_PREV -> QuranAudio.nav(-1)
            ACTION_NEXT -> QuranAudio.nav(1)
            ACTION_CLOSE -> {
                QuranAudio.close()
                finish()
                return START_NOT_STICKY
            }
        }
        // the first start (and every later one): make sure the current state is shown right away
        render(QuranAudio.state.value)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        collectJob?.cancel()
        progressJob?.cancel()
        session?.release()
        session = null
        super.onDestroy()
    }

    private fun render(st: AudioState) {
        if (!st.hasSource) {
            finish()
            return
        }
        val surah = QuranIndex.names.getOrNull(st.surah - 1) ?: ""
        val reciter = if (st.bad) AppLang.s(R.string.aq_cant_play) else AudioReciters.all.getOrNull(st.reciter)?.name.orEmpty()
        pushMeta(st)
        pushState(st, QuranAudio.progress.value.positionMs.toLong())

        val notification = buildNotification(st, surah, reciter)
        if (st.playing) {
            lastWasForeground = true
            try {
                val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
            } catch (e: Exception) {
                // Android refused the foreground start: fall back to a plain notification, never crash
                (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
            }
        } else {
            if (lastWasForeground) {
                lastWasForeground = false
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun pushMeta(st: AudioState) {
        val surah = QuranIndex.names.getOrNull(st.surah - 1) ?: ""
        val reciter = if (st.bad) AppLang.s(R.string.aq_cant_play) else AudioReciters.all.getOrNull(st.reciter)?.name.orEmpty()
        val dur = QuranAudio.progress.value.durationMs.toLong()
        metaDuration = dur
        session?.setMetadata(
            android.media.MediaMetadata.Builder()
                .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, surah)
                .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, reciter)
                .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, if (dur > 0) dur else -1L)
                .build(),
        )
    }

    private fun pushState(st: AudioState, pos: Long) {
        basePos = pos
        baseTime = SystemClock.elapsedRealtime()
        val playbackState = if (st.loading) {
            PlaybackState.STATE_BUFFERING
        } else if (st.playing) {
            PlaybackState.STATE_PLAYING
        } else {
            PlaybackState.STATE_PAUSED
        }
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(playbackState, pos, if (st.playing && !st.loading) st.speed else 0f)
                .build(),
        )
    }

    /** First thing after a plain start: go to the foreground with the notification of the current state. */
    private fun promote(st: AudioState) {
        val surah = QuranIndex.names.getOrNull(st.surah - 1) ?: ""
        val reciter = AudioReciters.all.getOrNull(st.reciter)?.name.orEmpty()
        try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(st, surah, reciter), type)
            lastWasForeground = true
        } catch (e: Exception) {
            // Android refused: render() falls back to a plain notification
            Log.w("QuranAudio", "Android refused: render() falls back to a plain notification", e)
        }
    }

    private fun buildNotification(st: AudioState, surah: String, reciter: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(id: Int, title: String, action: String): Notification.Action {
            val pi = PendingIntent.getService(
                this, action.hashCode(),
                Intent(this, QuranAudioService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return Notification.Action.Builder(id, title, pi).build()
        }
        val playPauseIcon = if (st.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(surah)
            .setContentText(reciter)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(st.playing)
            .addAction(action(android.R.drawable.ic_media_previous, AppLang.s(R.string.cd_aq_prev), ACTION_PREV))
            .addAction(action(playPauseIcon, AppLang.s(if (st.playing) R.string.cd_aq_pause else R.string.cd_aq_play), ACTION_PLAY_PAUSE))
            .addAction(action(android.R.drawable.ic_media_next, AppLang.s(R.string.cd_aq_next), ACTION_NEXT))
            .addAction(action(android.R.drawable.ic_menu_close_clear_cancel, AppLang.s(R.string.aq_close), ACTION_CLOSE))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
        // a paused notification that is swiped away also ends the recitation (a playing one cannot be swiped: it is ongoing)
        if (!st.playing) {
            b.setDeleteIntent(
                PendingIntent.getService(
                    this, ACTION_CLOSE.hashCode(),
                    Intent(this, QuranAudioService::class.java).setAction(ACTION_CLOSE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        return b.build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, AppLang.s(R.string.title_audio), NotificationManager.IMPORTANCE_LOW)
            ch.setSound(null, null)
            nm.createNotificationChannel(ch)
        }
    }

    private fun finish() {
        main.post {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    companion object {
        private const val CHANNEL = "quran_audio_playing"
        private const val NOTIFICATION_ID = 3002
        private const val ACTION_PLAY_PAUSE = "com.islamic.sangi.AUDIO_PLAY_PAUSE"
        private const val ACTION_PREV = "com.islamic.sangi.AUDIO_PREV"
        private const val ACTION_NEXT = "com.islamic.sangi.AUDIO_NEXT"
        private const val ACTION_CLOSE = "com.islamic.sangi.AUDIO_CLOSE"

        /** Safe to call often: Android ignores a foreground-service start once it is already running. */
        fun start(c: Context) {
            try {
                androidx.core.content.ContextCompat.startForegroundService(
                    c.applicationContext,
                    Intent(c.applicationContext, QuranAudioService::class.java),
                )
            } catch (e: Exception) {
                // Android refused it (rare background-start restriction): the recitation still plays in-process,
                // it is only the notification / lock-screen controls that are missing until the app is reopened
            }
        }
    }
}
