package com.islamic.sangi.logic

import android.content.Context
import android.util.Log
import com.islamic.sangi.R
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException

/**
 * Delivers the alerts that are due. One code path for everything that can make an alert due:
 * the alarm itself, boot / app update / clock or time-zone change, app start and any settings change.
 * Each alert is handled at most once ([AlertFired]); afterwards the next alarm is set.
 *
 * The single-alarm chain must never break: a failing alert is logged and skipped, and the next alarm is always
 * set (finally). If the settings cannot be read, the pending alarm is kept and a retry is scheduled.
 */
object AlertHandler {
    private const val TAG = "AlertHandler"
    private const val READ_TIMEOUT_MS = 8_000L

    /** Reads the saved settings (small file, same as the ViewModels do) and runs [process]. */
    fun process(c: Context) {
        val app = c.applicationContext
        val (s, a) = try {
            // strict read: a failed read throws instead of becoming "Adhan off" (which would cancel the alarm)
            // goAsync() gives the receiver ~10 s: never wait longer than 8 s for the file
            runBlocking { withTimeout(READ_TIMEOUT_MS) { SettingsRepository.get(app).readStrict() } }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "settings read timed out, keeping the alarm and retrying", e)
            AlertScheduler.retryLater(app)
            return
        } catch (e: IOException) {
            Log.w(TAG, "settings unreadable, keeping the alarm and retrying", e)
            AlertScheduler.retryLater(app)
            return
        }
        process(app, s, a)
    }

    /** [allowMissed]: see [AlertPlanner.action]. False only for a settings change while the app runs. */
    fun process(c: Context, s: PrayerSettings, a: AlertPrefs, allowMissed: Boolean = true) {
        val app = c.applicationContext
        val now = System.currentTimeMillis()
        try {
            for (e in AlertPlanner.events(s, a, now)) { // sorted by time
                if (e.at > now) break
                val action = AlertPlanner.action(e, now, allowMissed)
                if (action == AlertAction.SKIP) continue
                if (!AlertFired.mark(app, e)) continue
                try {
                    deliver(app, s, a, e, action)
                } catch (ex: Exception) {
                    Log.w(TAG, "alert ${e.id} failed", ex) // one bad alert must not stop the others or the next alarm
                    AlertFired.unmark(app, e) // not delivered: a later pass inside the 3 min window may still play it
                }
            }
        } finally {
            AlertScheduler.reschedule(app, s, a, now)
        }
    }

    private inline fun safe(what: String, block: () -> Unit) {
        try { block() } catch (e: Exception) { Log.w(TAG, what, e) }
    }

    /** Vibrate, play the sound (adhan only), show the notification. */
    private fun deliver(app: Context, s: PrayerSettings, a: AlertPrefs, e: AlertEvent, action: AlertAction) {
        val name = Bn.PRAYER_NAME.getValue(e.key)
        val time = PrayerUi.prayerTime(s.location, e.prayerAt, e.key)
        val (title, body) = when (action) {
            AlertAction.ADHAN ->
                AppLang.s(R.string.al_adhan_title, name) to AppLang.s(R.string.al_adhan_body, name, time)
            AlertAction.MISSED ->
                AppLang.s(R.string.al_missed_title, name) to AppLang.s(R.string.al_missed_body, time)
            AlertAction.REMINDER ->
                AppLang.s(R.string.al_remind_title, name, AppLang.s(R.string.ad_lead_fmt, Bn.digits(a.lead))) to
                    AppLang.s(R.string.al_remind_body, name, time)
            AlertAction.SKIP -> return
        }
        // each step on its own: a failing notice list or vibration must not stop the adhan sound or the notification
        // the notice list comes first. Test Alert does not go through here.
        safe("notice list") { NoticeStore.add(app, title, body) }
        if (a.vibrate && Notifications.canVibrate(app)) safe("vibrate") { Notifications.buzzPattern(app) }
        // only the adhan plays the chosen sound; reminders and "missed" are just notifications.
        // title/body travel with the service: if it cannot play, it replaces the silent notification below with an audible one.
        val id = Notifications.alertId(e.key)
        val played = action == AlertAction.ADHAN && a.sound != "silent" &&
            AdhanService.start(app, a.sound, fajr = e.key == "fajr", alertId = id, title = title, body = body)
        // silent notification when the sound is off or the app plays its own sound
        safe("notification") { Notifications.postAlert(app, id, title, body, silent = a.sound == "silent" || played) }
    }
}
