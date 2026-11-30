package com.islamic.sangi.ui.screens

import android.app.Application
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.Bookmark
import com.islamic.sangi.logic.BookmarkStore
import com.islamic.sangi.logic.LastRead
import com.islamic.sangi.logic.LastReadStore
import com.islamic.sangi.logic.QuranData
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.logic.SearchHistoryStore
import com.islamic.sangi.logic.TafsirData
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// ======================================================================
// Reader state: ReaderTarget, ReaderUiState, Reader
// ======================================================================
/** HTML `reader = { s, a }`. [token] grows on every openSurah / prev / next (= a new renderReader of the HTML). */
data class ReaderTarget(
    val s: Int = 1,
    val a: Int = 1,
    val token: Int = 0,
    /** The back button says "← সার্চে ফিরুন" (the surah was opened from a search). */
    val fromSearch: Boolean = false,
    /** Opened from the Bookmarks page (HTML `bmBack`): the back button says "← বুকমার্কে ফিরুন" and returns there. */
    val fromBookmarks: Boolean = false,
)

/** The tafsir boxes of the shown surah: which are open, and the text once it is loaded. */
data class TafsirState(
    val open: Set<Int> = emptySet(),
    val text: List<String>? = null,
    val failed: Boolean = false,
)

data class ReaderAyah(val n: Int, val num: String, val arabic: String, val translation: String)

/** Everything #quranread shows (HTML renderReader + ayahRow). */
data class ReaderUiState(
    val s: Int,
    /** The ayah to scroll to when the page is rendered (HTML scrollIntoView, only if > 1). */
    val target: Int,
    val token: Int,
    val fromSearch: Boolean,
    val fromBookmarks: Boolean = false,
    val arabicName: String,
    val title: String,
    val meta: String,
    val bismillah: Boolean,
    val hasPrev: Boolean,
    val hasNext: Boolean,
    /** Empty until the Quran text is loaded. */
    val ayahs: List<ReaderAyah>,
    val bookmarked: Set<Int>,
    /** The "last read" ayah if it is in this surah. */
    val marked: Int?,
    val tafsir: TafsirState,
)

object Reader {
    /** The ayah rows of one surah (rebuilt only when the surah changes). */
    fun ayahs(s: Int, data: QuranData.Data): List<ReaderAyah> =
        (1..QuranIndex.AYAHS[s - 1]).map { ReaderAyah(it, Bn.digits(it), data.arabic(s, it), data.translation(s, it)) }

    fun build(t: ReaderTarget, ayahs: List<ReaderAyah>, bm: List<Bookmark>, last: LastRead?, tafsir: TafsirState) = ReaderUiState(
        s = t.s,
        target = t.a,
        token = t.token,
        fromSearch = t.fromSearch,
        fromBookmarks = t.fromBookmarks,
        arabicName = "سُورَةُ " + QuranIndex.AR[t.s - 1],
        title = AppLang.s(R.string.player_surah_fmt, QuranIndex.names[t.s - 1]),
        meta = AppLang.s(if (t.s in QuranIndex.MADANI) R.string.sx_madani else R.string.sx_makki) + " · " + AppLang.p(R.plurals.sx_ayahs, QuranIndex.AYAHS[t.s - 1], Bn.digits(QuranIndex.AYAHS[t.s - 1])),
        bismillah = t.s != 1 && t.s != 9,
        hasPrev = t.s > 1,
        hasNext = t.s < 114,
        ayahs = ayahs,
        bookmarked = bm.filter { it.type == "ayah" && it.s == t.s }.map { it.a }.toSet(),
        marked = last?.takeIf { it.s == t.s }?.a,
        tafsir = tafsir,
    )

    /** The Home "last read" card (HTML paintLast): surah name and digits in the app language. */
    fun lastReadLabel(last: LastRead?): String =
        if (last == null) AppLang.s(R.string.home_last_start, QuranIndex.names[0])
        else AppLang.s(R.string.rd_last_fmt, QuranIndex.names[last.s - 1], Bn.digits(last.a))
}

