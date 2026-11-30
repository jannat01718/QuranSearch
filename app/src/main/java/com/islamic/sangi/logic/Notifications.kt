package com.islamic.sangi.logic

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.islamic.sangi.MainActivity
import com.islamic.sangi.R
import java.time.LocalTime

/** Notification permission, vibration and the prayer alert notifications. */
object Notifications {
    private const val CHANNEL = "prayer_alerts"

    /** Same alerts without the system sound/vibration: used when the app plays its own sound. */
    private const val CHANNEL_SILENT = "prayer_alerts_silent"

    /** Notifications are allowed. On Android 13+ this also needs POST_NOTIFICATIONS. */
    fun isEnabled(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()

    /** Whether the app must ask (Android 13+) before it may post. Below 13 notifications are on unless blocked in settings. */
    val needsRuntimePermission get() = Build.VERSION.SDK_INT >= 33
    const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS

    fun canVibrate(c: Context): Boolean = vibrator(c)?.hasVibrator() == true

    /** Short buzz when Vibrate is switched on. */
    fun buzz(c: Context, ms: Long = 60) {
        vibrator(c)?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    /** Alert vibration pattern when Vibrate is on. */
    fun buzzPattern(c: Context) {
        vibrator(c)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200), -1))
    }

    @Suppress("DEPRECATION")
    private fun vibrator(c: Context): Vibrator? = ContextCompat.getSystemService(c, Vibrator::class.java)

    private fun ensureChannel(c: Context, silent: Boolean) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Creating a channel that already exists only updates its name, so the name follows the app language.
        if (!silent) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, AppLang.s(R.string.ch_alerts), NotificationManager.IMPORTANCE_HIGH),
            )
        } else {
            val ch = NotificationChannel(CHANNEL_SILENT, AppLang.s(R.string.ch_alerts_silent), NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(null, null)
            ch.enableVibration(false)
            nm.createNotificationChannel(ch)
        }
    }

    /** One notification id per prayer (a new alert replaces the old one of that prayer). */
    fun alertId(key: String): Int = 2001 + PRAYER_KEYS.indexOf(key).coerceAtLeast(0)

    /**
     * Shows a prayer alert. The caller vibrates / plays first.
     * [silent]: the sound is the app's own (or none), not the system's.
     * Tapping it opens the app.
     */
    @SuppressLint("MissingPermission")
    fun postAlert(c: Context, id: Int, title: String, text: String, silent: Boolean) {
        if (!isEnabled(c)) return
        if (needsRuntimePermission &&
            ContextCompat.checkSelfPermission(c, PERMISSION) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(c, silent)
        val open = PendingIntent.getActivity(
            c, 0,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(c, if (silent) CHANNEL_SILENT else CHANNEL)
            .setSmallIcon(com.islamic.sangi.R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(c).notify(id, n)
    }

    /** Test alert ("Prayer alerts are working · <time>"). Caller checks [isEnabled] first. */
    fun postTest(c: Context, silent: Boolean = false) {
        val now = LocalTime.now()
        postAlert(c, 1001, AppLang.s(R.string.ad_test), AppLang.s(R.string.ad_test_body, Bn.clock(now.hour, now.minute)), silent)
    }
}
