package com.islamic.sangi.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.em
import com.islamic.sangi.R
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.Bookmark
import com.islamic.sangi.logic.LastRead
import com.islamic.sangi.logic.QuranData
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.logic.SxData
import com.islamic.sangi.logic.SxSyn
import java.math.BigDecimal
import java.text.Collator
import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ======================================================================
// Page logic (pure Kotlin): the pills, the plain lists, the text helpers
// ======================================================================
/** The four pills of #quranTabs (HTML data-tab: surah | juz | bm | word). */
enum class QuranTab(val key: String) {
    Surah("surah"), Juz("juz"), Bookmarks("bm"), Word("word");

    companion object {
        fun fromKey(k: String) = values().firstOrNull { it.key == k } ?: Surah
    }
}

/** One `.item` of #quranList. [arabic] is the `.ar-name` (surah rows only). (s, a) = what the row opens. */
data class QuranRow(val num: String, val title: String, val sub: String, val arabic: String?, val s: Int, val a: Int)

/** Why the list is empty: nothing matched, nothing is saved, or the search index is still being built. */
enum class QuranEmpty { NoMatch, NoBookmarks, Loading }

data class QuranUiState(
    val tab: QuranTab = QuranTab.Surah,
    val query: String = "",
    val rows: List<QuranRow> = emptyList(),
    val empty: QuranEmpty? = null,
    /** Smart-search rows (Surah pill with a text, HTML SX.run); null = show [rows]. */
    val results: List<SxRow>? = null,
    /** Words pill (HTML SX.words); null = not built yet or another pill. */
    val words: WordsView? = null,
)

/** Text helpers of the HTML (bnQ, bnN, normLat, normAr) used by the list filters. */
object QuranText {
    private val bnDigits = Regex("[০-৯]")
    private val arDigits = Regex("[٠-٩]")
    private val faDigits = Regex("[۰-۹]")
    private val dropForBn = Regex("['\u2019\u02BB\u02BF`\\-\u200C\u200D\\s]")
    private val dropForLat = Regex("['\u2019\u02BB\u02BF`\\-\\s]")
    private val arMarks = Regex("[\u064B-\u065F\u0670\u0640\u06D6-\u06ED\uFEFF]")
    private val arAlef = Regex("[\u0671\u0622\u0623\u0625]")

    /** bnQ(): NFC, Bengali / Arabic-Indic / Persian digits to Latin digits, lower case. */
    fun bnQ(t: String): String = Normalizer.normalize(t, Normalizer.Form.NFC)
        .replace(bnDigits) { (it.value[0].code - 0x09E6).toString() }
        .replace(arDigits) { (it.value[0].code - 0x0660).toString() }
        .replace(faDigits) { (it.value[0].code - 0x06F0).toString() }
        .lowercase()

    /** bnN(): bnQ without apostrophes, hyphens, joiners and spaces. */
    fun bnN(t: String): String = bnQ(t).replace(dropForBn, "").replace(SxText.SPACE, "") // JS \s is wider than Java \s

    /** normLat(): lower case without apostrophes, hyphens and spaces. */
    fun normLat(t: String): String = t.lowercase().replace(dropForLat, "").replace(SxText.SPACE, "")

    /** normAr(): strips marks / tatweel, unifies alef, teh marbuta and yeh forms. */
    fun normAr(t: String): String = t
        .replace(arMarks, "")
        .replace(arAlef, "\u0627")
        .replace("\u0629", "\u0647")
        .replace("\u0649", "\u064A")
}

/** HTML quranRows() for the Surah / Juz / Bookmarks pills. (Surah pill with a text goes to the smart search, Words pill to SxWords.) */
object QuranList {

    fun build(tab: QuranTab, rawQuery: String, bookmarks: List<Bookmark>): QuranUiState {
        val q = QuranText.bnQ(rawQuery.trim())
        val qn = QuranText.normLat(q)
        val qb = QuranText.bnN(q)
        val isNum = q.isNotEmpty() && q.all { it in '0'..'9' }
        val qNum = if (isNum) q.toLongOrNull() else null
        val en = QuranIndex.EN
        val bn = QuranIndex.BN
        val rows = ArrayList<QuranRow>()

        when (tab) {
            QuranTab.Surah -> {
                // A non-empty text never gets here (QuranViewModel sends it to the smart search, HTML SX.run); this is the plain list.
                for (i in 0 until 114) {
                    rows += QuranRow(
                        Bn.digits(i + 1), QuranIndex.names[i], AppLang.p(R.plurals.sx_ayahs, QuranIndex.AYAHS[i], Bn.digits(QuranIndex.AYAHS[i])), QuranIndex.AR[i], i + 1, 1,
                    )
                }
            }
            QuranTab.Juz -> QuranIndex.JUZ_START.forEachIndexed { i, (s, a) ->
                if (q.isNotEmpty()) {
                    val hit = if (isNum) (i + 1).toLong() == qNum
                    else QuranText.normLat("Juz ${i + 1} Para ${i + 1} ${en[s - 1]}").contains(qn) ||
                        QuranText.bnN("জুজ পারা ${i + 1} ${bn[s - 1]}").contains(qb)
                    if (!hit) return@forEachIndexed
                }
                rows += QuranRow(
                    Bn.digits(i + 1), AppLang.s(R.string.sx_para_fmt, Bn.digits(i + 1)), AppLang.s(R.string.sx_start_fmt, QuranIndex.names[s - 1], Bn.digits(a)), null, s, a,
                )
            }
            QuranTab.Bookmarks -> for (b in bookmarks) {
                if (b.type != "ayah") continue
                if (q.isNotEmpty()) {
                    val hit = if (isNum) b.s.toLong() == qNum
                    else QuranText.normLat(en[b.s - 1] + b.a).contains(qn) || QuranText.bnN(bn[b.s - 1] + b.a).contains(qb)
                    if (!hit) continue
                }
                rows += QuranRow(Bn.digits(b.s), AppLang.s(R.string.sx_ref_fmt, QuranIndex.names[b.s - 1], Bn.digits(b.a)), AppLang.s(R.string.sx_saved_ayah), null, b.s, b.a)
            }
            QuranTab.Word -> Unit // handled by SxWords
        }

        val empty = when {
            tab == QuranTab.Word || rows.isNotEmpty() -> null
            tab == QuranTab.Bookmarks && q.isEmpty() -> QuranEmpty.NoBookmarks
            else -> QuranEmpty.NoMatch
        }
        return QuranUiState(tab, rawQuery, rows, empty)
    }
}

// ======================================================================
// Search index and name matching: SxText, SxIndex, SxNames, SxHighlight, SxJuz
// ======================================================================
/*
 * The search index and the name matching of the HTML smart search (SX). Pure Kotlin, no UI.
 * [SxSearch] (the main search) and [SxRows] use these pieces.
 *
 * JS vs Kotlin: JS `\s` is wider than Java `\s` (no-break space, BOM, ...), so every `\s` of the HTML
 * is [SxText.WS] here; JS `$` is the very end of the text, so `\z` is used.
 */

/** HTML fb0 / fb / fbn / skAr / skBn / skLat / cz / qsk. All results are the same strings the browser gives. */
object SxText {
    /** JS `\s`. */
    const val WS = "[\\s\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]"
    val SPACE = Regex(WS)
    val SPACES = Regex("$WS+")

    private val joiners = Regex("[\u200C\u200D]")
    private val marks = Regex("[\u0981\u0983]")
    private val sadhuSpaceEnd = Regex("\u09CD(?=$WS|\\z)")
    private val punct = Regex("[\u0964,;:!?()\\[\\]\"\u201C\u201D\u2018\u2019'\\-\u2013\u2014\u2022\u00B7]")
    private val shaSsa = Regex("[\u09B6\u09B7]")
    private val bengali = Regex("[\u0980-\u09FF]")
    private val repeated = Regex("(.)\\1+")
    private val notLatin = Regex("[^a-z]")

    /** HTML fb0(): Bengali spelling folded to one form. */
    fun fb0(t: String): String = Normalizer.normalize(t, Normalizer.Form.NFC)
        .replace(joiners, "")
        .replace("\u09A1\u09BC", "\u09B0")
        .replace("\u09A2\u09BC", "\u09A2")
        .replace("\u09AF\u09BC", "\u09AF")
        .replace("\u09BC", "")
        .replace(marks, "")
        .replace("\u09C0", "\u09BF")
        .replace("\u09C2", "\u09C1")
        .replace("\u0988", "\u0987")
        .replace("\u098A", "\u0989")
        .replace("\u09A3", "\u09A8")
        .replace(shaSsa, "\u09B8")
        .replace("\u09CE", "\u09A4")
        .replace("\u09CD\u09AC", "")
        .replace(sadhuSpaceEnd, "")

    /** HTML fb(): bnQ + fb0, punctuation to spaces, single spaces. */
    fun fb(t: String): String = fb0(QuranText.bnQ(t))
        .replace(punct, " ")
        .replace(SPACES, " ")
        .trim(' ')

    /** HTML fbn(): fb without any space. */
    fun fbn(t: String): String = fb(t).replace(SPACE, "")

    /** HTML skAr(): sound key of Arabic text. */
    fun skAr(t: String): String {
        val s = QuranText.normAr(t)
        val o = StringBuilder()
        for (ch in s) SxData.AM[ch]?.let { o.append(it) }
        return o.toString()
    }

    /** HTML skBn(): sound key of Bengali text. */
    fun skBn(t: String): String {
        val s = Normalizer.normalize(fb0(t), Normalizer.Form.NFC)
        val o = StringBuilder()
        for (ch in s) SxData.BM[ch]?.let { o.append(it) }
        return o.toString()
    }

    /** HTML skLat(): sound key of Latin text. */
    fun skLat(t: String): String {
        val s = t.lowercase()
            .replace("kh", "k").replace("sh", "s").replace("th", "t").replace("dh", "d")
            .replace("gh", "g").replace("ph", "b").replace("ch", "j")
            .replace(notLatin, "")
        val o = StringBuilder()
        for (ch in s) SxData.LM[ch]?.let { o.append(it) }
        return o.toString()
    }

    /** HTML cz(): collapse repeated letters. */
    fun cz(x: String): String = x.replace(repeated, "$1")

    /** HTML qsk(): sound key of a query (Bengali or Latin). */
    fun qsk(t: String): String = cz(if (bengali.containsMatchIn(t)) skBn(t) else skLat(t))
}

/**
 * HTML IDX = build(): per ayah (Quran order, same flat index as [QuranData.Data]) the normalised Arabic
 * [ar], the folded Bengali [bf] and the Arabic sound key [sk].
 */