// ======================================================================
// QuranViewModel
// ======================================================================
/** Where the Quran list is scrolled to: the first row on screen and how far it is scrolled up (px). */
data class ListPos(val index: Int = 0, val offset: Int = 0)

/** HTML `qBack = { tab, q, y }`: the search the person left to open a surah, so coming back can restore it. */
data class SearchBack(val tab: QuranTab, val query: String, val pos: ListPos)

/**
 * Logic of #quran and #quranread (HTML `qTab`, the search input, `quranRows`, `homeQ`, `openSurah`, `renderReader`).
 * Activity scope (created in AppNav): the pill and the search text stay while the person moves between pages, like the HTML.
 */
class QuranViewModel(private val app: Application) : AndroidViewModel(app) {
    /** The pill and the text the search runs on, changed together so one change = one search (never a half-updated pair). */
    private data class Crit(val tab: QuranTab = QuranTab.Surah, val q: String = "")

    private val crit = MutableStateFlow(Crit())
    private val tab: QuranTab get() = crit.value.tab

    /** What is in the search box right now (every keystroke). The box itself follows this value, never the delayed one. */
    private val query = MutableStateFlow("")

    /** [crit].q is the text the search actually runs on: [query] after the 120 ms pause of the HTML (`qSearchT`), or at once (see [applyNow]). */
    private var applyJob: Job? = null

    /** The search box text, for the box to follow when it is changed from outside (restore, tapped word, tapped suggestion). */
    val input: StateFlow<String> = query
    private val bookmarks = BookmarkStore.flow(app)

    /** The recent searches (a result was opened from them), newest first. */
    val history: StateFlow<List<String>> = SearchHistoryStore.flow(app)

    fun clearHistory() = SearchHistoryStore.clear(app)

    private val sx = SxSearch()
    private val topics = SxTopics.Search()
    private val words = SxWords.Search()
    private val moreTick = MutableStateFlow(0)
    private val ready = MutableStateFlow(false)

    /** True once the topic cards are built (or failed): a result drawn before would get the cards pushed in above it. */
    private val topicsDone = MutableStateFlow(false)

    /**
     * The one thread that runs the search, so a slow phone never stops drawing while it works. [sx], [topics] and [words] keep their
     * state between calls (how many rows are shown, the last text) and are not thread safe: everything that reads or changes them
     * goes through this thread, one call at a time, and the main thread only receives the finished result.
     */
    private val searchThread = Executors.newSingleThreadExecutor { Thread(it, "quran-search").apply { isDaemon = true } }.asCoroutineDispatcher()

    /** Redraws the list with the current state of the search objects. */
    private fun redraw() = moreTick.update { it + 1 }

    /** Changes a search object on the search thread (never while a search reads it), then redraws. */
    private fun adjust(change: () -> Unit) {
        viewModelScope.launch(searchThread) {
            change()
            redraw()
        }
    }

    override fun onCleared() = searchThread.close()

    /** Surah pill with a text = HTML SX.run (smart search); everything else = the plain lists. */
    private fun compute(t: QuranTab, q: String, b: List<Bookmark>): QuranUiState {
        if (t == QuranTab.Word) {
            // HTML SX.words(value.trim()); no view while the word list is still being built
            val view = words.view(SxSearch.jsTrim(q)) ?: return QuranUiState(t, q, empty = QuranEmpty.Loading)
            return QuranUiState(t, q, words = view)
        }
        if (t == QuranTab.Surah && q.trim().isNotEmpty()) {
            val idx = SxIndex.cached()
            val data = QuranData.cached()
            if (idx == null || data == null || !topicsDone.value) return QuranUiState(t, q, empty = QuranEmpty.Loading) // index / topic cards still loading
            val env = SxEnv(idx, b, LastReadStore.read(app))
            val rq = SxSynonyms.en(q) // HTML quranRows: rq = SX.en(input)
            val tq = SxTopics.topicQ(rq)
            // topic cards use the Bengali words (rq); in English mode the search itself gets the text as typed
            val sq = if (AppLang.isBn) rq else q
            var items = sx.run(sq, env)
            var topicRows: List<SxRow> = emptyList()
            // HTML: topic cards only for 1-2 words without digits, and not when the result starts with a para (পারা) block
            val startsPara = (items.firstOrNull() as? SxItem.Head)?.title?.startsWith(AppLang.s(R.string.sx_h_para)) == true
            // the topic data (topics.json) is in Bengali only, so English mode shows no topic cards
            if (AppLang.isBn && SxTopics.ready() && SxTopics.allowed(rq, tq) && !startsPara) {
                val tx = topics.html(tq)
                if (tx.isNotEmpty()) {
                    topicRows = SxTopics.rows(tx, data)
                    items = sx.run(sq, env, noPart = true) // HTML SX.run(rq, true)
                }
            }
            val rows = topicRows + SxRows.build(items, data)
            return QuranUiState(t, q, emptyList(), if (rows.isEmpty()) QuranEmpty.NoMatch else null, rows)
        }
        return QuranList.build(t, q, b)
    }

