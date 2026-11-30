package com.islamic.sangi.ui.screens

// ======================================================================
// AudioReciters
// ======================================================================
/**
 * One reciter of the Quran Audio page (HTML `RC` entry in js/14-quran-audio.js).
 *
 *  - [fallback] = the fixed mp3quran server `fb` (null for a reciter that has none).
 *  - [api] = the server found in the mp3quran API (best "murattal / hafs" recording with all 114 surahs).
 *  - [matches] = HTML `m(s)`: does an API reciter name belong to this reciter?
 *
 * [api], [score] and [unavailable] are changed only by [QuranAudio] on the main thread.
 */
class Reciter(
    @androidx.annotation.StringRes val nameRes: Int,
    val fallback: String?,
    private val test: (String) -> Boolean,
) {
    var api: String? = null
    var score: Int? = null
    var unavailable: Boolean = false

    /** The reciter's name in the app language. */
    val name: String get() = com.islamic.sangi.logic.AppLang.s(nameRes)

    fun matches(apiName: String): Boolean = test(apiName)
}

object AudioReciters {
    private val ic = RegexOption.IGNORE_CASE
    private val afasy = Regex("afas[iy]", ic)
    private val basit = Regex("(abdul|abdel)\\s*-?\\s*(basit|baset|basset)", ic)
    private val saad = Regex("sa[a']?d", ic)
    private val ghamdi = Regex("gh?amdi", ic)
    private val taha = Regex("taha", ic)
    private val junaid = Regex("(jun[ae]?[iy]d|fun[ae]?[iy]d)", ic)

    /** Same order as the HTML `RC` array: the saved reciter is stored as this index. */
    val all: List<Reciter> = listOf(
        Reciter(com.islamic.sangi.R.string.rc_afasy, "https://server8.mp3quran.net/afs/") { afasy.containsMatchIn(it) },
        Reciter(com.islamic.sangi.R.string.rc_basit, "https://server7.mp3quran.net/basit/") { basit.containsMatchIn(it) },
        Reciter(com.islamic.sangi.R.string.rc_ghamdi, "https://server7.mp3quran.net/s_gmd/") {
            saad.containsMatchIn(it) && ghamdi.containsMatchIn(it)
        },
        Reciter(com.islamic.sangi.R.string.rc_junaid, null) { taha.containsMatchIn(it) && junaid.containsMatchIn(it) },
    )
}