class SxIndex private constructor(
    private val data: QuranData.Data,
    val ar: Array<String>,
    val bf: Array<String>,
    val sk: Array<String>,
) {
    val n: Int get() = ar.size

    /** The English translation index, built on first use. */
    val english: SxEnglish.Index by lazy { SxEnglish.Index(Array(n) { data.englishAt(it) }) }

    /** HTML `I.skc` (trans): the sound keys with repeated letters collapsed. */
    val skc: Array<String> by lazy { Array(sk.size) { SxText.cz(sk[it]) } }

    /**
     * HTML VOC / VOCK (fuzzyAlts): every translation word of 3+ letters with its count, in the order a JS object lists its keys
     * (integer-like keys first, ascending; the others in first-seen order).
     */
    val vocab: Pair<List<String>, Map<String, Int>> by lazy {
        val m = LinkedHashMap<String, Int>()
        for (t in bf) for (w in t.split(" ")) if (w.length >= 3) m[w] = (m[w] ?: 0) + 1
        val isIdx = { k: String -> k == "0" || (k.length <= 10 && k[0] in '1'..'9' && k.all { it in '0'..'9' } && k.toLong() < 4294967295L) }
        val ints = m.keys.filter(isIdx).sortedBy { it.toLong() }
        val keys = ints + m.keys.filter { !isIdx(it) }
        keys to m
    }

    /** Surah (1..114) of a flat index (HTML ref[i][0]). */
    fun surahAt(i: Int): Int = data.surahAt(i)

    /** Ayah (1-based) of a flat index (HTML ref[i][1]). */
    fun ayahAt(i: Int): Int = data.ayahAt(i)

    /** HTML ser(s, a): flat index of an ayah. Caller checks the numbers. */
    fun ser(s: Int, a: Int): Int = data.index(s, a)

    /** HTML rangeList(s, a1, a2): flat indexes of ayahs a1..a2 (a2 optional, cut to the surah, at most 60). */
    fun range(s: Int, a1: Int, a2: Int?): List<Int> {
        val last = minOf(if (a2 == null || a2 == 0) a1 else a2, QuranIndex.AYAHS[s - 1]) // JS `a2 || a1`
        val r = ArrayList<Int>()
        var x = a1
        while (x <= last && r.size < 60) {
            r += ser(s, x)
            x++
        }
        return r
    }

    companion object {
        @Volatile
        private var cached: SxIndex? = null

        /** The index if it is already built, else null (safe on the main thread). */
        fun cached(): SxIndex? = cached

        /** Builds on the IO dispatcher (loads the Quran text first if needed); later calls return at once. */
        suspend fun load(c: Context): SxIndex {
            // After a switch Bengali -> English in the same process the index already exists: build the English part off the main thread too
            cached?.let { ix ->
                if (!AppLang.isBn) withContext(Dispatchers.Default) { ix.english.vocab; ix.english.stemVocab }
                return ix
            }
            return withContext(Dispatchers.IO) { buildBlocking(QuranData.loadBlocking(c)).also {
                it.vocab; it.skc
                if (!AppLang.isBn) { it.english.vocab; it.english.stemVocab }
            } }
        }

        /** Blocking build. Background thread only (about 6200 ayahs). */
        @Synchronized
        fun buildBlocking(data: QuranData.Data): SxIndex {
            cached?.let { return it }
            val n = data.total
            val ar = Array(n) { QuranText.normAr(data.arabicAt(it)).replace(SxText.SPACES, " ") }
            val bf = Array(n) { SxText.fb(data.bengaliAt(it)) }
            val sk = Array(n) { SxText.skAr(data.arabicAt(it)) }
            return SxIndex(data, ar, bf, sk).also { cached = it }
        }
    }
}

/** Surah name keys (HTML SNK = snk()): [k] = fold-matching keys, [sk] = sound keys. */
class SurahKey(val k: List<String>, val sk: List<String>)

/** HTML snk(), findSurahs(), resolve(): which surah(s) a typed text means. Indexes are 0-based (surah - 1). */
object SxNames {
    private val article = Regex(
        "^(\u0986\u09B2|\u0986\u09A8|\u0986\u09B0|\u0986\u09B8|\u0986\u09A4|\u0986\u09A6|\u0986\u09AF|\u0986\u09B8|" +
            "al|an|ar|as|at|ad|az|ash|\u0627\u0644)",
    )

    val keys: List<SurahKey> by lazy {
        (0 until 114).map { i ->
            val n = QuranIndex.EN[i]
            val bn0 = QuranIndex.BN[i]
            val k = ArrayList<String>()
            for (x in listOf(SxText.fbn(bn0), QuranText.normLat(n), QuranText.normAr(QuranIndex.AR[i]).replace(SxText.SPACE, ""))) {
                if (x.isEmpty()) continue
                k += x
                val y = x.replace(article, "")
                if (y.isNotEmpty() && y != x) k += y
            }
            val sv = ArrayList<String>()
            for (c in listOf(SxText.skBn(bn0), SxText.skLat(n))) {
                val x = SxText.cz(c)
                if (x.isNotEmpty()) {
                    sv += x
                    if (x.length > 3) sv += x.substring(1)
                }
            }
            SurahKey(k, sv)
        }
    }

    /** HTML findSurahs(t): every surah whose name contains the text, or whose sound key starts with it. */
    fun find(t: String): List<Int> {
        val f = SxText.fbn(t)
        val l = QuranText.normLat(t)
        val a = QuranText.normAr(t).replace(SxText.SPACE, "")
        val q = SxText.qsk(t)
        val r = ArrayList<Int>()
        if (f.isEmpty() && l.isEmpty() && a.isEmpty()) return r
        keys.forEachIndexed { i, key ->
            // an empty key (a text of only punctuation such as "?") would match every surah: indexOf("") is 0
            val byName = key.k.any { x -> (f.isNotEmpty() && x.indexOf(f) >= 0) || (l.isNotEmpty() && x.indexOf(l) >= 0) || (a.isNotEmpty() && x.indexOf(a) >= 0) }
            val bySound = q.length >= 3 && key.sk.any { x -> x.indexOf(q) == 0 }
            if (byName || bySound) r += i
        }
        return r
    }

    /** HTML resolve(t): the one surah the text clearly means, else -1. */
    fun resolve(t: String): Int {
        val f = SxText.fbn(t)
        val l = QuranText.normLat(t)
        val a = QuranText.normAr(t).replace(SxText.SPACE, "")
        val q = SxText.qsk(t)
        if (f.isEmpty() && l.isEmpty() && a.isEmpty()) return -1
        val ex = ArrayList<Int>()
        val st = ArrayList<Int>()
        keys.forEachIndexed { i, key ->
            if (key.k.any { x -> x == f || x == l || x == a }) ex += i
            else if (key.k.any { x -> (f.isNotEmpty() && x.indexOf(f) == 0) || (l.isNotEmpty() && x.indexOf(l) == 0) || (a.isNotEmpty() && x.indexOf(a) == 0) }) st += i
        }
        if (ex.size == 1) return ex[0]
        if (ex.isEmpty() && st.size == 1) return st[0]
        if (ex.isEmpty() && st.isEmpty() && q.length >= 2) {
            val sx = ArrayList<Int>()
            keys.forEachIndexed { i, key -> if (key.sk.indexOf(q) >= 0) sx += i }
            if (sx.size == 1) return sx[0]
        }
        return -1
    }
}

/** One piece of a highlighted verse text: [mark] = the word matched a search token. */
class SxPiece(val text: String, val mark: Boolean)

/** HTML hl() result: pieces, with "… " before and " …" after when the text was cut. */
class SxHl(val cutStart: Boolean, val pieces: List<SxPiece>, val cutEnd: Boolean)

object SxHighlight {
    /** JS `raw.split(/(\s+)/)`: text, space run, text, ... (starts and ends with text, which may be empty). */
    private fun splitKeep(raw: String): List<String> {
        val out = ArrayList<String>()
        var cur = 0
        for (m in SxText.SPACES.findAll(raw)) {
            out += raw.substring(cur, m.range.first)
            out += m.value
            cur = m.range.last + 1
        }
        out += raw.substring(cur)
        return out
    }

    /** HTML hl(raw, toks): marks the words whose folded form contains a token, and cuts to 16 pieces before / 44 after the first hit. */
    fun hl(raw: String, toks: List<String>): SxHl {
        val w = splitKeep(raw)
        var first = -1
        val marked = BooleanArray(w.size)
        w.forEachIndexed { k, x ->
            if (SxText.SPACES.replace(x, "").isEmpty()) return@forEachIndexed
            val f = SxText.fb(x)
            val hit = toks.any { t -> t.isNotEmpty() && f.indexOf(t) >= 0 }
            if (hit && first < 0) first = k
            marked[k] = hit
        }
        if (first < 0) first = 0
        val a = maxOf(0, first - 16)
        val b = minOf(w.size, first + 44)
        val pieces = (a until b).map { SxPiece(w[it], marked[it]) }
        return SxHl(a > 0, pieces, b < w.size)
    }
}

/** HTML juzSurahs(j): surah indexes (0-based) touched by Juz j (0-based). */
object SxJuz {
    fun surahs(j: Int): List<Int> {
        val js = QuranIndex.JUZ_START
        val a = js[j].first
        val e = if (j < 29) (if (js[j + 1].second == 1) js[j + 1].first - 1 else js[j + 1].first) else 114
        return (a..e).map { it - 1 }
    }
}

// ======================================================================
// Smart search: SxSearch (HTML SX.run) and SxRows
// ======================================================================
/*
 * SX.run of the HTML smart search (surahItem, juzItem, ayItem / head / ayList, juzBlock, run, SX.more).
 *
 * What is here: understanding the query: special words (random, today, last read, bookmark, sajdah, makki / madani,
 * biggest / smallest, first / last surah), famous ayahs (FAM), "N ayahs", "ayah N", para / juz (number and name), surah
 * number, references (2:255, "সূরা বাকারা ২৫৫", ranges, "last N"), and the surah-name matches of the general search.
 *
 * The HTML builds one HTML string. Here the same thing is a list of [SxItem] (what the string is made of) and [SxRows]
 * turns it into the texts the screen shows. Pure Kotlin, no Android classes.
 *
 * JS vs Kotlin: JS `\s` is wider than Java `\s` (see [SxText.WS]); JS `$` is the very end of the text (`\z`); JS `\b` is ASCII;
 * numbers are parsed like JS `+m[1]` (Double), so a huge digit string behaves like in the browser.
 */

/** One part of the result list: `.group-title`, `.item` (surah / juz / ayah) or `.pill-more`. */
sealed class SxItem {
    /** HTML head(t, n): `.group-title` with " · " + the count in Bengali digits when [count] is given. */
    data class Head(val title: String, val count: Int? = null) : SxItem()

    /** HTML surahItem(i): [i] = surah - 1. */
    data class Surah(val i: Int) : SxItem()

    /** HTML juzItem(j): [j] = juz - 1. */
    data class Juz(val j: Int) : SxItem()

    /** HTML ayItem(sr, toks, showAr): [flat] = flat ayah index (HTML `ser`), [toks] = words to highlight. */
    data class Ayah(val flat: Int, val showAr: Boolean, val toks: List<String>? = null, val english: Boolean = false) : SxItem()

    /** HTML `.pill-more` (data-more = [type]); [left] ayahs are still hidden. */
    data class More(val type: String, val left: Int) : SxItem()

    /** HTML `.muted.muted-pad` line (the "close words" note of the typo help). */
    data class Note(val text: String) : SxItem()
}

/** What run() needs besides the text: the index, the saved ayahs (newest first), the last read ayah, a clock and a random source. */
class SxEnv(
    val index: SxIndex,
    val bookmarks: List<Bookmark>,
    val last: LastRead?,
    val nowMs: () -> Long = { System.currentTimeMillis() },
    val random: (Int) -> Int = { n -> Random.nextInt(n) },
)

/**
 * HTML SX.run and SX.more. Keeps the same module state as the HTML: LIM (how many rows of each list are shown), lastQ and
 * surahHit, so "আরও দেখান" and the 5-rows-after-a-surah-hit rule behave the same. Use one instance for the page.
 */
class SxSearch {
    private var lim = HashMap<String, Int>()
    private var lastQ = ""
    private var surahHit = false

