package com.islamic.sangi.logic

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.islamic.sangi.MainActivity

/**
 * Sets the ONE alarm for the next alert (prayer time or reminder). When it fires, [AlertReceiver] handles it and
 * sets the next one, so there is never more than one pending alarm and nothing to clean up.
 *
 * The alarm is set with setAlarmClock(): it fires on time even in Doze, needs no "Alarms & reminders" permission
 * (so it can never silently turn into an inexact alarm that is minutes late) and lets the receiver start the adhan
 * foreground service. Side effect: Android lists the next prayer/reminder as the "next alarm" (status bar / lock screen).
 */
object AlertScheduler {
    const val ACTION_FIRE = "com.islamic.sangi.ALERT_FIRE"
    private const val REQUEST_CODE = 7001
    private const val RETRY_MS = 60_000L

    private fun alarmManager(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(c: Context): PendingIntent {
        val i = Intent(c, AlertReceiver::class.java).setAction(ACTION_FIRE)
        return PendingIntent.getBroadcast(c, REQUEST_CODE, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** What the system shows / opens when the person taps the "next alarm" entry. */
    private fun showApp(c: Context): PendingIntent =
        PendingIntent.getActivity(
            c, REQUEST_CODE + 1,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun setAt(app: Context, at: Long) {
        alarmManager(app).setAlarmClock(AlarmManager.AlarmClockInfo(at, showApp(app)), pending(app))
    }

    /**
     * Sets the alarm for the first alert after [now], or cancels it when there is none (Adhan off, all prayers off).
     * [now] must be the same instant the caller used to handle the due alerts: with a second clock read, an alert
     * that falls between the two reads would be neither handled nor scheduled.
     */
    fun reschedule(c: Context, s: PrayerSettings, a: AlertPrefs, now: Long = System.currentTimeMillis()) {
        val app = c.applicationContext
        val next = AlertPlanner.next(AlertPlanner.events(s, a, now), now)
        if (next == null) {
            alarmManager(app).cancel(pending(app))
            return
        }
        setAt(app, next.at)
    }

    /**
     * The saved settings could not be read: do NOT cancel anything (that would silently stop every future adhan),
     * just look again in a minute. The retry replaces the pending alarm; the next successful read sets the right one.
     */
    fun retryLater(c: Context, now: Long = System.currentTimeMillis()) {
        setAt(c.applicationContext, now + RETRY_MS)
    }
}
