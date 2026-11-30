package com.islamic.sangi.logic

import android.content.Context
import android.util.JsonReader
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Quran text (HTML `QURAN_DATA`: [surah][ayah] = [arabic, bengali]), plus the English translation (Saheeh International).
 *
 * Source: assets/quran.json = [arabic, bengali, english], exported from the HTML + tools/import_english.py (114 surahs, 6236 ayahs, UTF-8, never hand-edit: regenerate).
 * Numbers are 1-based everywhere, like [QuranIndex.AYAHS] (index s - 1), [ReaderTarget] and [Bookmark]:
 * surah 1..114, ayah 1..QuranIndex.AYAHS[s - 1].
 *
 * The file is read once, on a background thread, and kept in memory (three flat string arrays).
 * Never call [loadBlocking] on the main thread: use [load] (suspend) or check [cached] first.
 */
object QuranData {
    private const val ASSET = "quran.json"
    private const val SURAHS = 114
    private const val TOTAL = 6236

    /**
     * The loaded text. [ar], [bn] and [en] hold all ayahs in Quran order (index 0 = 1:1, last = 114:6).
     * [start] has 115 entries: start[s - 1] is the flat index of ayah 1 of surah s, start[114] = 6236.
     */
    class Data internal constructor(
        private val ar: Array<String>,
        private val bn: Array<String>,
        private val en: Array<String>,
        private val start: IntArray,
    ) {
        val total: Int get() = ar.size

        /** True if (s, a) is a real ayah (HTML okRef). */
        fun has(s: Int, a: Int): Boolean = s in 1..SURAHS && a >= 1 && a <= start[s] - start[s - 1]

        /** Flat index (0-based, Quran order) of ayah [a] of surah [s]. Caller checks [has]. */
        fun index(s: Int, a: Int): Int = start[s - 1] + (a - 1)

        /** Arabic text of ayah [a] of surah [s]. */
        fun arabic(s: Int, a: Int): String = ar[index(s, a)]

        /** Bengali translation of ayah [a] of surah [s]. */
        fun bengali(s: Int, a: Int): String = bn[index(s, a)]

        /** Translation in the app language (for display; search still uses [bengali] / [bengaliAt]). */
        fun translation(s: Int, a: Int): String = translationAt(index(s, a))

        /** [translation] by flat index. */
        fun translationAt(i: Int): String = if (AppLang.isBn) bn[i] else en[i]

        /** English translation by flat index (for the English search index and word list). */
        fun englishAt(i: Int): String = en[i]

        /** Arabic text by flat index (for loops over the whole Quran). */
        fun arabicAt(i: Int): String = ar[i]

        /** Bengali translation by flat index. */
        fun bengaliAt(i: Int): String = bn[i]

        /** Surah number (1..114) of a flat index. */
        fun surahAt(i: Int): Int {
            var lo = 0
            var hi = SURAHS - 1
            while (lo < hi) {
                val mid = (lo + hi + 1) ushr 1
                if (start[mid] <= i) lo = mid else hi = mid - 1
            }
            return lo + 1
        }

        /** Ayah number (1-based, inside its surah) of a flat index. */
        fun ayahAt(i: Int): Int = i - start[surahAt(i) - 1] + 1
    }

    @Volatile
    private var data: Data? = null

    /** The text if it is already loaded, else null (safe on the main thread). */
    fun cached(): Data? = data

    /** Loads on the IO dispatcher (first call reads the file, later calls return at once). */
    suspend fun load(c: Context): Data = data ?: withContext(Dispatchers.IO) { loadBlocking(c) }

    /** Blocking load. Background thread only. Throws IllegalStateException if the asset does not match [QuranIndex]. */
    @Synchronized
    fun loadBlocking(c: Context): Data {
        data?.let { return it }
        val d = parse(c.applicationContext)
        data = d
        return d
    }

    private fun parse(c: Context): Data {
        val ar = ArrayList<String>(TOTAL)
        val bn = ArrayList<String>(TOTAL)
        val en = ArrayList<String>(TOTAL)
        val counts = IntArray(SURAHS)
        c.assets.open(ASSET).use { input ->
            JsonReader(BufferedReader(InputStreamReader(input, Charsets.UTF_8), 64 * 1024)).use { r ->
                var s = 0
                r.beginArray()
                while (r.hasNext()) {
                    check(s < SURAHS) { "quran.json: more than $SURAHS surahs" }
                    var n = 0
                    r.beginArray()
                    while (r.hasNext()) {
                        r.beginArray()
                        ar.add(r.nextString())
                        bn.add(r.nextString())
                        en.add(r.nextString())
                        r.endArray()
                        n++
                    }
                    r.endArray()
                    counts[s] = n
                    s++
                }
                r.endArray()
                check(s == SURAHS) { "quran.json: $s surahs instead of $SURAHS" }
            }
        }
        val start = IntArray(SURAHS + 1)
        for (i in 0 until SURAHS) {
            check(counts[i] == QuranIndex.AYAHS[i]) {
                "quran.json: surah ${i + 1} has ${counts[i]} ayahs, QuranIndex says ${QuranIndex.AYAHS[i]}"
            }
            start[i + 1] = start[i] + counts[i]
        }
        check(start[SURAHS] == TOTAL && ar.size == TOTAL && bn.size == TOTAL && en.size == TOTAL) { "quran.json: wrong total" }
        return Data(ar.toTypedArray(), bn.toTypedArray(), en.toTypedArray(), start)
    }
}
