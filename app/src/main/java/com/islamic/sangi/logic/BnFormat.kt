package com.islamic.sangi.logic

import com.islamic.sangi.R

/**
 * Number, time and calendar-name helpers, ported from the HTML (bnD, bnT, BNWD, BNGM, BNMON).
 * Everything here follows the app language ([AppLang]): Bengali digits and day-words in Bengali,
 * Latin digits and 12-hour AM/PM in English. (The name is kept so that existing imports keep working.)
 */
object Bn {
    private const val DIGITS = "০১২৩৪৫৬৭৮৯"

    /** bnD(): Latin digits to Bengali digits (Bengali only; English keeps the text as it is). */
    fun digits(s: String): String =
        if (!AppLang.isBn) s else buildString { s.forEach { append(if (it in '0'..'9') DIGITS[it - '0'] else it) } }
    fun digits(n: Int) = digits(n.toString())

    /** Day-period word from a 24h hour (bnT). Bengali only. */
    fun period(h24: Int): String = when {
        h24 < 4 -> "রাত"
        h24 < 6 -> "ভোর"
        h24 < 12 -> "সকাল"
        h24 < 15 -> "দুপুর"
        h24 < 18 -> "বিকাল"
        h24 < 20 -> "সন্ধ্যা"
        else -> "রাত"
    }

    private fun h12(h24: Int) = if (h24 % 12 == 0) 12 else h24 % 12
    private fun mm(m: Int) = m.toString().padStart(2, '0')

    /** bnT(h, m, AM/PM): Bengali "ভোর ৫:০০", English "5:00 AM". */
    fun clock(h24: Int, m: Int): String =
        if (AppLang.isBn) period(h24) + " " + digits("${h12(h24)}:${mm(m)}")
        else "${h12(h24)}:${mm(m)} " + (if (h24 < 12) "AM" else "PM")

    /** Fixed per-prayer words used on the prayer-times row (PRD). Bengali only. */
    private val PRD_BN = mapOf("fajr" to "ভোর", "dhuhr" to "দুপুর", "asr" to "বিকাল", "maghrib" to "সন্ধ্যা", "isha" to "রাত", "sunrise" to "সকাল")

    /** fmtP(): Bengali "ভোর ৫:০০" (word fixed per prayer), English "5:00 AM". */
    fun prayerClock(key: String, h24: Int, m: Int): String =
        if (AppLang.isBn) (PRD_BN[key] ?: period(h24)) + " " + digits("${h12(h24)}:${mm(m)}") else clock(h24, m)

    private val KEYS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")

    val PRAYER_NAME: Map<String, String> get() = KEYS.zip(AppLang.arr(R.array.prayer_names)).toMap()

    /** java.time DayOfWeek.value 1 = Monday. */
    val WEEKDAY: List<String> get() = AppLang.arr(R.array.cal_weekdays)
    val MONTH: List<String> get() = AppLang.arr(R.array.cal_months)
    /** Short forms the Adhan page date line uses (BNWD / BNGM of the HTML), Monday first / January first. */
    val WEEKDAY_SHORT: List<String> get() = AppLang.arr(R.array.cal_weekdays_short)
    val MONTH_SHORT: List<String> get() = AppLang.arr(R.array.cal_months_short)
    val HIJRI_MONTH: List<String> get() = AppLang.arr(R.array.cal_hijri_months)
}