    /** HTML SX.more(t) for the ayah lists: 40 more... the HTML adds 60 to what is shown (40 if nothing was set). */
    fun more(type: String) {
        lim[type] = (lim[type] ?: 40) + 60
    }

    // ---- helpers (head / ayList / juzBlock) ----
    private fun head(t: String, n: Int? = null) = SxItem.Head(t, n)

    private fun ayList(title: String, type: String, list: List<Int>, showAr: Boolean, toks: List<String>? = null, english: Boolean = false): List<SxItem> {
        if (list.isEmpty()) return emptyList()
        val limit = lim[type] ?: (if (surahHit) 5 else 40)
        val out = ArrayList<SxItem>()
        out += head(title, list.size)
        for (sr in list.take(limit)) out += SxItem.Ayah(sr, showAr, toks, english)
        if (list.size > limit) out += SxItem.More(type, list.size - limit)
        return out
    }

    private fun juzBlock(j: Int): List<SxItem> {
        val out = ArrayList<SxItem>()
        out += head(AppLang.s(R.string.sx_h_para))
        out += SxItem.Juz(j)
        val ss = SxJuz.surahs(j)
        out += head(AppLang.s(R.string.sx_h_para_surahs), ss.size)
        for (i in ss) out += SxItem.Surah(i)
        return out
    }

    private fun ayahs(idx: List<Int>, showAr: Boolean) = idx.map { SxItem.Ayah(it, showAr) }

    /**
     * HTML run(raw, noPart). Empty list = the HTML returned "" (the page then shows "আপনার খোঁজার সাথে কিছু মেলেনি।").
     * [noPart] = HTML `window.__sxNoPart`: set when topic cards are shown above, so the Bengali search leaves out the
     * "partial match" list and the sound fallback.
     */
    fun run(raw: String, env: SxEnv, noPart: Boolean = false): List<SxItem> {
        val I = env.index
        val q = SxText.SPACES.replace(QuranText.bnQ(jsTrim(raw)), " ")
        if (q.isEmpty()) return emptyList()
        if (q != lastQ) {
            lim = HashMap()
            lastQ = q
        }
        val qs = q.split(" ").joinToString(" ") { w -> SxData.NW[w]?.toString() ?: w }

        // ---- special words ----
        if (RANDOM.matches(q)) return listOf(head(AppLang.s(R.string.sx_h_random)), SxItem.Ayah(env.random(I.n), true))
        if (TODAY.containsMatchIn(q)) {
            val day = Math.floorDiv(env.nowMs(), 86_400_000L)
            return listOf(head(AppLang.s(R.string.sx_h_today)), SxItem.Ayah((day % I.n).toInt(), true))
        }
        if (LASTREAD.matches(q)) {
            val l = env.last ?: return emptyList()
            return listOf(head(AppLang.s(R.string.sx_h_lastread))) + ayList(AppLang.s(R.string.sx_h_lastread), "lr", listOf(I.ser(l.s, l.a)), false)
        }
        if (BOOKMARK.containsMatchIn(q)) {
            val bl = env.bookmarks.filter { it.type == "ayah" }.map { I.ser(it.s, it.a) }
            return if (bl.isNotEmpty()) ayList(AppLang.s(R.string.sx_h_bookmark), "bm", bl, false) else emptyList()
        }
        if (SAJDA.containsMatchIn(q)) {
            return listOf(head(AppLang.s(R.string.sx_h_sajda))) + ayahs(SxData.SAJ.map { I.ser(it.first, it.second) }, false)
        }
        val makki = MAKKI.containsMatchIn(q)
        val madani = MADANI.containsMatchIn(q)
        if (makki || madani) {
            val l = (0 until 114).filter { (QuranIndex.MADANI.contains(it + 1)) == madani }
            return listOf(head(AppLang.s(if (madani) R.string.sx_h_madani else R.string.sx_h_makki), l.size)) + l.map { SxItem.Surah(it) }
        }
        if (BIGSMALL.containsMatchIn(q)) {
            val big = BIG.containsMatchIn(q)
            var best = 0
            QuranIndex.AYAHS.forEachIndexed { i, n -> if (if (big) n > QuranIndex.AYAHS[best] else n < QuranIndex.AYAHS[best]) best = i }
            return listOf(head(AppLang.s(if (big) R.string.sx_h_biggest else R.string.sx_h_smallest)), SxItem.Surah(best))
        }
        if (FIRST.matches(q)) return listOf(head(AppLang.s(R.string.sx_h_first)), SxItem.Surah(0))
        if (LASTSURAH.matches(q)) return listOf(head(AppLang.s(R.string.sx_h_lastsurah)), SxItem.Surah(113))

        // ---- famous ayahs ----
        val fq = SxText.fb(q)
        for (f in SxData.FAM) {
            if (fq == SxText.fb(f.name)) return listOf(head(f.name)) + ayahs(I.range(f.s, f.a1, f.a2), true)
        }

        if (!AppLang.isBn) {
            val key = QuranText.normLat(q).removePrefix("the")
            EN_FAMOUS.firstOrNull { f -> key in f.keys }?.let { f ->
                return listOf(head(f.title)) + ayahs(I.range(f.s, f.a1, f.a2), true)
            }
        }

        // ---- number of ayahs ----
        AYAH_COUNT.find(qs)?.let { m ->
            val c = jsNum(m.groupValues[1])
            val l2 = (0 until 114).filter { QuranIndex.AYAHS[it].toDouble() == c }
            return if (l2.isNotEmpty()) listOf(head(AppLang.s(R.string.sx_h_with_n_fmt, Bn.digits(jsStr(c))), l2.size)) + l2.map { SxItem.Surah(it) }
            else listOf(head(AppLang.s(R.string.sx_none_with_n)))
        }
        AYAH_N.find(qs)?.let { m ->
            val an = jsNum(m.groupValues[1])
            // HTML ser(i + 1, 0) would point to the ayah before it (and to -1 for the first surah, which makes the page throw): ayah 0 has no result here
            val l3 = if (an >= 1) (0 until 114).filter { QuranIndex.AYAHS[it] >= an }.map { I.ser(it + 1, an.toInt()) } else emptyList()
            return ayList(AppLang.s(R.string.sx_h_ayah_n_fmt, Bn.digits(jsStr(an))), "an", l3, false)
        }

        // ---- para / juz ----
        (JUZ_A.find(qs) ?: JUZ_B.find(qs))?.let { m ->
            val j = jsNum(m.groupValues[1])
            return if (j in 1.0..30.0) juzBlock(j.toInt() - 1) else listOf(head(AppLang.s(R.string.sx_err_para_range)))
        }
        var ji = -1
        SxData.JN.forEachIndexed { k, n ->
            val f = SxText.fb(n)
            if (fq.length >= 3 &&
                (f == fq || SxText.SPACE.replace(f, "") == SxText.SPACE.replace(fq, "") || (fq.length >= 4 && f.indexOf(fq) == 0))
            ) ji = k
        }
        if (ji >= 0) return juzBlock(ji)

        // ---- surah number ----
        SURAH_NO.find(qs)?.let { m ->
            val n = jsNum(m.groupValues[1])
            val sr = SURAH_WORD.containsMatchIn(qs)
            if (n >= 1 && n <= 114) {
                val h = ArrayList<SxItem>()
                h += head(AppLang.s(R.string.sx_h_surah))
                h += SxItem.Surah(n.toInt() - 1)
                if (!sr && n <= 30) {
                    h += head(AppLang.s(R.string.sx_h_para))
                    h += SxItem.Juz(n.toInt() - 1)
                }
                return h
            }
            if (!sr && n > 114 && n <= 6236) return listOf(head(AppLang.s(R.string.sx_h_quran_n_fmt, Bn.digits(jsStr(n)))), SxItem.Ayah(n.toInt() - 1, true))
            return listOf(head(AppLang.s(R.string.sx_err_surah_range)))
        }

        // ---- reference ----
        val s0 = jsTrim(
            SxText.SPACES.replace(
                REMOVE_BN.replace(REMOVE_EN.replace(qs, " "), " "),
                " ",
            ),
        )
        REF_NUM.find(s0)?.let { m ->
            val ss = m.groupValues[1].toInt()
            val aa = m.groupValues[2].toInt()
            val ab = m.groups[3]?.value?.toInt() ?: aa
            if (ss < 1 || ss > 114) return listOf(head(AppLang.s(R.string.sx_err_surah_no_range)))
            if (aa < 1 || aa > QuranIndex.AYAHS[ss - 1]) return listOf(head(noMoreAyahs(ss - 1)))
            return listOf(head(AppLang.s(R.string.sx_h_ayah))) + ayahs(I.range(ss, aa, ab), true) + listOf(head(AppLang.s(R.string.sx_h_surah)), SxItem.Surah(ss - 1))
        }
        REF_NAME.find(s0)?.let { m ->
            val si = SxNames.resolve(m.groupValues[1])
            if (si >= 0) {
                val a1 = m.groupValues[2].toInt()
                val a2 = m.groups[3]?.value?.toInt() ?: a1
                if (a1 < 1 || a1 > QuranIndex.AYAHS[si]) return listOf(head(noMoreAyahs(si)))
                return listOf(head(AppLang.s(R.string.sx_h_ayah))) + ayahs(I.range(si + 1, a1, a2), true) + listOf(head(AppLang.s(R.string.sx_h_surah)), SxItem.Surah(si))
            }
        }
        LAST_N.find(s0)?.let { m ->
            val s2 = SxNames.resolve(m.groupValues[1])
            if (s2 >= 0) {
                val cnt = m.groups[3]?.value?.let { jsNum(it) } ?: 1.0
                val tot = QuranIndex.AYAHS[s2]
                // Math.max(1, tot - cnt + 1): cnt is a number, so it can be larger than the surah
                val from = Math.max(1.0, tot - cnt + 1).toInt()
                return listOf(head(AppLang.p(R.plurals.sx_h_last_n, cnt.toInt(), Bn.digits(jsStr(cnt))))) + ayahs(I.range(s2 + 1, from, tot), true)
            }
        }
        if (LAST_ONLY.containsMatchIn(s0) && AYAT.containsMatchIn(qs)) {
            val cn = jsNum(DIGITS.find(s0)!!.groupValues[1])
            if (cn == 2.0) return listOf(head(AppLang.s(R.string.sx_h_baqarah_last2))) + ayahs(I.range(2, 285, 286), true)
        }

        // ---- general search: surah names, then the text search ----
        val base = if (s0.isNotEmpty()) s0 else q
        // English app, Latin letters: the English translation is searched. [alt] = the Bengali words for known English ones,
        // so that "joseph" still finds the surah Yusuf.
        val english = !AppLang.isBn && LATIN.containsMatchIn(q) && !BENGALI.containsMatchIn(q) && !ARABIC.containsMatchIn(q)
        val alt = if (english) SxSynonyms.en(base) else base
        var sn = if (base.split(" ").size <= 3) SxNames.find(base) else emptyList()
        if (alt != base && alt.split(" ").size <= 3) sn = (sn + SxNames.find(alt)).distinct().sorted()
        surahHit = sn.isNotEmpty() && (SxNames.resolve(base) >= 0 || (alt != base && SxNames.resolve(alt) >= 0))
        val h = ArrayList<SxItem>()
        if (sn.isNotEmpty()) {
            h += head(AppLang.s(R.string.sx_h_surah), sn.size)
            for (i in sn) h += SxItem.Surah(i)
        }
        if (ARABIC.containsMatchIn(q)) {
            // HTML isAr branch: every ayah whose Arabic contains the text, or all the words of it
            val f = jsTrim(SxText.SPACES.replace(QuranText.normAr(q), " "))
            val ws = f.split(" ")
            val res = ArrayList<Int>()
            for (i in 0 until I.n) {
                val t = I.ar[i]
                if (t.indexOf(f) >= 0 || (ws.size > 1 && ws.all { t.indexOf(it) >= 0 })) res += i
            }
            h += ayList(AppLang.s(R.string.sx_h_arabic_match), "ar", res, true)
        }
        else if (BENGALI.containsMatchIn(q)) h += bengali(q, I, base, sn.isNotEmpty(), noPart)
        else if (english) h += english(q, I, base, sn.isNotEmpty(), noPart)
        else if (LATIN.containsMatchIn(q)) {
            // HTML hasLat branch: Latin letters = the Arabic sound (transliteration), only when no surah name was found
            if (!surahHit) h += sound(base, I)
        }
        return h
    }

