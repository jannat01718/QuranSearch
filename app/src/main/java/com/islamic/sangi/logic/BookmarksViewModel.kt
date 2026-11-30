package com.islamic.sangi.logic

import android.app.Application
import com.islamic.sangi.R
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** One row of #bookmarks: a saved ayah (`<b>Surah · Ayah N</b>`) or a saved dua (`<b>dua title</b><small>Saved dua</small>`). */
/** [id] is set for a saved dua (then [s] / [a] are 0): HTML `data-open="dua" data-id`. */
data class BookmarkRow(val key: String, val s: Int, val a: Int, val title: String, val id: String? = null) {
    val isDua get() = id != null
}

/** What the Bookmarks page shows. [count] = 0 hides the bar and shows the empty state. */
data class BookmarksUiState(
    val rows: List<BookmarkRow> = emptyList(),
    val newestFirst: Boolean = true,
) {
    val count get() = rows.size
}

/** Logic of #bookmarks (HTML js/11-bookmarks-page.js: bmRows, bmRemove with Undo, bmSort, bmClear). */
class BookmarksViewModel(private val app: Application) : AndroidViewModel(app) {
    private val saved = BookmarkStore.flow(app)
    private val newest = MutableStateFlow(BookmarkStore.order(app) != "old")

    val state: StateFlow<BookmarksUiState> = combine(saved, newest) { list, n -> build(list, n) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, build(saved.value, newest.value))

    /** What Undo puts back (HTML `gone`); one step, the last removal. */
    private var gone: List<BookmarkStore.Removed> = emptyList()

    /** HTML bmSort click. */
    fun toggleOrder() {
        newest.value = !newest.value
        BookmarkStore.setOrder(app, if (newest.value) "new" else "old")
    }

    /** HTML bmRemove([key]). Returns true if something was removed (the page then shows the Undo toast). */
    fun remove(key: String): Boolean = removeKeys(listOf(key))

    /** HTML bmClear: every listed bookmark, ayahs and duas. */
    fun clearAll(): Boolean = removeKeys(state.value.rows.map { it.key })

    private fun removeKeys(keys: List<String>): Boolean {
        val r = BookmarkStore.removeKeys(app, keys)
        if (r.isEmpty()) return false
        gone = r
        return true
    }

    /** HTML Undo action of the toast. */
    fun undo() {
        val g = gone
        gone = emptyList()
        if (g.isNotEmpty()) BookmarkStore.restore(app, g)
    }

    private fun build(list: List<Bookmark>, newest: Boolean): BookmarksUiState {
        val rows = list.mapNotNull {
            when (it.type) {
                "ayah" -> BookmarkRow(it.key, it.s, it.a, AppLang.s(R.string.sx_ref_fmt, QuranIndex.names[it.s - 1], Bn.digits(it.a)))
                "dua" -> DuaData.byId(it.id)?.let { d -> BookmarkRow(it.key, 0, 0, d.title, d.id) }
                else -> null
            }
        }
        return BookmarksUiState(if (newest) rows else rows.asReversed(), newest)
    }
}
