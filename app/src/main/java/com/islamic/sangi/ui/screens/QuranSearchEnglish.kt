package com.islamic.sangi.ui.screens

import com.islamic.sangi.logic.SxSynEn
import java.text.Normalizer

/**
 * The English translation search. It follows the Bengali search of [SxSearch]: stop words, word stems, synonym groups,
 * close words for typos, "quoted phrases", OR, -not, ranking and partial matches. Pure Kotlin, no UI.
 *
 * One difference on purpose: Bengali also matches a word in the middle of another one. In English that gives wrong hits
 * ("war" in "toward"), so here whole words and stems are matched. A word start counts only for a word that is not in the
 * translation at all (a half typed word).
 */
object SxEnglish {
    private val MARKS = Regex("\\p{M}+")
    private val POSSESSIVE = Regex("['’]s(?![a-z])")
    private val APOSTROPHES = Regex("['‘’ʻʼʾʿ`]")
    private val NOT_WORD = Regex("[^a-z0-9]+")
    private val BLANKS = Regex("\\s+")
    private val QUOTE = Regex("\"([^\"]+)\"|“([^”]+)”")

    private val STOP = (
        "a an the of to in on at is are was were be been am and but for with from by as that this these those it its " +
            "he she they them his her their you your we our i me my who whom what which when where how why do does did " +
            "about verse verses ayah ayat surah sura quran tell show find say says said"
        ).split(" ").toHashSet()

    private val IRREGULAR: Map<String, String> = (
        "men:man women:woman children:child wives:wife forgave:forgive forgiven:forgive gave:give given:give " +
            "knew:know known:know saw:see seen:see fought:fight slew:slay slain:slay swore:swear sworn:swear " +
            "stole:steal stolen:steal goes:go wept:weep slept:sleep sought:seek sent:send brought:bring dying:die died:die lying:lie"
        ).split(" ").associate { val (a, b) = it.split(":"); a to b }

    /** Words that only look like they end in -ing. */
    private val KEEP = "evening morning nothing something everything anything during".split(" ").toHashSet()