    /** HTML trans(sk): the "sound" list ("আরবি উচ্চারণ অনুযায়ী মিল (আনুমানিক)"). */
    private fun trans(sk: String, I: SxIndex): List<SxItem> =
        ayList(AppLang.s(R.string.sx_h_sound_match), "tr", SxSynonyms.trans(sk, I), true)

    /** The sound list of a Latin text, also tried without a leading "al". */
    private fun sound(base: String, I: SxIndex): List<SxItem> {
        val first = trans(SxText.skLat(base), I)
        if (first.isNotEmpty()) return first
        val b2 = AL_PREFIX.replace(base, "")
        return if (b2.isNotEmpty() && b2 != base) trans(SxText.skLat(b2), I) else first
    }

    /** English app: the ranked search of the English translation ([SxEnglish]), then the Arabic sound as a fallback. */
    private fun english(q: String, I: SxIndex, base: String, hasSurah: Boolean, noPart: Boolean): List<SxItem> {
        // not [base]: that has lost words such as "no", which belong to an English sentence
        val text = EN_NOISE.replace(q, " ")
        val r = SxEnglish.search(text, I.english, noPart)
        val out = ArrayList<SxItem>()
        if (r.close.isNotEmpty()) {
            out += SxItem.Note(r.close.joinToString(" \u00B7 ") { (w, c) -> AppLang.s(R.string.sx_fuzzy_fmt, w, c.take(3).joinToString(", ")) })
        }
        out += ayList(AppLang.s(R.string.sx_h_en_match), "en", r.full, true, r.tokens, true)
        out += ayList(AppLang.s(R.string.sx_h_partial), "en2", r.partial, true, r.tokens, true)
        // Nothing found, or only through a close word: the text may be Arabic written in English letters
        if (((r.full.isEmpty() && r.partial.isEmpty()) || r.onlyClose) && !hasSurah && !noPart) out += sound(base, I)
        return out
    }

    /** HTML `hasBn` branch: "quoted phrases", OR (অথবা / বা / or / |), -not, the ranked search with synonyms and close words (typos). */
    private fun bengali(q: String, I: SxIndex, base: String, hasSurah: Boolean, noPart: Boolean): List<SxItem> {
        val ph = ArrayList<String>()
        val not = ArrayList<String>()
        val groups = ArrayList<ArrayList<String>>().apply { add(ArrayList()) }
        val tmp = QUOTE.replace(q) { m -> ph += SxText.fb(m.groups[1]?.value ?: m.groups[2]!!.value); " " }
        for (w in SxText.SPACES.split(tmp)) {
            if (w.isEmpty()) continue
            if (OR_WORD.matches(w)) { groups.add(ArrayList()); continue }
            if ((w[0] == '-' || w[0] == '\u2212') && w.length > 1) { not += SxText.fb(w.substring(1)); continue }
            val fw = SxText.fb(w)
            if (fw.isNotEmpty() && !NOISE_WORD.matches(w)) groups.last() += fw
        }
        for (p in ph) for (g in groups) g += p
        groups.removeAll { it.isEmpty() }
        val toks = ArrayList<String>()
        for (g in groups) for (t in g) for (x in t.split(" ")) toks += x
        var res2: List<Int> = emptyList()
        var part: List<Int> = emptyList()
        val fzn = ArrayList<String>()
        val simple = groups.size == 1 && ph.isEmpty() && not.isEmpty()
        if (simple) {
            var qt = ArrayList<String>()
            for (x in groups[0].joinToString(" ").split(" ")) if (x.isNotEmpty() && !qt.contains(x)) qt += x
            if (qt.size >= 3) {
                val qt2 = qt.filter { !SW.contains(it) }
                if (qt2.isNotEmpty()) qt = ArrayList(qt2)
            }
            val need = qt.size
            val st = qt.map { stem(it) }
            val phrase = qt.joinToString(" ")
            val minPart = if (need >= 3) Math.max(2, Math.ceil(need * 0.6).toInt()) else 1
            val synm = SxSynonyms.synm
            // alts[j] = the other words of the synonym group of word j
            val alts = qt.mapIndexed { i, x ->
                val o = ArrayList<String>()
                (synm[x] ?: synm[st[i]])?.forEach { y -> if (y != x && y != st[i] && !o.contains(y)) o += y }
                o
            }
            // typo help: a word with no synonym group and no exact word in the translations is matched with close words
            qt.forEachIndexed { j, x ->
                if (alts[j].isEmpty() && synm[x] == null && synm[st[j]] == null) {
                    val fzr = ArrayList(SxSynonyms.fuzzyAlts(st[j].ifEmpty { x }, I))
                    for (y in ArrayList(fzr)) (synm[y] ?: synm[stem(y)])?.forEach { z -> if (!fzr.contains(z)) fzr += z }
                    for (y in fzr) if (!alts[j].contains(y)) alts[j].add(y)
                    if (fzr.isNotEmpty()) fzn += AppLang.s(R.string.sx_fuzzy_fmt, x, fzr.take(3).joinToString(", "))
                }
            }
            for (x in st) if (!toks.contains(x)) toks += x
            for (o in alts) for (y in o) for (z in listOf(y, stem(y))) if (!toks.contains(z)) toks += z
            val full = ArrayList<Pair<Int, Double>>()
            val partR = ArrayList<Pair<Int, Double>>()
            for (k in 0 until I.n) {
                val tx = I.bf[k]
                val tp = " $tx"
                // find(tok) = [position, weight, whole word]
                fun find(tok: String): DoubleArray? {
                    val i1 = tp.indexOf(" $tok")
                    if (i1 >= 0) return doubleArrayOf(i1.toDouble(), 1.0, if (tp.indexOf(" $tok ") >= 0) 1.0 else 0.0)
                    if (tok.length >= 4) {
                        val i2 = tx.indexOf(tok)
                        if (i2 >= 0) return doubleArrayOf(i2.toDouble(), 0.6, 0.0)
                    }
                    return null
                }
                var cnt = 0
                var wt = 0.0
                var ex = 0
                val pos = ArrayList<Double>()
                for (j in 0 until need) {
                    var best = find(qt[j])
                    if (best == null && st[j] != qt[j]) {
                        val r2 = find(st[j])
                        if (r2 != null) best = doubleArrayOf(r2[0], r2[1] * 0.8, r2[2])
                    }
                    if (best == null || best[1] < 1) {
                        for (y in alts[j]) for ((zi, z) in listOf(y, stem(y)).withIndex()) {
                            val r3 = find(z)
                            if (r3 != null) {
                                val w3 = r3[1] * 0.9 * (if (zi == 1) 0.9 else 1.0)
                                if (best == null || w3 > best[1]) best = doubleArrayOf(r3[0], w3, r3[2])
                            }
                        }
                    }
                    if (best != null) {
                        cnt++
                        wt += best[1]
                        pos += best[0]
                        if (best[2] != 0.0) ex++
                    }
                }
                if (cnt == 0) continue
                var sc = cnt * 100 + wt * 10 + ex * 4 + 5 * (1 - Math.min(tx.length, 1500) / 1500.0)
                if (cnt == need) {
                    if (need > 1) {
                        if (tx.indexOf(phrase) >= 0) sc += 1000
                        var ord = true
                        val span = pos.max() - pos.min()
                        for (j in 1 until pos.size) if (pos[j] < pos[j - 1]) ord = false
                        if (ord) sc += 300
                        sc -= Math.min(span, 400.0) / 10
                    }
                    full += k to sc
                } else if (cnt >= minPart) partR += k to sc
            }
            val cmp = Comparator<Pair<Int, Double>> { a, b -> val d = b.second.compareTo(a.second); if (d != 0) d else a.first - b.first }
            res2 = full.sortedWith(cmp).map { it.first }
            if (!noPart && (need >= 3 || (res2.isEmpty() && partR.size <= 40))) part = partR.sortedWith(cmp).map { it.first }
        } else if (groups.isNotEmpty()) {
            res2 = (0 until I.n).filter { k ->
                val t2 = I.bf[k]
                groups.any { g -> g.all { t2.indexOf(it) >= 0 } } && !not.any { t2.indexOf(it) >= 0 }
            }
        }
        val out = ArrayList<SxItem>()
        if (fzn.isNotEmpty()) out += SxItem.Note(fzn.joinToString(" · "))
        out += ayList(AppLang.s(R.string.sx_h_bn_match), "bn", res2, true, toks)
        out += ayList(AppLang.s(R.string.sx_h_partial), "bn2", part, true, toks)
        // nothing found at all (and no surah name): try the sound of the Bengali word against the Arabic
        if (res2.isEmpty() && part.isEmpty() && !hasSurah && !noPart) out += trans(SxText.skBn(base), I)
        return out
    }

    private fun noMoreAyahs(si: Int) = AppLang.s(R.string.sx_no_more_fmt, QuranIndex.names[si], Bn.digits(QuranIndex.AYAHS[si]))

