package com.islamic.sangi.logic

/**
 * The language used while the person has not chosen one in Settings: Bengali in Bangladesh, English elsewhere.
 * No location permission and no GPS: the country comes from what the phone already knows. Pure Kotlin.
 */
object DefaultLang {
    /**
     * [networkCountry] = the country of the mobile network the phone is on now (where it is), [simCountry] = the country of
     * the SIM, [timeZone] = the phone's time zone id. The first one that is known decides; the phone language does not.
     */
    fun isBangladesh(networkCountry: String?, simCountry: String?, timeZone: String?): Boolean {
        for (c in listOf(networkCountry, simCountry)) {
            val iso = c?.trim().orEmpty()
            if (iso.length == 2) return iso.equals("bd", ignoreCase = true)
        }
        return timeZone == "Asia/Dhaka" || timeZone == "Asia/Dacca" // no SIM (tablet, Wi-Fi only)
    }
}