    /** Lower case, no accents, no possessive 's, no apostrophes; everything else that is not a letter or digit is one space. */
    fun fold(t: String): String = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD)
        .replace(MARKS, "")
        .replace(POSSESSIVE, "")
        .replace(APOSTROPHES, "")
        .replace(NOT_WORD, " ")
        .replace("judgement", "judgment") // the translation writes "Judgement", people type "judgment": one spelling for both
        .trim()

    private fun undouble(w: String): String {
        val n = w.length
        return if (n >= 4 && w[n - 1] == w[n - 2] && w[n - 1] !in "aeioulsz") w.dropLast(1) else w
    }

    private fun hasVowel(w: String) = w.any { it in "aeiouy" }

    /** A light stem of one folded word. It is only compared with other stems, so it need not be a real word. */
    fun stem(word: String): String {
        var w = IRREGULAR[word] ?: word
        if (w.length <= 3 || w in KEEP) return w
        w = when {
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("sses") || w.endsWith("ches") || w.endsWith("shes") || w.endsWith("xes") -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is") -> w.dropLast(1)
            else -> w
        }
        if (w in KEEP) return w
        if (w.endsWith("ing") && w.length >= 6 && hasVowel(w.dropLast(3))) w = undouble(w.dropLast(3))
        else if (w.endsWith("ed") && !w.endsWith("eed") && w.length >= 5 && hasVowel(w.dropLast(2))) w = undouble(w.dropLast(2))
        if (w.endsWith("ly") && w.length >= 6) w = w.dropLast(2)
        if (w.endsWith("ness") && w.length >= 7) w = w.dropLast(4)
        if (w.endsWith("e") && w.length > 3) w = w.dropLast(1)
        else if (w.endsWith("y") && w.length > 3) w = w.dropLast(1) + "i"
        return w
    }

    private fun stemAll(folded: String): String = folded.split(" ").joinToString(" ") { stem(it) }

    /** word or phrase -> the other words of every group it is in. */
    private val synonyms: Map<String, List<String>>

    /** The same, looked up by stem (used only when the typed form itself is not listed: "heaven" and "heavens" differ). */
    private val synonymsByStem: Map<String, List<String>>

    private val longestPhrase: Int

    init {
        val exact = HashMap<String, LinkedHashSet<String>>()
        val byStem = HashMap<String, LinkedHashSet<String>>()
        var longest = 1
        for (g in SxSynEn.GROUPS) {
            val words = g.map { fold(it) }.filter { it.isNotEmpty() }.distinct()
            for (x in words) {
                exact.getOrPut(x) { LinkedHashSet() }.addAll(words)
                byStem.getOrPut(stemAll(x)) { LinkedHashSet() }.addAll(words)
                longest = maxOf(longest, x.split(" ").size)
            }
        }
        synonyms = exact.mapValues { (k, v) -> v.filter { it != k } }
        synonymsByStem = byStem.mapValues { it.value.toList() }
        longestPhrase = longest
    }

    fun synonymsOf(term: String): List<String> =
        synonyms[term] ?: synonymsByStem[stemAll(term)]?.filter { it != term } ?: emptyList()

    /** The English index: per ayah the folded text and its stems, both padded with a space at both ends. */
    class Index(texts: Array<String>) {
        val n = texts.size
        val plain: Array<String> = Array(n) { " " + fold(texts[it]) + " " }
        val stems: Array<String> = Array(n) { " " + stemAll(plain[it].trim()) + " " }

        /** Every word with its count, in first seen order. */
        val vocab: Map<String, Int> by lazy {
            val m = LinkedHashMap<String, Int>()
            for (t in plain) for (w in t.split(" ")) if (w.isNotEmpty()) m[w] = (m[w] ?: 0) + 1
            m
        }
        val stemVocab: Set<String> by lazy { vocab.keys.mapTo(HashSet()) { stem(it) } }
    }

    /**
     * [full] = every word matched (best first), [partial] = only some. [tokens] = what to highlight (stems or stem phrases;
     * "abc*" = a word start). [close] = typed word -> close words searched instead. [onlyClose] = a close word was needed,
     * so the sound search is worth showing too.
     */
    class Result(
        val full: List<Int>,
        val partial: List<Int>,
        val tokens: List<String>,
        val close: List<Pair<String, List<String>>>,
        val onlyClose: Boolean,
    )

    /** One searched word or phrase. */
    private class Term(val text: String, val stem: String, val prefix: Boolean)

    private fun term(text: String, I: Index): Term {
        val s = stemAll(text)
        val unknown = ' ' !in text && text.length >= 4 && s !in I.stemVocab && text !in I.vocab
        return Term(text, s, unknown)
    }

    /** [position, weight, whole word] of a term in ayah [k], or null. */
    private fun find(I: Index, k: Int, t: Term): DoubleArray? {
        val at = I.stems[k].indexOf(" ${t.stem} ")
        if (at >= 0) {
            val whole = I.plain[k].contains(" ${t.text} ")
            return doubleArrayOf(at.toDouble(), if (whole) 1.0 else 0.8, if (whole) 1.0 else 0.0)
        }
        if (t.prefix) {
            val i = I.plain[k].indexOf(" ${t.text}")
            if (i >= 0) return doubleArrayOf(i.toDouble(), 0.6, 0.0)
        }
        return null
    }

    /** Splits typed words into terms; a known phrase ("day of judgment") stays one term. */
    private fun phrases(words: List<String>): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            var len = minOf(longestPhrase, words.size - i)
            while (len > 1 && words.subList(i, i + len).joinToString(" ") !in synonyms) len--
            out += words.subList(i, i + len).joinToString(" ")
            i += len
        }
        return out
    }

    private fun withoutStop(terms: List<String>): List<String> = terms.filter { it !in STOP }.ifEmpty { terms }

    /** Words of the translation 1-2 letters away from [word] (up to 5, the closest only), like fuzzyAlts(). */
    private fun closeWords(word: String, I: Index): List<String> {
        if (word.length < 5 || ' ' in word) return emptyList()
        if (I.vocab.keys.any { it.startsWith(word) }) return emptyList()
        val m = if (word.length >= 7) 2 else 1
        val found = ArrayList<Triple<String, Int, Int>>()
        for ((w, count) in I.vocab) {
            if (w.length < 3 || Math.abs(w.length - word.length) > m) continue
            val d = SxSynonyms.lev(word, w, m)
            if (d <= m) found += Triple(w, d, count)
        }
        val sorted = found.sortedWith(Comparator { x, y -> if (x.second != y.second) x.second - y.second else y.third - x.third })
        if (sorted.isEmpty()) return emptyList()
        return sorted.filter { it.second == sorted[0].second }.take(5).map { it.first }
    }

    /** [raw] = the typed text. [noPart] = leave out the partial list (topic cards are shown above). */
    fun search(raw: String, I: Index, noPart: Boolean = false): Result {
        val quoted = ArrayList<String>()
        val rest = QUOTE.replace(raw.lowercase()) { m -> quoted += fold(m.groups[1]?.value ?: m.groups[2]!!.value); " " }
        quoted.removeAll { it.isEmpty() }
        val groups = ArrayList<ArrayList<String>>().apply { add(ArrayList()) }
        val not = ArrayList<String>()
        for (w in rest.split(BLANKS)) {
            if (w.isEmpty()) continue
            if (w == "or" || w == "|") { groups.add(ArrayList()); continue }
            if ((w[0] == '-' || w[0] == '−') && w.length > 1) {
                val f = fold(w.substring(1))
                if (f.isNotEmpty()) not += f
                continue
            }
            val f = fold(w)
            if (f.isNotEmpty()) groups.last() += f.split(" ")
        }
        val termGroups = groups.map { withoutStop(phrases(it)) }.toMutableList()
        if (quoted.isNotEmpty()) for (i in termGroups.indices) termGroups[i] = termGroups[i] + quoted
        termGroups.removeAll { it.isEmpty() }
        if (termGroups.isEmpty()) return Result(emptyList(), emptyList(), emptyList(), emptyList(), false)

        if (termGroups.size > 1 || quoted.isNotEmpty() || not.isNotEmpty()) {
            val ts = termGroups.map { g -> g.map { term(it, I) } }
            val no = not.map { Term(it, stemAll(it), false) }
            val res = (0 until I.n).filter { k ->
                ts.any { g -> g.all { find(I, k, it) != null } } && no.none { find(I, k, it) != null }
            }
            return Result(res, emptyList(), ts.flatten().map { token(it) }.distinct(), emptyList(), false)
        }

        val words = termGroups[0].distinct()
        val need = words.size
        val typed = words.map { term(it, I) }
        val close = ArrayList<Pair<String, List<String>>>()
        val alts: List<List<Term>> = words.mapIndexed { j, x ->
            var a = synonymsOf(x)
            if (a.isEmpty() && typed[j].stem !in I.stemVocab) {
                val c = closeWords(x, I)
                if (c.isNotEmpty()) {
                    close += x to c
                    a = (c + c.flatMap { synonymsOf(it) }).distinct()
                }
            }
            a.map { Term(it, stemAll(it), false) }
        }
        val phrase = " " + typed.joinToString(" ") { it.stem } + " "
        val minPart = if (need >= 3) maxOf(2, Math.ceil(need * 0.6).toInt()) else 1
        val full = ArrayList<Pair<Int, Double>>()
        val part = ArrayList<Pair<Int, Double>>()
        for (k in 0 until I.n) {
            var cnt = 0
            var wt = 0.0
            var whole = 0
            val pos = ArrayList<Double>()
            for (j in 0 until need) {
                var best = find(I, k, typed[j])
                if (best == null || best[1] < 1) {
                    for (y in alts[j]) {
                        val r = find(I, k, y) ?: continue
                        val w = r[1] * 0.9
                        if (best == null || w > best[1]) best = doubleArrayOf(r[0], w, r[2])
                    }
                }
                if (best != null) {
                    cnt++
                    wt += best[1]
                    pos += best[0]
                    if (best[2] != 0.0) whole++
                }
            }
            if (cnt == 0) continue
            var sc = cnt * 100 + wt * 10 + whole * 4 + 5 * (1 - minOf(I.plain[k].length, 1500) / 1500.0)
            if (cnt == need) {
                if (need > 1) {
                    if (I.stems[k].contains(phrase)) sc += 1000
                    if ((1 until pos.size).all { pos[it] >= pos[it - 1] }) sc += 300
                    sc -= minOf(pos.max() - pos.min(), 400.0) / 10
                }
                full += k to sc
            } else if (cnt >= minPart) part += k to sc
        }
        val order = Comparator<Pair<Int, Double>> { a, b -> val d = b.second.compareTo(a.second); if (d != 0) d else a.first - b.first }
        val res = full.sortedWith(order).map { it.first }
        // Unlike Bengali, a long partial list is not dropped when nothing matched fully: the best ones beat an empty page
        val partial = if (!noPart && (need >= 3 || res.isEmpty())) part.sortedWith(order).map { it.first } else emptyList()
        val tokens = (typed.map { token(it) } + alts.flatten().map { token(it) }).distinct()
        return Result(res, partial, tokens, close, close.isNotEmpty())
    }

    private fun token(t: Term) = if (t.prefix) t.text + "*" else t.stem

    /** Marks the matched words and cuts to 16 pieces before / 44 after the first hit, like [SxHighlight.hl]. */
    fun hl(raw: String, tokens: List<String>): SxHl {
        val words = raw.split(" ")
        // the stems of all words in a row, each remembering which shown word it came from ("God-fearing" is two)
        val flat = ArrayList<String>()
        val folded = ArrayList<String>()
        val owner = ArrayList<Int>()
        words.forEachIndexed { i, w ->
            for (f in fold(w).split(" ")) if (f.isNotEmpty()) { folded += f; flat += stem(f); owner += i }
        }
        val marked = BooleanArray(words.size)
        for (t in tokens) {
            if (t.endsWith("*")) {
                val p = t.dropLast(1)
                folded.forEachIndexed { i, f -> if (f.startsWith(p)) marked[owner[i]] = true }
                continue
            }
            val parts = t.split(" ")
            for (i in 0..flat.size - parts.size) {
                if (parts.indices.all { flat[i + it] == parts[it] }) {
                    // small words inside a phrase stay unmarked
                    for (j in parts.indices) if (parts.size == 1 || folded[i + j] !in STOP) marked[owner[i + j]] = true
                }
            }
        }
        val first = marked.indexOfFirst { it }.coerceAtLeast(0)
        val a = maxOf(0, first - 16)
        val b = minOf(words.size, first + 44)
        val pieces = ArrayList<SxPiece>()
        for (i in a until b) {
            if (i > a) pieces += SxPiece(" ", false)
            pieces += SxPiece(words[i], marked[i])
        }
        return SxHl(a > 0, pieces, b < words.size)
    }
}