    companion object {
        /** `re(p)`: a JS-like regex: `\s` is the JS whitespace set. */
        private fun re(p: String, ignoreCase: Boolean = false) =
            if (ignoreCase) Regex(p.replace("\\s", SxText.WS), RegexOption.IGNORE_CASE) else Regex(p.replace("\\s", SxText.WS))

        /** JS String.prototype.trim(): removes JS whitespace (and line terminators) from both ends. */
        fun jsTrim(s: String): String = s.replace(TRIM_START, "").replace(TRIM_END, "")

        private val TRIM_START = Regex("^${SxText.WS}+")
        private val TRIM_END = Regex("${SxText.WS}+\\z")

        /** JS `+"123"` for a digit string. */
        fun jsNum(d: String): Double = d.toDouble()

        /** JS String(number) for a whole non-negative number. */
        fun jsStr(d: Double): String = when {
            d >= 1e21 -> {
                val bd = BigDecimal(d.toString())
                val digits = bd.unscaledValue().toString().trimEnd('0').ifEmpty { "0" }
                val exp = bd.precision() - bd.scale() - 1
                (if (digits.length > 1) digits[0] + "." + digits.substring(1) else digits) + "e+" + exp
            }
            else -> BigDecimal(d.toString()).toPlainString().let { if (it.contains('.')) it.trimEnd('0').trimEnd('.') else it }
        }

        private val RANDOM = re("^(random|র\u200D্যান্ডম|র্যান্ডম|যেকোনো আয়াত|যেকোন আয়াত)\\z")
        private val TODAY = re("^(আজকের আয়াত|today(?:['\u2019]?s)?(?:\\s+(?:ayah|verse))?\\z)")
        private val LASTREAD = re("^(শেষ পাঠ|last read)\\z")
        private val BOOKMARK = re("^(বুকমার্ক|bookmark)")
        private val SAJDA = re("^(সিজদা|সেজদা|সিজদার আয়াত|sajda|sajdah)")
        private val MAKKI = re("মক্কী|মক্কি|makki|meccan")
        private val MADANI = re("মাদানী|মাদানি|madani|medinan")
        private val BIGSMALL = re("^(বড় সূরা|সবচেয়ে বড় সূরা|ছোট সূরা|সবচেয়ে ছোট সূরা|biggest|longest|smallest|shortest)")
        private val BIG = re("বড়|big|long")
        private val FIRST = re("^(প্রথম সূরা|first surah)\\z")
        private val LASTSURAH = re("^(শেষ সূরা|last surah)\\z")
        private val AYAH_COUNT = re("^(\\d+)\\s*(?:টি\\s*)?(?:আয়াত|ayahs?|verses?)\\z")
        private val AYAH_N = re("^(?:আয়াত|ayah|ayat|verse)\\s*(\\d+)\\z")
        private val JUZ_A = re("^(?:পারা|পাড়া|জুজ|জুয|juz|para|পারা নং|জুজ নং)\\s*(\\d+)(?:\\s.*)?\\z")
        private val JUZ_B = re("^(\\d+)\\s*(?:নম্বর|নং|ম|তম)?\\s*(?:পারা|পাড়া|জুজ|জুয|juz|para)\\z")
        private val SURAH_NO = re("^(?:সূরা|সুরা|surah|sura)?\\s*(\\d+)\\s*(?:নম্বর|নং|ম|তম)?\\s*(?:সূরা|সুরা|surah|sura)?\\z")
        private val SURAH_WORD = re("সূরা|সুরা|surah|sura")
        private const val AZ = "A-Za-z0-9_"
        private val REMOVE_EN = re("(?<![$AZ])(surah|sura|surat|ayah|ayat|verse|number|no)(?![$AZ])", ignoreCase = true)
        private val REMOVE_BN = re("সূরা|সুরা|আয়াত|আয়াতে|নাম্বারে|নম্বরে|নাম্বার|নাম্বর|নম্বর|নং")
        private val REF_NUM = re("^(\\d{1,3})\\s*[:.\\s]\\s*(\\d{1,3})(?:\\s*[-–]\\s*(\\d{1,3}))?\\z")
        private val REF_NAME = re("^(.+?)\\s*[:.,\\s]\\s*(\\d{1,3})(?:\\s*[-–]\\s*(\\d{1,3}))?\\z")
        private val LAST_N = re("^(.+?)\\s+(শেষ|last)(?:\\s*(\\d+))?\\z")
        private val LAST_ONLY = re("^(শেষ|last)\\s*(\\d+)\\s*\\z")
        private val AYAT = re("আয়াত")
        private val BENGALI = Regex("[\u0980-\u09FF]")
        private val QUOTE = Regex("\"([^\"]+)\"|\u201C([^\u201D]+)\u201D")
        private val OR_WORD = Regex("^(অথবা|বা|or|\\|)\\z")
        private val NOISE_WORD = Regex("^(সুরা|সূরা|আয়াত|নাম্বার|নাম্বর|নম্বর|নং)\\z")
        private val SUFB = listOf("দেরকে", "গুলো", "গুলি", "সমূহ", "দের", "েরা", "ের", "কে", "তে", "টি", "টা", "ায়", "ার", "রা", "র", "ে", "ি").map { SxText.fb0(it) }
        private val SW = listOf("এবং", "ও", "হে", "এই", "সে", "যে", "বা", "কিন্তু").map { SxText.fb0(it) }
        private fun stem(w: String): String {
            for (sf in SUFB) if (w.length - sf.length >= 3 && w.endsWith(sf)) return w.substring(0, w.length - sf.length)
            return w
        }
        private class Famous(val title: String, val s: Int, val a1: Int, val a2: Int, val keys: List<String>)

        /** The ayahs of [SxData.FAM] as typed in English ([QuranText.normLat] form: no spaces or hyphens). */
        private val EN_FAMOUS = listOf(
            Famous("Ayatul Kursi", 2, 255, 255, listOf("ayatulkursi", "ayatalkursi", "ayatulkursee", "ayatalkursee", "kursi", "throneverse", "verseofthethrone")),
            Famous("Amanar Rasul", 2, 285, 286, listOf("amanarrasul", "amanarasul", "amanarrasool")),
            Famous("Ayatun Nur", 24, 35, 35, listOf("ayatunnur", "ayatannur", "ayatulnur", "lightverse", "verseoflight")),
        )

        private val EN_NOISE = Regex("(?<![a-z])(surah|sura|surat|ayah|ayat|verses|verse)(?![a-z])")
        private val ARABIC = Regex("[\u0600-\u06FF]")
        private val LATIN = Regex("[a-z]")
        private val AL_PREFIX = re("^(al|a l|ul)[\\s-]*", ignoreCase = true)
        private val DIGITS = re("(\\d+)")
    }
}

/**
 * The texts the screen shows for an [SxItem] list (what the HTML string looks like when it is displayed: Bengali digits,
 * the Arabic cut at 140 letters, the translation cut at 230 or highlighted).
 */
sealed class SxRow {
    /** `.group-title` */
    data class Head(val text: String) : SxRow()

    /** `.item` of a surah or a juz: the same [QuranRow] the plain lists use. */
    data class Item(val row: QuranRow) : SxRow()

    /** `.item` of an ayah: [arabic] only when the row shows it; the translation is [plain] (cut) or [marked] (highlighted). */
    data class Ayah(
        val num: String,
        val title: String,
        val arabic: String?,
        val plain: String?,
        val marked: SxHl?,
        val s: Int,
        val a: Int,
    ) : SxRow()

    /** `.pill.pill-more` */
    data class More(val type: String, val label: String) : SxRow()

    /** `.muted.muted-pad` */
    data class Note(val text: String) : SxRow()

    /** `.tp-sug`: [label], one button per name, a trailing "?" when [question]. A tap on a button searches for the name. */
    data class TopicSug(val label: String, val names: List<String>, val question: Boolean) : SxRow()

    /** `.tp-h`: topic name and the small count text. */
    data class TopicHead(val name: String, val small: String) : SxRow()

    /** `.tp-sub` */
    data class TopicSub(val text: String) : SxRow()

    /** `.tp-more` (data-tmore = [key]). */
    data class TopicMore(val key: String, val label: String) : SxRow()
}

object SxRows {
    private fun cut(t: String, n: Int) = if (t.length > n) t.substring(0, n) + "…" else t

    fun build(items: List<SxItem>, data: QuranData.Data): List<SxRow> = items.map { build(it, data) }

    fun build(item: SxItem, data: QuranData.Data): SxRow = when (item) {
        is SxItem.Head -> SxRow.Head(item.title + (item.count?.let { " · " + Bn.digits(it) } ?: ""))
        is SxItem.Surah -> {
            val i = item.i
            SxRow.Item(
                QuranRow(
                    Bn.digits(i + 1), QuranIndex.names[i],
                    AppLang.s(if (QuranIndex.MADANI.contains(i + 1)) R.string.sx_madani else R.string.sx_makki) + " · " + AppLang.p(R.plurals.sx_ayahs, QuranIndex.AYAHS[i], Bn.digits(QuranIndex.AYAHS[i])),
                    QuranIndex.AR[i], i + 1, 1,
                ),
            )
        }
        is SxItem.Juz -> {
            val (s, a) = QuranIndex.JUZ_START[item.j]
            SxRow.Item(
                QuranRow(
                    Bn.digits(item.j + 1), AppLang.s(R.string.sx_para_fmt, Bn.digits(item.j + 1)) + " · " + (AppLang.arr(R.array.juz_names).getOrNull(item.j) ?: SxData.JN[item.j]),
                    AppLang.s(R.string.sx_start_fmt, QuranIndex.names[s - 1], Bn.digits(a)), null, s, a,
                ),
            )
        }
        is SxItem.Ayah -> {
            val s = data.surahAt(item.flat)
            val a = data.ayahAt(item.flat)
            // English matches are marked in the English text. Bengali matches are marked only in Bengali mode: in English mode
            // (Bengali typed there) the English text is shown without marks.
            val toks = item.toks?.takeIf { it.isNotEmpty() && (item.english || AppLang.isBn) }
            val marked = toks?.let {
                if (item.english) SxEnglish.hl(data.englishAt(item.flat), it) else SxHighlight.hl(data.bengaliAt(item.flat), it)
            }
            SxRow.Ayah(
                Bn.digits(a), AppLang.s(R.string.sx_ref_fmt, QuranIndex.names[s - 1], Bn.digits(a)),
                if (item.showAr) cut(data.arabicAt(item.flat), 140) else null,
                if (marked != null) null else cut(data.translationAt(item.flat), 230),
                marked,
                s, a,
            )
        }
        is SxItem.More -> SxRow.More(item.type, AppLang.s(R.string.sx_more_left_fmt, Bn.digits(item.left)))
        is SxItem.Note -> SxRow.Note(item.text)
    }
}

// ======================================================================
// Synonyms, English words and typo help: SxSynonyms
// ======================================================================
/*
 * Synonyms (HTML synBuild / SYNM / ENM), the English-to-Bengali word switch (SX.en), typo help (lev, fuzzyAlts)
 * and the sound-key search (trans) of the HTML smart search. Pure Kotlin, no UI.
 *
 * JS vs Kotlin: the maps are plain maps; `SYNM[x] || SYNM[y]` becomes `?:` (an empty list is still a hit in JS too).
 */
object SxSynonyms {
    /** HTML SYNM: folded Bengali word -> the folded Bengali words of its group (the same list object for the whole group). */
    val synm: Map<String, List<String>>

    /** HTML ENM: lower-case English word -> the first word of its group (the Bengali word to search for). */
    val enm: Map<String, String>

    init {
        val sm = HashMap<String, List<String>>()
        val em = HashMap<String, String>()
        val bnRe = Regex("[\u0980-\u09FF]")
        for (g in SxSyn.SYNG) {
            val bn = ArrayList<String>()
            val en = ArrayList<String>()
            for (x in g) if (bnRe.containsMatchIn(x)) bn += SxText.fb(x) else en += x.lowercase()
            for (x in bn) sm[x] = bn
            for (x in en) em[x] = g[0]
        }
        synm = sm
        enm = em
    }

    private val LATIN = Regex("[A-Za-z]")
    private val NOT_QUERY = Regex("[0-9\u09E6-\u09EF:]")
    private val NOT_A_Z = Regex("[^a-z]")

    /** HTML en(raw): when every English word of the text is a known synonym, the text with the Bengali words; else the text as it is. */
    fun en(raw: String): String {
        val q = raw
        if (!LATIN.containsMatchIn(q) || NOT_QUERY.containsMatchIn(q)) return q
        var ok = true
        var any = false
        val out = SxSearch.jsTrim(q).split(SxText.SPACES).map { w ->
            if (!LATIN.containsMatchIn(w)) return@map w
            val k = w.lowercase().replace(NOT_A_Z, "")
            val e = enm[k]
            if (e != null) { any = true; e } else { ok = false; w }
        }
        return if (any && ok) out.joinToString(" ") else q
    }

