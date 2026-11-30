package com.islamic.sangi.logic

import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.floor

/**
 * Port of the HTML prototype's `PT` object (PrayTimes-style solar algorithm). Same formulas, same
 * rounding, so the times match the browser to the minute. Source: js 04 "Prayer times" block.
 */
object PT {
    class Method(val name: String, val fajr: Double, val isha: Double = 0.0, val ishaMin: Double = 0.0, val asr: Int)

    val METHODS: Map<String, Method> = linkedMapOf(
        "karachi" to Method("Karachi (Univ. of Islamic Sciences)", 18.0, 18.0, asr = 2),
        "mwl" to Method("Muslim World League", 18.0, 17.0, asr = 1),
        "isna" to Method("ISNA (North America)", 15.0, 15.0, asr = 1),
        "egypt" to Method("Egyptian General Authority", 19.5, 17.5, asr = 1),
        "makkah" to Method("Umm al-Qura (Makkah)", 18.5, ishaMin = 90.0, asr = 1),
    )

    private const val R = Math.PI / 180
    private fun sin(d: Double) = kotlin.math.sin(d * R)
    private fun cos(d: Double) = kotlin.math.cos(d * R)
    private fun tan(d: Double) = kotlin.math.tan(d * R)
    private fun asin(x: Double) = kotlin.math.asin(x) / R
    private fun acos(x: Double) = kotlin.math.acos(x) / R
    private fun atan2(y: Double, x: Double) = kotlin.math.atan2(y, x) / R
    private fun acot(x: Double) = atan(1 / x) / R
    private fun fix(a0: Double, b: Double): Double {
        val a = a0 - b * floor(a0 / b)
        return if (a < 0) a + b else a
    }

    private fun julian(y0: Int, m0: Int, d: Int): Double {
        var y = y0
        var m = m0
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private class Sun(val decl: Double, val eqt: Double)

    private fun sun(jd: Double): Sun {
        val dd = jd - 2451545
        val g = fix(357.529 + 0.98560028 * dd, 360.0)
        val q = fix(280.459 + 0.98564736 * dd, 360.0)
        val l = fix(q + 1.915 * sin(g) + 0.02 * sin(2 * g), 360.0)
        val e = 23.439 - 0.00000036 * dd
        val ra = atan2(cos(e) * sin(l), cos(l)) / 15
        return Sun(asin(sin(e) * sin(l)), q / 15 - fix(ra, 24.0))
    }

    /** Islamic (Umm al-Qura) month number of a civil date; 9 = Ramadan. */
    private fun hMonth(date: LocalDate): Int =
        try { HijrahChronology.INSTANCE.date(date).get(ChronoField.MONTH_OF_YEAR) } catch (e: Exception) { 0 }

    /** Hours (can be NaN) keyed fajr, sunrise, dhuhr, asr, maghrib, isha. [tz] is 0 for UTC output, like the HTML. */
    fun compute(
        date: LocalDate, lat: Double, lng: Double, tz: Double, key: String, capped: Boolean, asrJ: Int,
    ): Map<String, Double> {
        val m = METHODS[key] ?: METHODS.getValue("karachi")
        val jd = julian(date.year, date.monthValue, date.dayOfMonth) - lng / 360
        fun mid(t: Double) = fix(12 - sun(jd + t).eqt, 24.0)
        fun ang(a: Double, t: Double, ccw: Boolean = false): Double {
            val s = sun(jd + t)
            val v = (-sin(a) - sin(s.decl) * sin(lat)) / (cos(s.decl) * cos(lat))
            return ((if (ccw) -1 else 1) * acos(v)) / 15
        }
        fun asr(f: Int, t: Double): Double {
            val s = sun(jd + t)
            return ang(-acot(f + tan(abs(lat - s.decl))), t)
        }
        val tFajr = 5.0 / 24; val tDhuhr = 12.0 / 24; val tAsr = 13.0 / 24; val tSunset = 18.0 / 24; val tIsha = 18.0 / 24
        val noon = mid(tDhuhr)
        val r = LinkedHashMap<String, Double>()
        r["fajr"] = noon + ang(m.fajr, tFajr, true)
        r["sunrise"] = noon + ang(0.833, tFajr, true)
        r["dhuhr"] = noon
        r["asr"] = noon + asr(if (asrJ != 0) asrJ else m.asr, tAsr)
        r["maghrib"] = noon + ang(0.833, tSunset)
        r["isha"] = if (m.ishaMin != 0.0) r.getValue("maghrib") + (if (hMonth(date) == 9) 120.0 else m.ishaMin) / 60
        else noon + ang(m.isha, tIsha)
        val adj = tz - lng / 15
        val out = LinkedHashMap<String, Double>()
        for ((n, v) in r) out[n] = v + adj
        out["dhuhr"] = out.getValue("dhuhr") + 1.0 / 60
        out["maghrib"] = out.getValue("maghrib") + 1.0 / 60
        if (m.ishaMin != 0.0) out["isha"] = out.getValue("isha") + 1.0 / 60
        // Polar day / night: sunrise, sunset (or Asr) may not exist. Borrow them from latitude 48.5 so that the day
        // still has a time; Fajr and Isha are NOT borrowed from there (see below).
        if (!capped && abs(lat) > 48.5) {
            val keys = listOf("sunrise", "dhuhr", "asr", "maghrib")
            if (keys.any { !out.getValue(it).isFinite() }) {
                val f = compute(date, if (lat > 0) 48.5 else -48.5, lng, tz, key, true, asrJ)
                for (n in keys) if (!out.getValue(n).isFinite()) out[n] = f.getValue(n)
            }
        }
        // Fajr / Isha that never happen (the sun does not get 18 degrees below the horizon): "angle based" rule of
        // PrayTimes, the angle's share of the night, counted from sunrise / sunset. Without this the prayer had no
        // time at all and no adhan was ever scheduled for it (e.g. Egyptian method, 19.5 degrees, north of ~48 N).
        val sunrise = out.getValue("sunrise")
        val maghrib = out.getValue("maghrib")
        if (sunrise.isFinite() && maghrib.isFinite()) {
            val night = fix(sunrise - maghrib, 24.0)
            if (!out.getValue("fajr").isFinite()) out["fajr"] = sunrise - (m.fajr / 60) * night
            if (!out.getValue("isha").isFinite()) {
                val share = if (m.ishaMin != 0.0) m.ishaMin / 60 else m.isha / 60
                out["isha"] = maghrib + (if (m.ishaMin != 0.0) share else share * night)
            }
        }
        return out
    }
}

/** HTML `loc` object: DEFAULT_LOC = Dhaka. [tz] null = use the device's own offset (locTz). */
data class PrayerLocation(val lat: Double, val lon: Double, val label: String, val tz: Double? = null)

val DEFAULT_LOC = PrayerLocation(23.8103, 90.4125, "Dhaka (default)", 6.0)

val PRAYER_KEYS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
val IQAMA_STEPS = listOf(0, 5, 10, 15, 20, 25, 30, 45)
val IQAMA_DEFAULT = mapOf("fajr" to 20, "dhuhr" to 15, "asr" to 15, "maghrib" to 5, "isha" to 15)

/** The parts of the HTML `cfg` that the prayer logic reads. */
data class PrayerSettings(
    val method: String = "karachi",
    val asr: String = "auto", // auto | shafi | hanafi
    val notify: Boolean = false,
    val iqama: Map<String, Int> = IQAMA_DEFAULT,
    val location: PrayerLocation = DEFAULT_LOC,
)

/** Day's six instants in epoch millis: fajr, dhuhr, asr, maghrib, isha, sunrise (HTML ALL order); null = no value. */
class DaySchedule(val t: List<Long?>) {
    operator fun get(i: Int) = t[i]
    val sunrise: Long? get() = t[5]
}

object PrayerCalc {
    /** HTML locTz(at): hours offset of the location. */
    fun tzHours(loc: PrayerLocation, at: Long): Double =
        loc.tz ?: (TimeZone.getDefault().getOffset(at) / 3_600_000.0)