    val state: StateFlow<QuranUiState> = combine(crit, bookmarks, moreTick, ready) { c, b, _, _ -> compute(c.tab, c.q, b) }
        .flowOn(searchThread)
        .stateIn(viewModelScope, SharingStarted.Eagerly, compute(tab, crit.value.q, bookmarks.value))

    /** HTML click on `.pill-more` (SX.more + quranRows). */
    fun more(type: String) = adjust { sx.more(type) }

    /** HTML click on `[data-wtype]` (SX.setW(type, null)). */
    fun setWordType(type: String) = adjust { words.type = type }

    /** HTML click on `[data-wsort]` (SX.setW(null, sort)). */
    fun setWordSort(sort: String) = adjust { words.sort = sort }

    /** HTML click on the words `.pill-more` (SX.more("w")). */
    fun wordsMore() = adjust { words.more() }

    /** HTML click on `[data-wk]`: the word goes into the search box and the Surah pill is shown. */
    fun pickWord(word: String) {
        applyJob?.cancel()
        query.value = word
        crit.value = Crit(QuranTab.Surah, word)
    }

    /** HTML click on `.tp-more` (LIM + quranRows). */
    fun topicMore(key: String) = adjust { topics.more(key) }

    /** HTML click on a `.tp-sug` button: the input gets the topic name and the search runs again (the pill stays). */
    fun suggest(name: String) { applyNow(name) }

    /** HTML `qBack`: set by [open] when a search was active; used up the next time the Quran page shows. */
    private var back: SearchBack? = null

    /** Where the Quran page list is scrolled to, reported by the screen. */
    private var listPos = ListPos()

    private val _listScroll = MutableStateFlow<ListPos?>(null)

    /** Where the Quran page must scroll after coming back from the reader (HTML `window.scrollTo(qBack.y)`, else top). */
    val listScroll: StateFlow<ListPos?> = _listScroll

    private val target = MutableStateFlow(ReaderTarget())
    private val tafsir = MutableStateFlow(TafsirState())
    private val text = MutableStateFlow<QuranData.Data?>(null)
    private val last = LastReadStore.flow(app)
    private var tafsirJob: Job? = null

    /** The token of the render the reader page has already scrolled for. */
    private var scrolledToken = -1

    private var route: String? = null

    /** The rows of the shown surah, built once per surah (bookmark / tafsir taps reuse them). */
    private var rowsCache: Pair<Int, List<ReaderAyah>>? = null

    private fun rowsOf(s: Int, d: QuranData.Data?): List<ReaderAyah> {
        if (d == null) return emptyList()
        rowsCache?.let { if (it.first == s) return it.second }
        return Reader.ayahs(s, d).also { rowsCache = s to it }
    }

    val reader: StateFlow<ReaderUiState> = combine(target, text, bookmarks, last, tafsir) { t, d, b, l, tf ->
        Reader.build(t, rowsOf(t.s, d), b, l, tf)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Reader.build(target.value, emptyList(), bookmarks.value, last.value, tafsir.value))

