package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/** One row of the dua list (HTML `.item.tap` made by duaRows). */
data class DuaRow(val id: String, val num: String, val title: String, val category: String)

data class DuaUiState(
    /** HTML `duaCat`: "All" or one of the DUACAT keys. */
    val cat: String = "All",
    val rows: List<DuaRow> = emptyList(),
    /** HTML `duaCur`: the dua the reader page (#duaread) shows; "" = none yet. */
    val current: String = "",
    /** HTML `duaBack`: the reader was opened from Bookmarks, so its middle button goes back there. */
    val fromBookmarks: Boolean = false,
)

/** What the reader page shows (HTML renderDua). */
data class DuaReaderUi(
    val id: String,
    val title: String,
    /** "ইবাদত · ১ / ৫" */
    val meta: String,
    val src: String,
    val saved: Boolean,
    val parts: List<DuaPart>,
    val hasPrev: Boolean,
    val hasNext: Boolean,
    val fromBookmarks: Boolean,
)

/** Logic of #dua and #duaread (HTML js/10-dua.js: duaPool, duaRows, duaTab, openDua, renderDua, the reader clicks). */
class DuaViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(build("All", "", false))
    val state: StateFlow<DuaUiState> = _state.asStateFlow()

    /** The tab keys in the order of the HTML buttons. */
    val tabs = listOf("All", "Daily Life", "Protection", "Worship", "Forgiveness")

    /** The reader page; null = no dua chosen yet (HTML hooks.duaread then shows #dua). */
    val reader: StateFlow<DuaReaderUi?> = combine(_state, BookmarkStore.duaIds(app)) { s, saved -> reader(s, saved) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, reader(_state.value, BookmarkStore.duaIds(app).value))

    /** HTML `duaTab(cat)`. */
    fun setCat(cat: String) = _state.update { build(cat, it.current, it.fromBookmarks) }

    /** HTML list click: `duaBack = false; openDua(id)`. */
    fun open(id: String) = _state.update { build(it.cat, id, false) }

    /** Bookmarks page row: `duaTab("All"); duaBack = true; openDua(id)`. */
    fun openFromBookmarks(id: String) = _state.update { build("All", id, true) }

    /** HTML `[data-nav="prev" / "next"]`: the neighbour in the same sequence the reader shows. */
    fun step(delta: Int) = _state.update { s ->
        val seq = sequence(s.cat, s.current)
        val n = seq.getOrNull(seq.indexOfFirst { it.id == s.current } + delta)
        if (n == null) s else build(s.cat, n.id, s.fromBookmarks)
    }

    /** HTML `#duaBm`: bmToggle; true if the dua is saved now (the screen shows the toast). */
    fun toggleBookmark(): Boolean {
        val id = _state.value.current
        if (id.isEmpty()) return false
        return BookmarkStore.toggleDua(app, id)
    }

    private var lastRoute: String? = null

    /** HTML `hooks["~duaread"]`: leaving the reader forgets that it came from Bookmarks. */
    fun onRoute(route: String) {
        if (lastRoute == "duaread" && route != "duaread") _state.update { it.copy(fromBookmarks = false) }
        lastRoute = route
    }

    /** HTML `duaPool()`. */
    private fun pool(cat: String) = DuaData.ALL.filter { cat == "All" || it.cat == cat }

    /** HTML renderDua: the tab's pool, or all duas when the current one is not in it. */
    private fun sequence(cat: String, current: String): List<Dua> {
        val p = pool(cat)
        return if (p.any { it.id == current }) p else DuaData.ALL
    }

    private fun build(cat: String, current: String, back: Boolean): DuaUiState = DuaUiState(
        cat = cat,
        rows = pool(cat).mapIndexed { i, d -> DuaRow(d.id, Bn.digits(i + 1), d.title, DuaData.catName(d.cat)) },
        current = current,
        fromBookmarks = back,
    )

    private fun reader(s: DuaUiState, saved: Set<String>): DuaReaderUi? {
        val seq = sequence(s.cat, s.current)
        val i = seq.indexOfFirst { it.id == s.current }
        if (i < 0) return null
        val d = seq[i]
        return DuaReaderUi(
            id = d.id,
            title = d.title,
            meta = DuaData.catName(d.cat) + " · " + Bn.digits(i + 1) + " / " + Bn.digits(seq.size),
            src = d.src,
            saved = d.id in saved,
            parts = d.parts,
            hasPrev = i > 0,
            hasNext = i < seq.size - 1,
            fromBookmarks = s.fromBookmarks,
        )
    }
}