    /** HTML lev(a, b, m): edit distance, stops early and answers m + 1 when it is more than [m]. */
    fun lev(a: String, b: String, m: Int): Int {
        val la = a.length
        val lb = b.length
        if (Math.abs(la - lb) > m) return m + 1
        var prev = IntArray(lb + 1) { it }
        for (i in 1..la) {
            val cur = IntArray(lb + 1)
            cur[0] = i
            var mn = i
            for (j in 1..lb) {
                var t = prev[j - 1] + (if (a[i - 1] == b[j - 1]) 0 else 1)
                if (prev[j] + 1 < t) t = prev[j] + 1
                if (cur[j - 1] + 1 < t) t = cur[j - 1] + 1
                cur[j] = t
                if (t < mn) mn = t
            }
            if (mn > m) return m + 1
            prev = cur
        }
        return prev[lb]
    }

    /** HTML fuzzyAlts(tok): the words of the translations that are 1-2 letters away from [tok] (up to 5, the closest only). */
    fun fuzzyAlts(tok: String, I: SxIndex): List<String> {
        if (tok.isEmpty() || tok.length < 5) return emptyList()
        val (keys, count) = I.vocab
        for (w in keys) if (w.startsWith(tok)) return emptyList()
        val m = if (tok.length >= 7) 2 else 1
        val c = ArrayList<Triple<String, Int, Int>>()
        for (w in keys) {
            if (Math.abs(w.length - tok.length) > m + 3) continue
            var d = lev(tok, w, m)
            if (w.length > tok.length) d = Math.min(d, lev(tok, w.substring(0, tok.length), m))
            if (d <= m) c += Triple(w, d, count[w] ?: 0)
        }
        // stable sort: nearest first, then the more common word; equal ones stay in vocabulary order
        val sorted = c.sortedWith(Comparator { x, y -> if (x.second != y.second) x.second - y.second else y.third - x.third })
        if (sorted.isEmpty()) return emptyList()
        val best = sorted[0].second
        return sorted.filter { it.second == best }.take(5).map { it.first }
    }

    /** HTML trans(sk): the ayahs whose Arabic sound key contains [sk] (a sound key of the typed word). Empty when [sk] is shorter than 3. */
    fun trans(sk0: String, I: SxIndex): List<Int> {
        if (sk0.isEmpty() || sk0.length < 3) return emptyList()
        val sk = SxText.cz(sk0)
        if (sk.length < 3) return emptyList()
        val skc = I.skc
        val res = ArrayList<Int>()
        for (i in 0 until I.n) if (skc[i].indexOf(sk) >= 0) res += i
        return res
    }
}

// ======================================================================
// Words pill: SxWords
// ======================================================================
/*
 * The Words pill of the Quran page (HTML SX words() / wordRows() / setW() and the qTab === "word" part of quranRows).
 * Pure Kotlin, no UI.
 *
 * words() = every distinct Arabic word (key = normAr) and Bengali word (key = fb) with its count and the number of ayahs.
 * The HTML builds it on first use; here it is built once in the background ([load]) and the four sorted lists
 * (ar / bn x freq / alpha) are made then too, because sorting with a Collator on every key press would be slow.
 * Filtering keeps the order of the sorted list, so "filter then sort" (HTML) = "sort then filter" (here).
 *
 * JS vs Kotlin: localeCompare = java.text.Collator (ar / bn for the alphabet sort, English for the tie in "most used").
 */

/** HTML `{ w, c, v, k }`: the word as first seen, how many times, in how many ayahs, and the folded key. */
class WordEntry(val w: String, var c: Int, var v: Int, val k: String)

/** One `.item` of the words list. [arabic] = the word is shown in the big Arabic style (HTML `b.ar-xl`). */
data class WordRowUi(val num: String, val word: String, val arabic: Boolean, val sub: String)

/** Everything the Words pill shows: the four pills, the count line, the rows and the "আরও দেখান" label (null = none). */
data class WordsView(
    val type: String, // "ar" | "bn" | "en"
    val sort: String, // "freq" | "alpha"
    val summary: String,
    val rows: List<WordRowUi>,
    val moreLabel: String?,
)

object SxWords {
    private class Index(val lists: Map<String, List<WordEntry>>, val totals: Map<String, Int>)

    @Volatile
    private var idx: Index? = null

    /** True once the word list is built (until then the Words pill shows nothing). */
    fun ready(): Boolean = idx != null

    /** Builds the word list on a background thread (HTML words()); later calls return at once. */
    suspend fun load(data: QuranData.Data) {
        if (idx != null) return
        idx = withContext(Dispatchers.Default) { build(data) }
    }

    private fun build(data: QuranData.Data): Index {
        val a = LinkedHashMap<String, WordEntry>()
        val b = LinkedHashMap<String, WordEntry>()
        val c = LinkedHashMap<String, WordEntry>()
        val ws = Regex("${SxText.WS}+")
        val enRun = Regex("[\\p{L}\\p{M}'\u2019\u02BB\u02BF]+")
        val bnRun = Regex("[\u0980-\u09FF]+")
        val bnLetter = Regex("[\u0985-\u09B9\u09DC-\u09DF]")
        for (i in 0 until data.total) {
            val seen = HashSet<String>()
            for (tk in ws.split(data.arabicAt(i))) {
                val f = QuranText.normAr(tk)
                if (f.isEmpty()) continue
                val o = a.getOrPut(f) { WordEntry(tk, 0, 0, f) }
                o.c++
                if (seen.add(f)) o.v++
            }
            val sb = HashSet<String>()
            for (m in bnRun.findAll(data.bengaliAt(i))) {
                val tk = Normalizer.normalize(m.value, Normalizer.Form.NFC)
                if (!bnLetter.containsMatchIn(tk)) continue
                val o = b.getOrPut(tk) { WordEntry(tk, 0, 0, SxText.fb(tk)) }
                o.c++
                if (sb.add(tk)) o.v++
            }
            val se = HashSet<String>()
            for (m in enRun.findAll(data.englishAt(i))) {
                val f = SxEnglish.fold(m.value)
                if (f.isEmpty() || ' ' in f) continue
                val tk = m.value.trim('\'', '\u2019').removeSuffix("'s").removeSuffix("\u2019s")
                var o = c.getOrPut(f) { WordEntry(tk, 0, 0, f) }
                // show the lower case form when the word is also written so ("And" -> "and", but "Allah" stays)
                if (o.w.firstOrNull()?.isUpperCase() == true && tk.firstOrNull()?.isLowerCase() == true) {
                    o = WordEntry(tk, o.c, o.v, f).also { c[f] = it }
                }
                o.c++
                if (se.add(f)) o.v++
            }
        }
        val lists = HashMap<String, List<WordEntry>>()
        val totals = HashMap<String, Int>()
        val tie = Collator.getInstance(Locale.ENGLISH)
        for ((type, map) in listOf("ar" to a, "bn" to b, "en" to c)) {
            val all = map.values.toList()
            totals[type] = all.sumOf { it.c }
            lists[type + "freq"] = all.sortedWith(Comparator { x, y -> if (y.c != x.c) y.c - x.c else tie.compare(x.k, y.k) })
            val col = Collator.getInstance(Locale.forLanguageTag(type))
            lists[type + "alpha"] = all.sortedWith(Comparator { x, y -> col.compare(x.k, y.k) })
        }
        return Index(lists, totals)
    }

    /** Module state of the HTML (wType, wSort, LIM.w, LIM._wq, LIM._wk). One instance per page. */
    class Search {
        var type = "ar"
        var sort = "freq"
        private var lastQ: String? = null
        private var lastKey = ""
        private var limW = 0

        /** HTML SX.more("w"): LIM.w = (LIM.w || 150) + 150. */
        fun more() {
            limW = (if (limW != 0) limW else 150) + 150
        }

        private val HAS_BN = Regex("[\u0980-\u09FF]")
        private val HAS_LATIN = Regex("[A-Za-z]")
        private val HAS_AR = Regex("[\u0600-\u06FF]")

        /** HTML wordRows(q): [q] is the trimmed search text. Null = the list is not built yet. */
        fun view(q: String): WordsView? {
            val I = idx ?: return null
            if (q != lastQ) {
                lastQ = q
                if (AppLang.isBn && HAS_BN.containsMatchIn(q)) type = "bn" else if (HAS_AR.containsMatchIn(q)) type = "ar"
                else if (!AppLang.isBn && HAS_LATIN.containsMatchIn(q)) type = "en"
            }
            val full = I.lists[type + sort] ?: return null
            val total = I.totals[type] ?: 0
            val fq = when (type) {
                "ar" -> QuranText.normAr(q)
                "en" -> SxEnglish.fold(q)
                else -> SxText.fb(q)
            }
            val list = if (fq.isNotEmpty()) full.filter { it.k.indexOf(fq) >= 0 } else full
            val key = "w$type$sort$fq"
            if (key != lastKey) {
                lastKey = key
                limW = 0
            }
            val lim = if (limW != 0) limW else 150
            val summary = if (fq.isNotEmpty()) AppLang.s(R.string.sx_w_matched_fmt, Bn.digits(list.size))
            else AppLang.s(R.string.sx_w_total_fmt, Bn.digits(list.size), Bn.digits(total))
            val rows = list.take(lim).mapIndexed { i, x ->
                WordRowUi(Bn.digits(i + 1), x.w, type == "ar", AppLang.s(R.string.sx_w_row_fmt, Bn.digits(x.c), Bn.digits(x.v)))
            }
            val more = if (list.size > lim) AppLang.s(R.string.sx_more_left_fmt, Bn.digits(list.size - lim)) else null
            return WordsView(type, sort, summary, rows, more)
        }
    }
}

// ======================================================================
// Topic cards: SxTopics
// ======================================================================
/*
 * The topic cards ("এটা কি খুঁজছেন", topic headers with ayah rows) of the HTML smart search
 * (HTML MODULE topic-search / window.TOPICSX, and topicQ).
 *
 * Data: assets/topics.json, exported from the HTML by tools/export_topics.js (never hand-edit, regenerate):
 * ahkam (window.AHKAM), purpose (window.PURPOSE), fine (window.FINE), al (the AL aliases), map (MAP), qalias (QALIAS),
 * stop / suf / gen (STOP, SUF, GEN word lists, un-normalised: nz() is applied here like the HTML does).
 *
 * JS vs Kotlin: nz() keeps the HTML code points on purpose: after NFC the letters ড় / ঢ় / য় are base + nukta, and the
 * HTML regex matches that pair, so "ড়" becomes "র" (not "ড"). The pairs are written with \u escapes below.
 * The HTML returns an HTML string; here html() returns a list of [SxTopicItem] and [SxTopics.rows] turns it into screen rows.
 */

/** What the topic part of the result is made of (HTML `.tp-sug`, `.tp-h`, `.tp-sub`, ayah `.item`, `.tp-more`). */
sealed class SxTopicItem {
    /** `.tp-sug`: [label], then one button per name; [question] adds the trailing "?" the HTML puts after the buttons. */
    data class Sug(val label: String, val names: List<String>, val question: Boolean) : SxTopicItem()

    /** `.tp-h`: topic name + the small count text. */
    data class Head(val name: String, val small: String) : SxTopicItem()

    /** `.tp-sub` */
    data class Sub(val text: String) : SxTopicItem()

