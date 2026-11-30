package com.islamic.sangi.logic

enum class AlertKind { PRAYER, REMINDER }

/**
 * One alert that may fire: [at] is when it fires, [prayerAt] the prayer instant it belongs to (epoch millis),
 * [day] the location's civil date of that prayer (epoch day).
 */
data class AlertEvent(val at: Long, val kind: AlertKind, val key: String, val prayerAt: Long, val day: Long) {
    /**
     * One entry per prayer, kind (adhan / reminder) and day.
     * It must NOT contain the prayer time: changing the method / Asr / location moves the time, and the same
     * prayer would then fire a second time.
     */
    val id: String get() = "$day:${if (kind == AlertKind.PRAYER) "a" else "r"}:$key"
}

/** What [AlertPlanner.action] decides for an event that is being handled right now. */
enum class AlertAction { ADHAN, MISSED, REMINDER, SKIP }

/**
 * Pure logic of the alerts: which alerts exist, which comes next, and what to do with one that is
 * handled at time `now`. No Android classes in here, so it can be run on its own.
 */
object AlertPlanner {
    /** An alert handled up to 3 minutes after the prayer time still plays the adhan. */
    const val ADHAN_WINDOW_MS = 180_000L

    /** Later than that (up to 1 hour) only the "missed" notification is shown; after 1 hour nothing. */
    const val MISSED_LIMIT_MS = 3_600_000L

    /**
     * All alerts of yesterday, today and tomorrow (yesterday's Isha matters for a
     * catch-up just after midnight, tomorrow's Fajr for the alarm after Isha), sorted by firing time.
     * Empty when Adhan is off. A prayer switched off in "Alert for each prayer" has no alert.
     */
    fun events(s: PrayerSettings, a: AlertPrefs, now: Long): List<AlertEvent> {
        if (!s.notify) return emptyList()
        val out = ArrayList<AlertEvent>()
        for (shift in -1..1) {
            val sched = PrayerCalc.calc(s, now, shift)
            val day = PrayerCalc.localDate(s.location, now).plusDays(shift.toLong()).toEpochDay() // same date calc() used
            for ((i, k) in PRAYER_KEYS.withIndex()) {
                val t = sched[i] ?: continue
                if (a.pray[k] == false) continue
                out += AlertEvent(t, AlertKind.PRAYER, k, t, day)
                if (a.remind) out += AlertEvent(t - a.lead * 60_000L, AlertKind.REMINDER, k, t, day)
            }
        }
        return out.sortedBy { it.at }
    }

    /** The first alert that fires after [now]. */
    fun next(events: List<AlertEvent>, now: Long): AlertEvent? = events.firstOrNull { it.at > now }

    /**
     * The decision for an alert handled at [now] (the caller checks "not fired yet").
     * [allowMissed]: the "missed" notification is only for an app that was NOT running at the
     * time (late alarm, reboot, cold start). A settings change while the app is open is no gap: turning Adhan on
     * 20 minutes after Dhuhr must not show "adhan did not play".
     */
    fun action(e: AlertEvent, now: Long, allowMissed: Boolean = true): AlertAction {
        val since = now - e.at
        return when (e.kind) {
            AlertKind.PRAYER -> when {
                since < 0 -> AlertAction.SKIP
                since < ADHAN_WINDOW_MS -> AlertAction.ADHAN
                since < MISSED_LIMIT_MS -> if (allowMissed) AlertAction.MISSED else AlertAction.SKIP
                else -> AlertAction.SKIP
            }
            // due from (prayer time - lead) until the prayer time
            AlertKind.REMINDER -> if (since >= 0 && now < e.prayerAt) AlertAction.REMINDER else AlertAction.SKIP
        }
    }
}
