package com.islamic.sangi.logic

import com.islamic.sangi.R
import java.time.LocalDate

/** One of the five columns of the prayer-times card (.pt-col). */
data class PtCol(val key: String, val name: String, val time: String, val isNext: Boolean, val isPast: Boolean)

/** One Iqama row (.pp-iq). */
data class IqamaRow(val key: String, val name: String, val value: String)

/** Everything the Prayer screen (and the Home "next prayer" row) shows. */
data class PrayerUiState(
    val hasNext: Boolean = false,
    val nextName: String = "—",
    val nextTime: String = "—",
    val nextLeft: String = "--:--:--",
    val progress: Float = 0f,
    val hijriLine: String = "",
    val cols: List<PtCol> = PRAYER_KEYS.map { PtCol(it, Bn.PRAYER_NAME.getValue(it), "\u00A0", false, false) },
    val note: String = "",
    val location: String = "",
    val method: String = "",
    val adhan: String = "",
    val iqama: List<IqamaRow> = emptyList(),
)

object PrayerUi {
    private const val H = 3_600_000.0

    private fun localMinutes(loc: PrayerLocation, at: Long): Int {
        val ms = Math.floorMod((at + PrayerCalc.tzHours(loc, at) * H).toLong(), 86_400_000L)
        return (ms / 60_000L).toInt()
    }

    /** bnT of an instant in the location's clock, e.g. "ভোর ৫:০০". */
    fun clock(loc: PrayerLocation, at: Long): String {
        val m = localMinutes(loc, at)
        return Bn.clock(m / 60, m % 60)
    }

    /** fmtP(): prayer-specific day word + time, e.g. "ভোর ৫:০০". */
    fun prayerTime(loc: PrayerLocation, at: Long?, key: String): String {
        if (at == null) return "—"
        val m = localMinutes(loc, at)
        return Bn.prayerClock(key, m / 60, m % 60)
    }

    fun locationLabel(loc: PrayerLocation) = if (loc.label == "Dhaka (default)") AppLang.s(R.string.pm_dhaka_default) else loc.label

    fun methodShort(key: String): String {
        val n = (PT.METHODS[key] ?: PT.METHODS.getValue("karachi")).name.substringBefore(" (")
        return if (n == "Karachi") AppLang.s(R.string.pm_karachi_short) else n
    }

    fun methodFull(key: String): String {
        val n = (PT.METHODS[key] ?: PT.METHODS.getValue("karachi")).name
        return if (n.startsWith("Karachi (")) AppLang.s(R.string.pm_karachi_full) else n
    }

    /** en-GB "short" date of the HTML Adhan info line, e.g. "বুধ, ২৫ নভে ২০২৬". */
    fun shortDate(d: LocalDate) = Bn.WEEKDAY_SHORT[d.dayOfWeek.value - 1] + ", " + Bn.digits(d.dayOfMonth) + " " +
        Bn.MONTH_SHORT[d.monthValue - 1] + " " + Bn.digits(d.year)

    private fun hijriLine(d: LocalDate): String {
        val greg = Bn.WEEKDAY[d.dayOfWeek.value - 1] + ", " + Bn.digits(d.dayOfMonth) + " " +
            Bn.MONTH[d.monthValue - 1] + " " + Bn.digits(d.year)
        val h = PrayerCalc.hijriParts(d) ?: return greg
        return greg + " · " + AppLang.s(R.string.pr_hijri_fmt, Bn.digits(h.first), Bn.HIJRI_MONTH[h.second - 1], Bn.digits(h.third))
    }

    fun build(s: PrayerSettings, now: Long, today: DaySchedule, tomorrow: DaySchedule): PrayerUiState {
        val loc = s.location
        val next = PrayerCalc.next(today, tomorrow, now)
        val d = PrayerCalc.localDate(loc, now)
        var nextName = "—"; var nextTime = "—"; var nextLeft = "--:--:--"; var progress = 0f
        if (next != null) {
            nextName = Bn.PRAYER_NAME.getValue(PRAYER_KEYS[next.index])
            val sameDay = PrayerCalc.localDate(loc, next.at).dayOfMonth == d.dayOfMonth
            nextTime = AppLang.s(if (sameDay) R.string.pr_today else R.string.pr_tomorrow) + " · " + clock(loc, next.at)
            val sec = ((next.at - now) / 1000).toInt()
            nextLeft = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
            progress = next.progress
        }
        val cols = PRAYER_KEYS.mapIndexed { i, k ->
            val t = today[i]
            PtCol(k, Bn.PRAYER_NAME.getValue(k), prayerTime(loc, t, k), next?.index == i, t != null && t <= now && next?.index != i)
        }
        val iqama = PRAYER_KEYS.mapIndexed { i, k ->
            val iq = s.iqama[k] ?: IQAMA_DEFAULT.getValue(k)
            val t = today[i]
            IqamaRow(k, Bn.PRAYER_NAME.getValue(k), if (t != null) clock(loc, t + iq * 60_000L) + " · " + AppLang.s(R.string.pr_min_fmt, Bn.digits(iq)) else "— · " + AppLang.s(R.string.pr_min_fmt, Bn.digits(iq)))
        }
        val sunrise = today.sunrise?.let { clock(loc, it) } ?: "—"
        return PrayerUiState(
            hasNext = next != null, nextName = nextName, nextTime = nextTime, nextLeft = nextLeft, progress = progress,
            hijriLine = hijriLine(d),
            cols = cols,
            note = AppLang.s(R.string.pr_note_fmt, locationLabel(loc), methodFull(s.method), sunrise),
            location = locationLabel(loc), method = methodShort(s.method),
            adhan = AppLang.s(if (s.notify) R.string.common_on else R.string.common_off), iqama = iqama,
        )
    }
}