    /** ayah `.item`: [s] surah, [a] ayah, [note] the hand-written note (empty = show the translation). */
    data class Ayah(val s: Int, val a: Int, val note: String) : SxTopicItem()

    /** `.tp-more` (data-tmore = [key]); [left] ayahs are still hidden. */
    data class More(val key: String, val left: Int) : SxTopicItem()
}

object SxTopics {
    private const val ASSET = "topics.json"
    private const val WCAP = 40

    /** HTML `{ s, a, note, k }`: k 0 = hand picked, 1 = strong auto tag, 2 = weak auto tag. */
    class Pick(val s: Int, val a: Int, val note: String, val k: Int)

    /** HTML topic object `t`. */
    class Topic(val key: String, val name: String, val nn: String) {
        val nm = ArrayList<String>()
        val al = ArrayList<String>()
        val cur = ArrayList<Pick>()
        val st = ArrayList<Pick>()
        val wk = ArrayList<Pick>()
        val seen = HashSet<String>()
        val wd = HashSet<String>()
        val nw = HashSet<String>()
        var page = false
        var all: List<Pick> = emptyList()
        val isFine get() = key[0] == 'f'
    }

    // ---- nz (HTML nz0) ----
    private val NZ_REPLACE = Regex("[\u200c\u200d]|\u09A1\u09BC|\u09A2\u09BC|\u09AF\u09BC|[\u0981\u0983\u09BC]|[\u09C0\u0988\u09C2\u098A\u09A3\u09CE]")
    private val NZ_BA = Regex("([^\u09B8])\u09CD\u09AC")
    private val NZ_JJ = Regex("\u099C\u09CD\u099C")
    private val NZ_TT = Regex("\u09A4\u09CD\u09A4")
    private val NZ_OTHER = Regex("[^\u0980-\u09ffa-z0-9]+")

    private fun nzMap(m: String): String = when (m) {
        "\u09A1\u09BC" -> "\u09B0"
        "\u09A2\u09BC" -> "\u09A2"
        "\u09AF\u09BC" -> "\u09AF"
        "\u09C0" -> "\u09BF"
        "\u0988" -> "\u0987"
        "\u09C2" -> "\u09C1"
        "\u098A" -> "\u0989"
        "\u09A3" -> "\u09A8"
        "\u09CE" -> "\u09A4"
        else -> "" // \u200c \u200d \u0981 \u0983 \u09BC
    }

    fun nz(t: String): String {
        var s = Normalizer.normalize(t, Normalizer.Form.NFC).lowercase()
        s = NZ_REPLACE.replace(s) { nzMap(it.value) }
        s = NZ_BA.replace(s, "$1")
        s = NZ_JJ.replace(s, "\u099C")
        s = NZ_TT.replace(s, "\u09A4")
        s = NZ_OTHER.replace(s, " ")
        return s.trim()
    }

    // ---- loaded data ----
    private class Loaded(
        val top: List<Topic>,
        val stop: Set<String>,
        val suf: List<String>,
        val gen: List<String>,
        val df: HashMap<String, Int>,
        val map: Map<String, String>,
        val qalias: Map<String, String>,
    )

    @Volatile
    private var loaded: Loaded? = null

    /** True once the topics are built (HTML `TOP`); until then the topic cards are skipped. */
    fun ready(): Boolean = loaded != null

    /** Reads topics.json and builds the topic list (HTML build()) on the IO dispatcher; later calls return at once. */
    suspend fun load(c: Context) {
        if (loaded != null) return
        withContext(Dispatchers.IO) { loadBlocking(c) }
    }

    @Synchronized
    fun loadBlocking(c: Context) {
        if (loaded != null) return
        val text = c.applicationContext.assets.open(ASSET).use { it.readBytes().toString(Charsets.UTF_8) }
        loaded = buildFrom(JSONObject(text))
    }

    private fun strings(a: JSONArray): List<String> = List(a.length()) { a.getString(it) }

    private fun strMap(o: JSONObject): Map<String, String> {
        val m = HashMap<String, String>()
        val ks = o.keys()
        while (ks.hasNext()) { val k = ks.next(); m[k] = o.getString(k) }
        return m
    }

    private fun isP(key: String) = key.length > 1 && key[0] == 'p' && key.substring(1).all { it in '0'..'9' }

    /** HTML build(). */
    private fun buildFrom(j: JSONObject): Loaded {
        val stopList = j.getString("stop").split(",").map { nz(it) }
        val sufList = strings(j.getJSONArray("suf")).map { nz(it) }
        val genList = strings(j.getJSONArray("gen")).map { nz(it) }
        val al = strMap(j.getJSONObject("al"))
        val map = strMap(j.getJSONObject("map"))
        val qalias = strMap(j.getJSONObject("qalias"))
        val stop = stopList.toSet()

        fun strip(w: String): String {
            for (f in sufList) if (w.length - f.length >= 2 && w.endsWith(f)) return w.substring(0, w.length - f.length)
            return w
        }

        fun addw(t: Topic, x: String) {
            for (w in nz(x).split(" ")) {
                if (w.length < 3 || w in stop || w in genList) continue
                t.wd += w
                val s = strip(w)
                if (s.length >= 3) t.wd += s
            }
        }

        val list = ArrayList<Topic>()
        val by = HashMap<String, Topic>()

        fun mk(key: String, name: String, alias: String?): Topic {
            val nn = nz(name)
            val t = Topic(key, name, " $nn")
            t.nm += nn.replace(" ", "")
            for (w in nn.split(" ")) if (w.length >= 3) {
                t.nw += w
                val s = strip(w)
                if (s.length >= 3) t.nw += s
            }
            for (x in listOf(name) + (alias ?: "").split(",")) {
                val n = nz(x).replace(" ", "")
                if (key[0] == 'f' && n in genList) continue
                addw(t, x)
                if (n.isNotEmpty() && n !in t.al) t.al += n
            }
            by[key] = t
            list += t
            return t
        }

        // AHKAM (the HTML converts `v` to `items` in a small block above the module)
        val ahkam = j.getJSONArray("ahkam")
        val itemRe = Regex("^(\\d+):(\\d+)(?:-(\\d+))?\\|(.*)$")
        for (ix in 0 until ahkam.length()) {
            val a = ahkam.getJSONObject(ix)
            val id = a.getString("id")
            val name = a.getString("name")
            val t = mk(id, name, al[id])
            t.page = true
            for (p in name.split(Regex("[-_ ]+"))) {
                val n = nz(p).replace(" ", "")
                if (n.length >= 3 && n !in t.al) t.al += n
            }
            val v = a.getJSONArray("v")
            for (vi in 0 until v.length()) {
                val m = itemRe.find(v.getString(vi)) ?: continue
                val s = m.groupValues[1].toInt()
                val a0 = m.groupValues[2].toInt()
                val b0 = if (m.groups[3] != null) m.groupValues[3].toInt() else a0
                val note = m.groupValues[4]
                for (i in a0..b0) {
                    val k = "$s:$i"
                    if (!t.seen.add(k)) continue
                    t.cur += Pick(s, i, if (i == a0) note else "", 0)
                }
            }
        }

        // PURPOSE
        val purpose = j.optJSONObject("purpose")
        if (purpose != null) {
            val pn = strings(purpose.getJSONArray("n"))
            pn.forEachIndexed { idx, nm ->
                val tg = map[nm]?.let { by[it] }
                if (tg != null) {
                    val x = nz(nm).replace(" ", "")
                    if (x !in tg.al) tg.al += x
                    tg.nm += x
                } else mk("p$idx", nm.replace("_", " "), al[nm])
            }
            val pd = purpose.getJSONArray("d")
            for (si in 0 until pd.length()) {
                val es = pd.getString(si).split("|")
                for (ai in es.indices) {
                    val e = es[ai]
                    if (e.isEmpty()) continue
                    for (tok in e.split(",")) {
                        val weak = tok.endsWith("w")
                        val idx = tok.takeWhile { it in '0'..'9' }.toIntOrNull() ?: continue
                        val nm = pn.getOrNull(idx)
                        val mp = if (nm != null) map[nm] else null
                        val t = (if (mp != null) by[mp] else by["p$idx"]) ?: continue
                        val k = "${si + 1}:${ai + 1}"
                        if (!t.seen.add(k)) continue
                        (if (weak) t.wk else t.st).add(Pick(si + 1, ai + 1, "", if (weak) 2 else 1))
                    }
                }
            }
        }

        // FINE
        val fine = j.optJSONObject("fine")
        if (fine != null) {
            val fn = strings(fine.getJSONArray("n"))
            val fal = fine.getJSONObject("al")
            fn.forEachIndexed { i, nm -> mk("f$i", nm.replace("_", " "), if (fal.has(nm)) fal.getString(nm) else null) }
            val fd = fine.getJSONObject("d")
            val keys = ArrayList<String>()
            val ki = fd.keys()
            while (ki.hasNext()) keys += ki.next()
            keys.sortBy { it.toInt() } // JS lists integer keys in ascending order
            for (sn in keys) {
                val es = fd.getString(sn).split("|")
                for (ai in es.indices) {
                    val e = es[ai]
                    if (e.isEmpty()) continue
                    for (x in e.split(",")) {
                        val t = by["f$x"] ?: continue
                        val k = "$sn:${ai + 1}"
                        if (!t.seen.add(k)) continue
                        t.st += Pick(sn.toInt(), ai + 1, "", 1)
                    }
                }
            }
        }

        val df = HashMap<String, Int>()
        for (t in list) {
            t.all = t.cur + t.st + t.wk
            for (w in t.wd) df[w] = (df[w] ?: 0) + 1
        }
        return Loaded(list, stop, sufList, genList, df, map, qalias)
    }

    // ---- small helpers of the module ----
    private fun strip(L: Loaded, w: String): String {
        for (f in L.suf) if (w.length - f.length >= 2 && w.endsWith(f)) return w.substring(0, w.length - f.length)
        return w
    }

    /** HTML sw(): য <-> জ at the start of a word. */
    private fun sw(w: String): String {
        if (w.isEmpty()) return w
        val c = w[0]
        return if (c == '\u09AF') "\u099C" + w.substring(1) else if (c == '\u099C') "\u09AF" + w.substring(1) else w
    }