    /** HTML paintLast(): the text of the Home "last read" card. */
    val lastReadLabel: StateFlow<String> = last.map { Reader.lastReadLabel(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Reader.lastReadLabel(last.value))

    private var focusPending = false

    init {
        // Everything the page needs is built in the background, each part on its own, and the list redraws when it is ready.
        // (A failure is logged and the page goes on without that part; cancelling on clear is not a failure.)
        viewModelScope.launch { // the search index, so the smart search finds it ready
            try { SxIndex.load(app); ready.value = true } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.e("QuranSearch", "search index failed", e) }
        }
        viewModelScope.launch { // the topic cards (HTML TOPICSX build(), run when idle there)
            try { if (AppLang.isBn) SxTopics.load(app) } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.e("QuranSearch", "topics failed", e) }
            topicsDone.value = true // also after a failure: the search then runs without cards instead of waiting for ever
            redraw()
        }
        viewModelScope.launch { // the word list (HTML words(), built on first use there)
            try { SxWords.load(QuranData.load(app)); redraw() } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.e("QuranSearch", "words failed", e) }
        }
        viewModelScope.launch { // the reader needs the Quran text
            try { text.value = QuranData.load(app) } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.e("QuranReader", "Quran text failed", e) }
        }
    }

    /** HTML click on a pill: quranRows() runs on the text that is in the box right now (no waiting for the 120 ms pause). */
    fun setTab(t: QuranTab) {
        applyJob?.cancel()
        crit.value = Crit(t, query.value)
    }

    /**
     * HTML `input` handler of #surahSearch: an empty box searches at once, a text waits 120 ms after the last keystroke
     * (the fuzzy search over the whole vocabulary then runs once per pause instead of once per key).
     */
    fun setQuery(q: String) {
        query.value = q
        applyJob?.cancel()
        if (q.trim().isEmpty()) {
            crit.update { it.copy(q = q) }
        } else {
            applyJob = viewModelScope.launch {
                delay(120)
                crit.update { it.copy(q = q) }
            }
        }
    }

    /** The search box is set from code (HTML `input.value = ...; quranRows()`): search at once. */
    private fun applyNow(q: String) {
        applyJob?.cancel()
        query.value = q
        crit.update { it.copy(q = q) }
    }

    /** HTML list click -> openSurah(s, a): remember the search, clear the input, render the reader at (s, a). */
    fun open(s: Int, a: Int) {
        back = if (query.value.trim().isNotEmpty()) SearchBack(tab, query.value, listPos) else null
        if (tab == QuranTab.Surah) SearchHistoryStore.add(app, query.value)
        applyNow("")
        render(s, a, fromSearch = back != null)
    }

    /** HTML Bookmarks list click: qBack = null; openSurah(s, a); bmBack = true. */
    fun openFromBookmark(s: Int, a: Int) {
        back = null
        applyNow("")
        render(s, a, fromSearch = false, fromBookmarks = true)
    }

    /** HTML click on the Home "last read" card: openSurah(last.s, last.a); 1:1 when nothing is marked yet. */
    fun openLast() {
        val l = last.value
        back = null
        applyNow("")
        render(l?.s ?: 1, l?.a ?: 1, fromSearch = false)
    }

    /** HTML `[data-nav="prev" / "next"]`: the neighbouring surah from its first ayah. */
    fun step(delta: Int) {
        val t = target.value.s + delta
        if (t in 1..114) render(t, 1, target.value.fromSearch, target.value.fromBookmarks)
    }

    private fun render(s: Int, a: Int, fromSearch: Boolean, fromBookmarks: Boolean = false) {
        if (!BookmarkStore.okRef(s, a)) return
        tafsirJob?.cancel()
        tafsirJob = null
        tafsir.value = TafsirState() // a new render starts with every tafsir box closed
        target.value = ReaderTarget(s, a, target.value.token + 1, fromSearch, fromBookmarks)
    }

    /** True once per render: the reader page then scrolls to the target ayah (or to the top). */
    fun consumeReaderScroll(token: Int): Boolean = (token != scrolledToken).also { scrolledToken = token }

    /** HTML bmToggle from the reader. Returns true if the ayah is saved now. */
    fun toggleBookmark(a: Int): Boolean = BookmarkStore.toggleAyah(app, target.value.s, a)

    /** HTML `[data-mark]`: this ayah is the "last read" one. */
    fun markLast(a: Int) {
        LastReadStore.write(app, target.value.s, a)
        redraw() // the smart search answers "last read" from the same value
    }

    /** HTML tfToggle(): open / close the tafsir box of ayah [a]; the surah's text is loaded on the first opening. */
    fun toggleTafsir(a: Int) {
        val t = tafsir.value
        if (a in t.open) {
            tafsir.value = t.copy(open = t.open - a)
            return
        }
        tafsir.value = t.copy(open = t.open + a, failed = false)
        if (t.text != null || tafsirJob?.isActive == true) return
        val s = target.value.s
        tafsirJob = viewModelScope.launch {
            try {
                val list = TafsirData.load(app, s)
                if (target.value.s == s) tafsir.value = tafsir.value.copy(text = list, failed = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("QuranReader", "tafsir $s failed", e)
                if (target.value.s == s) tafsir.value = tafsir.value.copy(failed = true)
            }
        }
    }

    /**
     * The HTML page hooks, called by AppNav with every page that shows:
     * leaving the reader puts "সব সূরা" back on its button (`~quranread`); showing the Quran page right after the reader
     * restores the search and its scroll position, any other way of showing it forgets them (`hooks.quran`).
     */
    fun onRoute(newRoute: String) {
        val prev = route
        if (newRoute == prev) return
        route = newRoute
        if (prev == "quranread") target.value = target.value.copy(fromSearch = false)
        if (newRoute == "quran") {
            val fromReader = prev == "quranread"
            _listScroll.value = if (fromReader) back?.pos ?: ListPos() else null
            if (fromReader) back?.let { applyJob?.cancel(); query.value = it.query; crit.value = Crit(it.tab, it.query) }
            back = null
        }
    }

    fun onListScrolled(pos: ListPos) { listPos = pos }

    fun listScrollDone() { _listScroll.value = null }

    /** HTML homeQ(tab, q) (+ the focus the Home chips and card give the input): called from the Home search before opening. */
    fun startFromHome(tabKey: String, q: String, focus: Boolean) {
        applyJob?.cancel()
        query.value = q
        crit.value = Crit(QuranTab.fromKey(tabKey), q)
        focusPending = focus
    }

    private var voiceJob: Job? = null

    /**
     * HTML voice-search runSearch(q): try each candidate on the Surah pill and keep the first that finds something
     * (no "no match" message); if none does, show the first candidate.
     * Waits (at most 6 s) for the search index, tries the candidates on the search thread WITHOUT touching the UI flow, and applies
     * only the winner once, so the phone does not stutter and a half-loaded index never picks a wrong candidate.
     */
    fun voiceSearch(cands: List<String>) {
        if (cands.isEmpty()) return
        voiceJob?.cancel()
        // show the first guess at once, so the Quran page is never empty while the better one is searched
        startFromHome("surah", cands[0], false)
        voiceJob = viewModelScope.launch {
            // the index AND the topic cards: while the cards are pending compute() answers "loading", which would reject every candidate
            withTimeoutOrNull(6000) { ready.first { it }; topicsDone.first { it } }
            if (SxIndex.cached() == null || QuranData.cached() == null || !topicsDone.value) return@launch
            for (c in cands) {
                val b = bookmarks.value
                if (withContext(searchThread) { compute(QuranTab.Surah, c, b).empty == null }) {
                    if (c != cands[0]) startFromHome("surah", c, false)
                    return@launch
                }
            }
        }
    }

    /** True once if the page should put the cursor in the search box when it opens (HTML `setTimeout(focus, 80)`). */
    fun consumeFocus(): Boolean = focusPending.also { focusPending = false }
}
