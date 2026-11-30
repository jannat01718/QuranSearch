package com.islamic.sangi.logic

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.islamic.sangi.R

/**
 * Plays the adhan when an alert fires with the app closed. A foreground service (type mediaPlayback) keeps the
 * process alive while the sound plays, so the person's own file (up to 15 MB) is not cut off. It stops itself
 * when [AdhanPlayer] has finished or was stopped (the "Stop Adhan" button of the Adhan page, or the Stop action
 * of the notification below).
 */
class AdhanService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var focus: AudioFocusRequest? = null
    private var lastIntent: Intent? = null

    private val watch = object : Runnable {
        override fun run() {
            if (AdhanPlayer.isActive()) {
                main.postDelayed(this, 1000)
            } else {
                // the sound broke after play() had said "started" (async error, chime failed too): audible notification
                if (AdhanPlayer.consumeLateFailure()) fallbackAlert(lastIntent)
                finish()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AdhanPlayer.stop()
            finish()
            return START_NOT_STICKY
        }
        try {
            enterForeground()
        } catch (e: Exception) {
            // Android refused the foreground start (restriction / missing permission): never crash the app for it.
            // startForegroundService() promises a startForeground() call, so try one more time (type taken from the manifest) before stopping.
            runCatching {
                val n = NotificationCompat.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(AppLang.s(R.string.ad_playing))
                    .setSilent(true)
                    .build()
                val t = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST else 0
                ServiceCompat.startForeground(this, NOTIFICATION_ID, n, t)
            }
            fallbackAlert(intent)
            finish()
            return START_NOT_STICKY
        }
        lastIntent = intent
        val sound = intent?.getStringExtra(EXTRA_SOUND) ?: "adhan"
        val fajr = intent?.getBooleanExtra(EXTRA_FAJR, false) ?: false
        requestFocus()
        // alarm = true: plays on the alarm volume, so it is heard even when the media volume is low
        if (!AdhanPlayer.play(this, sound, alarm = true, fajr = fajr)) {
            fallbackAlert(intent)
            finish()
            return START_NOT_STICKY
        }
        // Alarm volume 0: the adhan is inaudible. The notification (normal channel, system sound) is the only chance.
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) fallbackAlert(intent)
        main.removeCallbacks(watch)
        main.postDelayed(watch, 1000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(watch)
        abandonFocus()
        super.onDestroy()
    }

    /**
     * The handler already posted a SILENT notification because it expected this service to play the adhan. The sound
     * failed, so replace that notification (same id) with one on the normal channel: the system sound plays instead.
     */
    private fun fallbackAlert(intent: Intent?) {
        val i = intent ?: return
        val title = i.getStringExtra(EXTRA_TITLE) ?: return
        val id = i.getIntExtra(EXTRA_ID, 0)
        if (title.isEmpty() || id == 0) return
        val body = i.getStringExtra(EXTRA_BODY) ?: ""
        val app = applicationContext
        // The handler posts its silent notification right after start() returns, on another thread. Posting at once
        // could lose that race (silent one wins). A short delay makes the audible one the last write.
        main.postDelayed({
            try {
                Notifications.postAlert(app, id, title, body, silent = false)
            } catch (e: Exception) {
                Log.w("AdhanService", "fallback notification failed", e)
            }
        }, 1500)
    }

    private fun finish() {
        main.removeCallbacks(watch)
        abandonFocus()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun enterForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Creating a channel that already exists only updates its name, so the name follows the app language.
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, AppLang.s(R.string.ad_playing), NotificationManager.IMPORTANCE_LOW))
        }
        val stop = PendingIntent.getService(
            this, 0, Intent(this, AdhanService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(AppLang.s(R.string.ad_playing))
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, AppLang.s(R.string.ad_stop), stop)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type)
    }

    private fun requestFocus() {
        abandonFocus() // a second alert while one still plays must not leak the first request
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change ->
                // a phone call or another alarm took the focus: yield instead of talking over it (ducking is ignored)
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    AdhanPlayer.stop()
                    finish()
                }
            }
            .build()
        focus = req
        am.requestAudioFocus(req)
    }

    private fun abandonFocus() {
        val req = focus ?: return
        focus = null
        (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(req)
    }

    companion object {
        private const val CHANNEL = "adhan_playing"
        private const val NOTIFICATION_ID = 3001
        private const val ACTION_STOP = "com.islamic.sangi.ADHAN_STOP"
        private const val EXTRA_SOUND = "sound"
        private const val EXTRA_FAJR = "fajr"
        private const val EXTRA_ID = "alert_id"
        private const val EXTRA_TITLE = "alert_title"
        private const val EXTRA_BODY = "alert_body"

        /** Starts the sound. False when Android does not allow a foreground service right now: the alert then uses the system sound. */
        fun start(
            c: Context, sound: String, fajr: Boolean = false,
            alertId: Int = 0, title: String = "", body: String = "",
        ): Boolean = try {
            ContextCompat.startForegroundService(
                c.applicationContext,
                Intent(c.applicationContext, AdhanService::class.java)
                    .putExtra(EXTRA_SOUND, sound).putExtra(EXTRA_FAJR, fajr)
                    .putExtra(EXTRA_ID, alertId).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_BODY, body),
            )
            true
        } catch (e: Exception) {
            // Android 12-15 may refuse a media foreground service from the background: the caller then posts an audible
            // notification instead. Logged so a refusal on a real device (ForegroundServiceStartNotAllowedException) is visible.
            Log.w("AdhanService", "foreground service start refused, using the notification sound", e)
            false
        }
    }
}
