package com.islamic.sangi.logic

import android.app.Application
import com.islamic.sangi.R
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.ui.screens.QuranText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer

/** One card of the grid: HTML `.nm` with the number, the Arabic name, the spelling and the meaning. */
data class NameCard(val i: Int, val num: String, val ar: String, val tr: String, val mean: String, val done: Boolean)

/** What the Names page shows. */
data class NamesUiState(
    val cards: List<NameCard> = emptyList(),
    /** HTML `chipF`: 0 all, 1 learned, 2 left. */
    val filter: Int = 0,
    /** "৫/৯৯ শেখা হয়েছে" (+ " · N টি দেখানো হচ্ছে" while searching). */
    val count: String = "",
    /** The Reset pill says "নিশ্চিত?" for 3 s after the first tap. */
    val confirmReset: Boolean = false,
)

/** Messages the page shows as a toast; [undo] is the "আনডু" button of the HTML toast (null = none). */
class NamesMessage(val text: String, val undo: (() -> Unit)? = null)

/** Logic of #names (HTML js/13-names-hijri-zakat.js, "99 Names": draw(), the grid / chip / reset handlers). */
class NamesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val done = NamesStore.flow(app)
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(0)
    private val confirm = MutableStateFlow(false)
    private var confirmJob: Job? = null

    /** The text of the search box (kept while the user visits other pages, like the HTML input). */
    val input: StateFlow<String> get() = query

    val state: StateFlow<NamesUiState> = combine(done, query, filter, confirm) { d, q, f, c -> build(d, q, f, c) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, build(done.value, "", 0, false))

    /** One toast at a time; the screen shows it and calls [messageShown]. */
    val message = MutableStateFlow<NamesMessage?>(null)
    fun messageShown() { message.value = null }

    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: Int) { filter.value = f }

    /** HTML grid click: toggle the name; the toast offers Undo. */
    fun toggle(i: Int) {
        val was = i in done.value
        NamesStore.set(app, i, !was)
        message.value = NamesMessage(AppLang.s(if (was) R.string.nm_toast_unmarked else R.string.nm_toast_marked)) { NamesStore.set(app, i, was) }
    }

    /** HTML #namesReset: nothing learned -> toast; first tap -> "নিশ্চিত?" for 3 s; second tap -> clear all. */
    fun reset() {
        if (done.value.isEmpty()) {
            message.value = NamesMessage(AppLang.s(R.string.nm_toast_none))
            return
        }
        if (!confirm.value) {
            confirm.value = true
            confirmJob = viewModelScope.launch {
                delay(3000)
                confirm.value = false
            }
            return
        }
        confirmJob?.cancel()
        confirm.value = false
        NamesStore.clear(app)
        message.value = NamesMessage(AppLang.s(R.string.nm_toast_cleared))
    }

    private fun build(done: Set<Int>, rawQuery: String, chip: Int, confirmReset: Boolean): NamesUiState {
        val q = bnQ(rawQuery.trim())
        val qb = bnN(q)
        val ql = QuranText.normLat(q)
        val qa = QuranText.normAr(q)
        val nm = NUM.matchEntire(q)?.groupValues?.get(1)?.toIntOrNull()
        val flt = if (chip != 0) chip else when {
            LEARNED.matches(q) -> 1
            LEFT.matches(q) -> 2
            else -> 0
        }
        val cards = ArrayList<NameCard>()
        NamesData.all.forEachIndexed { i, n ->
            val key = KEYS[i]
            val hit = key.latin.contains(ql) || key.arabic.contains(qa) || key.bn.contains(qb)
            val match = when {
                flt != 0 -> {
                    if ((flt == 1) != (i in done)) false
                    else !(chip != 0 && q.isNotEmpty() && nm == null && !hit)
                }
                nm != null -> nm == i + 1
                else -> !(q.isNotEmpty() && !hit)
            }
            if (match) cards.add(NameCard(i, Bn.digits(i + 1), n.ar, if (AppLang.isBn) n.trBn else n.tr, if (AppLang.isBn) n.meanBn else n.mean, i in done))
        }
        val count = AppLang.s(R.string.nm_count_fmt, Bn.digits(done.size), Bn.digits(99)) +
            (if (q.isNotEmpty()) " · " + AppLang.s(R.string.nm_showing_fmt, Bn.digits(cards.size)) else "")
        return NamesUiState(cards, chip, count, confirmReset)
    }

    /** What one name is searched by: English spelling and meaning without hyphens, spaces and apostrophes ("Ar-Rahman" = "ar rahman"), the Arabic without harakat, the Bengali folded. */
    private class NameKey(val latin: String, val arabic: String, val bn: String)

    private companion object {
        val KEYS: List<NameKey> by lazy {
            NamesData.all.map { NameKey(QuranText.normLat(it.tr + " " + it.mean), QuranText.normAr(it.ar), bnN(it.trBn + it.meanBn)) }
        }
        val NUM = Regex("^(?:(?:নাম|name)\\s*)?(\\d+)$")
        val LEARNED = Regex("^(শেখা|learned)$")
        val LEFT = Regex("^(বাকি|অশেখা|শেখা হয়নি|left|remaining|unlearned)$")
        val STRIP = Regex("['\\u2019\\u02BB\\u02BF`\\-\\u200c\\u200d\\s]")

        /** HTML bnQ: NFC, Bengali / Arabic-Indic / Persian digits to Latin, lower case. */
        fun bnQ(t: String): String = buildString {
            for (ch in Normalizer.normalize(t, Normalizer.Form.NFC)) {
                append(
                    when (ch) {
                        in '০'..'৯' -> '0' + (ch - '০')
                        in '٠'..'٩' -> '0' + (ch - '٠')
                        in '۰'..'۹' -> '0' + (ch - '۰')
                        else -> ch
                    },
                )
            }
        }.lowercase()

        /** HTML bnN: bnQ without apostrophes, hyphens and spaces. */
        fun bnN(t: String): String = bnQ(t).replace(STRIP, "")
    }
}