    /** HTML locTz() with no fixed tz: the device's own UTC offset in hours right now. */
    fun deviceTzHours(at: Long = System.currentTimeMillis()): Double =
        TimeZone.getDefault().getOffset(at) / 3_600_000.0

    /** The location's civil date for an instant (HTML local(d) read with getUTC*). */
    fun localDate(loc: PrayerLocation, at: Long): LocalDate =
        LocalDate.ofEpochDay(floor((at + tzHours(loc, at) * 3_600_000.0) / 86_400_000.0).toLong())

    fun asrJ(s: PrayerSettings) = when (s.asr) { "hanafi" -> 2; "shafi" -> 1; else -> 0 }

    /** HTML calc(shift): [dayShift] 0 = today, 1 = tomorrow. */
    fun calc(s: PrayerSettings, now: Long, dayShift: Int): DaySchedule {
        // calendar days, NOT now + 24 h: on a DST change day that would land on the wrong date
        val d = localDate(s.location, now).plusDays(dayShift.toLong())
        val r = PT.compute(d, s.location.lat, s.location.lon, 0.0, s.method, false, asrJ(s))
        val base = d.toEpochDay() * 86_400_000.0
        fun inst(k: String): Long? {
            val h = r.getValue(k)
            if (!h.isFinite()) return null
            return floor((base + h * 3_600_000.0) / 60_000.0 + 0.5).toLong() * 60_000L // JS Math.round
        }
        return DaySchedule(listOf("fajr", "dhuhr", "asr", "maghrib", "isha", "sunrise").map(::inst))
    }

    class Next(val index: Int, val at: Long, val progress: Float)

    /** HTML tick(): the next prayer after [now] and the progress-bar fraction (0..1). */
    fun next(today: DaySchedule, tomorrow: DaySchedule, now: Long): Next? {
        var ni = -1
        var nd: Long? = null
        for (i in 0 until 5) {
            val t = today[i]
            if (t != null && t > now) { ni = i; nd = t; break }
        }
        if (ni < 0 && tomorrow[0] != null) { ni = 0; nd = tomorrow[0] }
        if (nd == null) return null
        var pv: Long? = if (ni > 0) today[ni - 1] else today[4]?.let { it - 86_400_000L }
        if (ni == 0 && today[0] != null && nd > today[0]!! && today[4] != null) pv = today[4]
        val pw = if (pv != null) ((now - pv).toDouble() / (nd - pv)).coerceIn(0.0, 1.0) else 0.0
        return Next(ni, nd, pw.toFloat())
    }

    /** Umm al-Qura date of the local civil date. Null on failure. */
    fun hijriParts(d: LocalDate): Triple<Int, Int, Int>? = try {
        val h = HijrahChronology.INSTANCE.date(d)
        Triple(h.get(ChronoField.DAY_OF_MONTH), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.YEAR))
    } catch (e: Exception) { null }
}