    /** HTML d1(): the two words are at most one edit apart. */
    private fun d1(a: String, b: String): Boolean {
        if (Math.abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var e = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++; continue }
            if (++e > 1) return false
            if (a.length > b.length) i++ else if (a.length < b.length) j++ else { i++; j++ }
        }
        return e + (a.length - i) + (b.length - j) <= 1
    }

    /** HTML sub(): q is a subsequence of k. */
    private fun sub(q: String, k: String): Boolean {
        var i = 0
        var j = 0
        while (i < q.length && j < k.length) { if (q[i] == k[j]) i++; j++ }
        return i == q.length
    }

    /** HTML sc(): how well the query word q matches the alias k (0 = no match). */
    private fun sc(q: String, k: String): Int {
        if (q == k) return 100
        if (q.length >= 2 && k.startsWith(q) && (q.length >= 4 || q.length.toDouble() / k.length >= 0.7)) return 85 - Math.min(20, k.length - q.length)
        if (k.length >= 3 && q.startsWith(k)) return 75
        if (q.length >= 3 && k.length >= 3) {
            if (d1(q, k)) return 70
            if (q.length >= 4 && q[0] == k[0]) {
                if (k.length > q.length && k.length - q.length <= 3 && d1(q, k.substring(0, q.length))) return 62
                if (sub(q, k) && q.length.toDouble() / k.length >= 0.6) return 58
            }
        }
        return 0
    }

    private val SPACES = Regex("${SxText.WS}+")
    private val ONLY_DIGITS_SPACES = Regex("^[0-9 ]+$")
    private val ANY_DIGIT = Regex("[0-9\u09E6-\u09EF]")
    private val TOPIC_DROP = Regex("^(ইতিহাস|ঘটনা|কাহিনী|কাহিনি|জীবনী|গল্প|নবী|নবি|নবির|নবীর|নবীদের|নবিদের)$")
    private val SFX = listOf("ের", "কে", "র", "এর")

    /** HTML topicQ(q): drop story words from a long query when 1-2 real words are left. */
    fun topicQ(q: String): String {
        val w = SPACES.split(SxSearch.jsTrim(q))
        if (w.size <= 2) return q
        val k = w.filter { !TOPIC_DROP.matches(it) }
        return if (k.isNotEmpty() && k.size <= 2) k.joinToString(" ") else q
    }

    /** True if the topic cards are allowed for this query (HTML quranRows: at most 2 words, no digits). */
    fun allowed(rq: String, tq: String): Boolean =
        SPACES.split(SxSearch.jsTrim(tq)).size <= 2 && !ANY_DIGIT.containsMatchIn(rq)

    private class Res(val t: Topic, var v: Int, val j: Boolean, val forced: Boolean = false)

    /** One instance per page: keeps the HTML `LIM` (how many ayahs each topic shows) and `lastQ`. */
    class Search {
        private var lim = HashMap<String, Int>()
        private var lastQ = ""

        /** HTML click on `.tp-more`: LIM[key] = (LIM[key] || 20) + 20. */
        fun more(key: String) {
            lim[key] = (lim[key] ?: 20) + 20
        }

        /** HTML html(raw). Empty list = the HTML returned "". */
        fun html(rawIn: String): List<SxTopicItem> {
            val L = loaded ?: return emptyList()
            val raw = SPACES.split(SxSearch.jsTrim(rawIn)).joinToString(" ") { w ->
                var out = w
                val direct = L.qalias[w]
                if (direct != null) out = direct
                else {
                    for (sf in SFX) {
                        if (w.length > sf.length + 2 && w.endsWith(sf)) {
                            val base = L.qalias[w.substring(0, w.length - sf.length)]
                            if (base != null) { out = base + sf; break }
                        }
                    }
                }
                out
            }
            val q = nz(raw)
            if (q.isEmpty() || q.length < 2 || ONLY_DIGITS_SPACES.matches(q)) return emptyList()
            val toks = q.split(" ").filter { it.isNotEmpty() && it !in L.stop }
            if (toks.isEmpty()) return emptyList()
            val T = L.top
            val gen = L.gen

            // only general words (শাস্তি, ভয় ...): ask for something more specific
            if (toks.all { w -> w in gen || strip(L, w) in gen }) {
                val gw = toks.flatMap { w -> listOf(w, strip(L, w)) }
                val gs = ArrayList<Topic>()
                val gf = ArrayList<Topic>()
                for (t in T) {
                    if (!gw.any { c -> c.length >= 3 && t.nn.indexOf(" $c") >= 0 }) continue
                    (if (t.isFine) gf else gs) += t
                }
                val gf2 = gf.sortedByDescending { it.all.size }
                val shown = (gs + gf2.take(6)).take(8)
                if (shown.isEmpty()) return emptyList()
                return listOf(SxTopicItem.Sug(AppLang.s(R.string.sx_t_specific), shown.map { it.name }, false))
            }

            if (q != lastQ) { lim = HashMap(); lastQ = q }

            val qj = q.replace(" ", "")
            val cands = ArrayList<String>()
            for (w in toks) {
                cands += w
                for (f in L.suf) if (w.length - f.length >= 2 && w.endsWith(f)) {
                    val s2 = w.substring(0, w.length - f.length)
                    if (s2 !in cands) cands += s2
                }
            }
            if (toks.size > 1) cands += toks.joinToString("")
            cands += qj
            for (c in cands.toList()) { val v = sw(c); if (v != c && v !in cands) cands += v }

            var res: List<Res> = ArrayList()
            val resM = ArrayList<Res>()
            val jn = if (toks.size > 1) toks.joinToString("") else ""
            var jhit = false
            for (t in T) {
                var best = 0
                for (c in cands) {
                    if (c.length < 2) continue
                    val th = if (c.length <= 3) 75 else 58
                    for (k in t.al) {
                        var v = sc(c, k)
                        if (v > 97 && t.isFine && k != t.nm[0]) v = 97
                        if (v >= th && v > best) best = v
                    }
                }
                val ex = t.isFine && qj in t.nm
                if (qj in t.nm) best = 101
                var wv = 0
                if (toks.all { w -> w in t.nw || strip(L, w) in t.nw || sw(w) in t.nw || sw(strip(L, w)) in t.nw }) wv = 99
                else if (toks.all { w ->
                        val s = strip(L, w)
                        val w2 = sw(w)
                        val s2 = sw(s)
                        (w in t.wd || s in t.wd || w2 in t.wd || s2 in t.wd) &&
                            (toks.size > 1 || maxOf(L.df[w] ?: 0, L.df[s] ?: 0, L.df[w2] ?: 0, L.df[s2] ?: 0) <= WCAP)
                    }) wv = 96
                if (wv > best) best = wv
                val jx = ex || (jn.isNotEmpty() && (jn in t.al || jn in t.nm))
                if (jx) { jhit = true; best = 101 }
                if (best != 0) resM += Res(t, best, jx)
            }
            res = resM
            if (jhit) res = res.filter { it.j }
            val rel = ArrayList<Topic>()
            if (!jhit && res.any { it.t.page && it.v >= 100 }) {
                for (r in res) if (r.t.isFine && r.v >= 99) rel += r.t
                res = res.filter { it.t.page }
            }
            // broad category (p*) matched by name -> show the specific topics whose name contains the word instead
            var hasFin = false
            var fz = ""
            if (res.any { isP(it.t.key) }) {
                val fin = ArrayList<Res>()
                val fc = ArrayList(cands)
                var maxP = 0
                for (r in res) if (isP(r.t.key) && r.v > maxP) maxP = r.v
                val fDirect = res.any { it.t.isFine && it.v >= 99 }
                if (!fDirect) for (r in res) {
                    if (isP(r.t.key) && r.v < 99 && r.v == maxP) {
                        if (fz.isEmpty()) fz = r.t.name
                        for (w in r.t.nn.trim().split(" ")) if (w.length >= 3 && w !in fc) fc += w
                    }
                }
                for (t in T) {
                    if (!t.isFine) continue
                    if (fc.any { c -> c.length >= 3 && t.nn.indexOf(" $c") >= 0 }) fin += Res(t, 100, false, true)
                }
                if (fin.isNotEmpty()) {
                    hasFin = true
                    res = res.filter { !isP(it.t.key) && !it.t.isFine } + fin
                }
            }
            var nfBest = 0
            for (r in res) if (!r.t.isFine && r.v > nfBest) nfBest = r.v
            if (nfBest != 0) {
                res = res.filter { it.forced || !it.t.isFine || it.v > nfBest || it.t.all.size >= 5 || it.t.name.split(" ").size <= 3 }
            }
            if (res.isEmpty()) return emptyList()
            res = res.sortedWith(Comparator { a, b -> if (b.v != a.v) b.v - a.v else b.t.all.size - a.t.all.size })
            val top = res[0].v
            val minV = if (top >= 100) 99 else if (top >= 99) top - 20 else top - 8
            val okr = res.filter { it.v >= minV }
            val shown = okr.take(if (hasFin) 12 else 6)
            val out = ArrayList<SxTopicItem>()
            val sg = shown.filter { !it.t.isFine }
            if (fz.isNotEmpty() && top >= 99) out += SxTopicItem.Sug(AppLang.s(R.string.sx_t_did_you_mean), listOf(fz), true)
            if (top < 99) out += SxTopicItem.Sug(AppLang.s(R.string.sx_t_did_you_mean), (if (sg.isNotEmpty()) sg else shown).map { it.t.name }, true)
            if (top < 70) return out
            var relh: SxTopicItem? = null
            if (rel.isNotEmpty()) {
                val rs = rel.sortedByDescending { it.all.size }
                relh = SxTopicItem.Sug(AppLang.s(R.string.sx_t_related), rs.take(8).map { it.name }, false)
            }
            for (r in shown) {
                val t = r.t
                val n = t.all.size
                val limit = lim[t.key] ?: (if (shown.size > 3) 3 else 20)
                var wkShown = false
                val small = if (t.cur.isNotEmpty())
                    AppLang.s(R.string.sx_t_picked_fmt, Bn.digits(t.cur.size)) + (if (n > t.cur.size) " + " + AppLang.s(R.string.sx_t_auto_fmt, Bn.digits(n - t.cur.size)) else "")
                else AppLang.p(R.plurals.sx_ayahs_t, n, Bn.digits(n))
                out += SxTopicItem.Head(t.name, small)
                for (p in t.all.take(limit)) {
                    if (p.k == 2 && !wkShown) { wkShown = true; out += SxTopicItem.Sub(AppLang.s(R.string.sx_t_possible)) }
                    out += SxTopicItem.Ayah(p.s, p.a, p.note)
                }
                if (n > limit) out += SxTopicItem.More(t.key, n - limit)
                if (relh != null && t.page) { out += relh; relh = null }
            }
            if (okr.size > shown.size && top >= 70) {
                out += SxTopicItem.Sug(AppLang.s(R.string.sx_t_more_topics), okr.subList(shown.size, Math.min(okr.size, shown.size + 10)).map { it.t.name }, false)
            }
            if (relh != null) out += relh
            return out
        }
    }

    private val NOT_WS = "[^" + SxText.WS.substring(1, SxText.WS.length - 1) + "]"
    private val CUT_TAIL = Regex("${SxText.WS}+$NOT_WS*\\z")

    /** HTML row(it): the text is the note (Bengali, so Bengali mode only), else the translation, cut at 118 letters (at a word end) when over 120. */
    private fun rowText(m: SxTopicItem.Ayah, data: QuranData.Data): String {
        var txt = if (AppLang.isBn && m.note.isNotEmpty()) m.note else data.translation(m.s, m.a)
        if (txt.length > 120) txt = CUT_TAIL.replace(txt.substring(0, 118), "") + "…"
        return txt
    }

    /** Turns the topic items into screen rows (the ayah row is the same `.item` with a number circle as everywhere). */
    fun rows(items: List<SxTopicItem>, data: QuranData.Data): List<SxRow> = items.map { m ->
        when (m) {
            is SxTopicItem.Sug -> SxRow.TopicSug(m.label, m.names, m.question)
            is SxTopicItem.Head -> SxRow.TopicHead(m.name, m.small)
            is SxTopicItem.Sub -> SxRow.TopicSub(m.text)
            is SxTopicItem.Ayah -> SxRow.Item(
                QuranRow(
                    Bn.digits(m.s), AppLang.s(R.string.sx_ref_fmt, QuranIndex.names[m.s - 1], Bn.digits(m.a)),
                    rowText(m, data), null, m.s, m.a,
                ),
            )
            is SxTopicItem.More -> SxRow.TopicMore(m.key, AppLang.s(R.string.sx_topic_more_fmt, Bn.digits(m.left)))
        }
    }
}
