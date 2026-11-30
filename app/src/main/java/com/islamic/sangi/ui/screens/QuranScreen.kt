package com.islamic.sangi.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.AppSearchBar
import com.islamic.sangi.ui.components.FilterPill
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.NumRow
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.listEdges
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.Palette
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssEllipseGlow
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

// ======================================================================
// QuranScreen: the list page (Surah / Juz / Bookmarks / Words pills + smart search results)
// ======================================================================
/** What the page does (HTML #quranTabs, #surahSearch, #quranList click). */
class QuranActions(
    val onNavigate: (route: String) -> Unit = {},
    val onTab: (QuranTab) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    /** HTML openSurah(s, a); the caller then opens "quranread". */
    val onOpen: (s: Int, a: Int) -> Unit = { _, _ -> },
    /** True once when the page should focus the search box on opening (Home chips). */
    val consumeFocus: () -> Boolean = { false },
    /** HTML `.pill-more` (SX.more). */
    val onMore: (type: String) -> Unit = {},
    /** HTML `[data-tsug]` button: search for this topic name. */
    val onSuggest: (name: String) -> Unit = {},
    /** The "clear" button of the recent searches. */
    val onHistoryClear: () -> Unit = {},
    /** HTML `[data-tmore]` button: show 20 more ayahs of this topic. */
    val onTopicMore: (key: String) -> Unit = {},
    /** HTML `[data-wtype]` / `[data-wsort]` / words `.pill-more` / `[data-wk]`. */
    val onWordType: (type: String) -> Unit = {},
    val onWordSort: (sort: String) -> Unit = {},
    val onWordsMore: () -> Unit = {},
    val onWord: (word: String) -> Unit = {},
    /** Where the list is scrolled to, kept for coming back from the reader. */
    val onScrolled: (pos: ListPos) -> Unit = {},
    /** Called once the page has scrolled to the requested position. */
    val onScrollRestored: () -> Unit = {},
)

/**
 * Section #quran of the HTML. Measured in headless Chromium at 390px (all y relative to the page top):
 * banner 8 below the header, 119.3 high, 12 gap; search bar 50 high (48dp buttons, was 42), 14 gap; pills 40 high, 12 gap; list rows 76
 * (last 75); the note 12 below the list; section 12 + main 8 below.
 * [input] = what is in the search box (every keystroke); [state] is the search result, which waits 120 ms after typing (like the HTML).
 */
@Composable
fun QuranScreen(
    state: QuranUiState,
    actions: QuranActions,
    restorePos: ListPos? = null,
    input: String = state.query,
    history: List<String> = emptyList(),
) {
    val c = AppTheme.colors
    val list = rememberLazyListState()
    LaunchedEffect(list) {
        snapshotFlow { ListPos(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) }.collect { actions.onScrolled(it) }
    }
    // HTML hooks.quran after the reader: back to where the search was (else to the top), once the list has that many rows
    LaunchedEffect(restorePos) {
        val pos = restorePos ?: return@LaunchedEffect
        withTimeoutOrNull(1000) { snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > pos.index } }
        list.scrollToItem(pos.index, pos.offset)
        actions.onScrollRestored()
    }
    // a new search or another pill: back up to the search box so the first result is in view (not on the first run, and not while
    // the list is being put back after the reader)
    var firstRun by remember { mutableStateOf(true) }
    LaunchedEffect(state.tab, state.query) {
        if (firstRun) { firstRun = false; return@LaunchedEffect }
        if (restorePos == null && list.firstVisibleItemIndex > 1) list.scrollToItem(1)
    }
    Box(Modifier.fillMaxSize().background(c.pale)) {
        // imePadding: the keyboard pushes the page (and the bar) up instead of covering the last rows (same as Home)
        Column(Modifier.fillMaxSize().imePadding()) {
            AppHeader(
                title = stringResource(R.string.title_quran),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                LazyColumn(
                    state = list,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine)),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp), // banner margin-top 8; below the note: section 12 + main 8
                ) {
                    item(key = "hero") {
                        Column {
                            Hero(Modifier.padding(horizontal = 8.dp))
                            Spacer(Modifier.height(12.dp)) // banner margin-bottom
                        }
                    }
                    item(key = "search") {
                        Column {
                            SearchBar(input, state.tab, actions, Modifier.padding(horizontal = 8.dp))
                            Spacer(Modifier.height(14.dp)) // bar margin-bottom (wins over the pills' 12)
                        }
                    }
                    item(key = "tabs") {
                        Column {
                            Tabs(state.tab, actions.onTab)
                            Spacer(Modifier.height(12.dp)) // pills margin-bottom = list margin-top
                        }
                    }
                    // recent searches: only on the Surah pill with an empty box (the smart search is the one that takes free text)
                    if (state.tab == QuranTab.Surah && input.isBlank() && history.isNotEmpty()) {
                        item(key = "history") {
                            Column {
                                History(history, actions)
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }
                    quranBody(state, actions)
                    item(key = "note") {
                        Column {
                            Spacer(Modifier.height(12.dp)) // list margin-bottom
                            Note(Modifier.padding(horizontal = 8.dp))
                        }
                    }
                }
            }
            BottomBar(selected = "quran") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

/**
 * The list under the pills, drawn row by row: only the rows on screen are composed (a surah list has 114 rows, a search over 100).
 * Every row sits in the one `.list` look, see [listRows].
 */
private fun LazyListScope.quranBody(state: QuranUiState, actions: QuranActions) {
    val empty = state.empty
    val words = state.words
    val results = state.results
    when {
        empty != null -> listRows(1) { EmptyText(stringResource(empty.message())) }
        state.tab == QuranTab.Word && words != null -> wordsRows(words, actions)
        results != null -> listRows(results.size) { i -> ResultRow(results[i], last = i == results.lastIndex, actions) }
        else -> listRows(state.rows.size) { i ->
            val r = state.rows[i]
            NumRow(r.num, r.title, r.sub, r.arabic, last = i == state.rows.lastIndex) { actions.onOpen(r.s, r.a) }
        }
    }
}

/** [count] rows in the `.list` look: --surface, a border above the first row and below the last one. */
private fun LazyListScope.listRows(count: Int, row: @Composable (Int) -> Unit) {
    items(count) { i -> Box(Modifier.listEdges(first = i == 0, last = i == count - 1)) { row(i) } }
}

/** The box says what this pill searches (Juz and Bookmarks only match a number or a surah name; Surah is the smart search). */
@StringRes
private fun QuranTab.hint(): Int = when (this) {
    QuranTab.Surah -> R.string.qr_search_hint
    QuranTab.Juz -> R.string.qr_search_hint_juz
    QuranTab.Bookmarks -> R.string.qr_search_hint_bm
    QuranTab.Word -> R.string.qr_search_hint_word
}

@StringRes
private fun QuranEmpty.message(): Int = when (this) {
    QuranEmpty.NoBookmarks -> R.string.qr_empty_bm
    QuranEmpty.NoMatch -> R.string.qr_empty_match
    QuranEmpty.Loading -> R.string.qr_loading
}

/**
 * `.banner.qs-hero`: the shared banner (the HTML `.qs-art` does not show on this page), the Quran icon (40 in a 75.25 high box), and a centred
 * gold-gradient title (clamp(26px, 7.4vw, 30px) / 700 / 1.3) over a white line (16 / 500 / 1.55, 5 above).
 */
@Composable
private fun Hero(modifier: Modifier) {
    val c = AppTheme.colors
    val vw = LocalConfiguration.current.screenWidthDp
    val titleSp = (vw * 0.074f).coerceIn(26f, 30f)
    BannerSurface(modifier) {
        Box(Modifier.size(width = 40.dp, height = 75.25.dp), Alignment.Center) {
            Icon(AppIcons.QuranSolid, null, Modifier.size(40.dp), tint = c.goldSoft)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.qr_hero_title),
                style = cssText(titleSp.sp, 700, 1.3f).copy(
                    brush = Brush.verticalGradient(listOf(Palette.Gold77, Palette.Gold53)),
                ),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.qr_hero_sub),
                style = cssText(16.sp, 500, 1.55f), color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
            )
        }
    }
}

/**
 * `.qs-bar`: the shared [AppSearchBar]. When the page opens from a Home chip it also puts the cursor in the box (HTML `setTimeout(focus, 80)`).
 */
@Composable
private fun SearchBar(query: String, tab: QuranTab, actions: QuranActions, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (actions.consumeFocus()) {
            delay(80)
            // the box can already be off screen (the list was restored scrolled down): then there is nothing to focus
            runCatching { focus.requestFocus() }.onSuccess { keyboard?.show() }
        }
    }
    AppSearchBar(
        value = query,
        hint = stringResource(tab.hint()),
        description = stringResource(R.string.qr_search_cd),
        onValue = actions.onQuery,
        modifier = modifier,
        focusRequester = focus,
    )
}

/** The recent searches: a title with a clear button, then one pill per search (a tap runs it again). */
@Composable
private fun History(items: List<String>, actions: QuranActions) {
    val c = AppTheme.colors
    val clearCd = stringResource(R.string.qr_history_clear_cd)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.qr_history_title),
                style = cssText(14.sp, 600, 1.5f), color = c.muted, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = actions.onHistoryClear)
                    .semantics { contentDescription = clearCd }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.qr_history_clear), style = cssText(14.sp, 600, 1.5f), color = c.gT2) }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { q -> FilterPill(q, on = false) { actions.onSuggest(q) } }
        }
    }
}

/** `.pills#quranTabs`: scrolls sideways, gap 8, 8 from the screen edges; the chosen pill is filled --g. */
@Composable
private fun Tabs(selected: QuranTab, onTab: (QuranTab) -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterPill(stringResource(R.string.qr_tab_surah), selected == QuranTab.Surah, role = Role.Tab) { onTab(QuranTab.Surah) }
        FilterPill(stringResource(R.string.qr_tab_juz), selected == QuranTab.Juz, role = Role.Tab) { onTab(QuranTab.Juz) }
        FilterPill(stringResource(R.string.qr_tab_bm), selected == QuranTab.Bookmarks, role = Role.Tab) { onTab(QuranTab.Bookmarks) }
        FilterPill(stringResource(R.string.qr_tab_word), selected == QuranTab.Word, role = Role.Tab) { onTab(QuranTab.Word) }
    }
}

/** `.empty.muted` inside the list: padding 18 / 4, centred, 16 / 1.6 in --muted. */
@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = cssText(16.sp, 500, 1.6f), color = AppTheme.colors.muted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 18.dp),
    )
}

/** `.note`: --cream-2 box, 1px --cream-line, radius 6, padding 11, 14sp / 1.5 in --gold-text. */
@Composable
private fun Note(modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.sm)
    Text(
        stringResource(R.string.qr_note),
        style = cssText(14.sp, 400, 1.5f), color = c.goldText,
        modifier = modifier
            .fillMaxWidth()
            .background(c.cream2, shape)
            .border(1.dp, c.creamLine, shape)
            .padding(11.dp),
    )
}

/**
 * `.tp-sug`: flex, wrap, centred, gap 8, padding 10 4 0, 15sp in --muted; each button is padding 4 14, 0.65 --rule border,
 * pill, --cream background, --g-t2, weight 800. [SxRow.TopicSug.question] adds the "?" after the buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicSug(r: SxRow.TopicSug, onSuggest: (String) -> Unit) {
    val c = AppTheme.colors
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(r.label, style = cssText(15.sp, 400, 1.75f), color = c.muted, modifier = Modifier.align(Alignment.CenterVertically))
        r.names.forEach { name ->
            val shape = RoundedCornerShape(999.dp)
            Text(
                name, style = cssText(15.sp, 800, 1.75f), color = c.gT2,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .clip(shape)
                    .background(c.cream, shape)
                    .border(BorderStroke(0.65.dp, c.rule), shape)
                    .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null) { onSuggest(name) }
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }
        if (r.question) Text("?", style = cssText(15.sp, 400, 1.75f), color = c.muted, modifier = Modifier.align(Alignment.CenterVertically))
    }
}

/**
 * The Words pill (HTML SX.words), as list rows: `.pills.pills-gap` (flex, gap 8, margin 12 0 8; no side padding, the list is full width),
 * the `.muted.muted-pad` count line, `.item.tap` rows (the number is the position, the word is `b`, Arabic in `.ar-xl`),
 * and the centred `.pill-more`.
 */
private fun LazyListScope.wordsRows(v: WordsView, actions: QuranActions) {
    val head = 2 // the pills and the count line
    val more = if (v.moreLabel != null) 1 else 0
    listRows(head + v.rows.size + more) { i ->
        val c = AppTheme.colors
        when {
            i == 0 -> Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill(stringResource(R.string.qr_w_ar), v.type == "ar") { actions.onWordType("ar") }
                // the second pill is the language of the translation that is shown
                val tr = if (AppLang.isBn) "bn" else "en"
                FilterPill(stringResource(if (AppLang.isBn) R.string.qr_w_bn else R.string.qr_w_en), v.type == tr) { actions.onWordType(tr) }
                FilterPill(stringResource(R.string.qr_w_freq), v.sort == "freq") { actions.onWordSort("freq") }
                FilterPill(stringResource(R.string.qr_w_alpha), v.sort == "alpha") { actions.onWordSort("alpha") }
            }
            i == 1 -> Text(
                v.summary, style = cssText(16.sp, 500, 1.6f), color = c.muted,
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 8.dp),
            )
            i < head + v.rows.size -> {
                val j = i - head
                val r = v.rows[j]
                NumRow(r.num, r.word, r.sub, null, last = j == v.rows.lastIndex && v.moreLabel == null, arabicTitle = r.arabic) { actions.onWord(r.word) }
            }
            else -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
                v.moreLabel?.let { label -> FilterPill(label, false) { actions.onWordsMore() } }
            }
        }
    }
}

/** One row of the smart-search list: `.group-title`, `.item` or `.pill-more` inside the one `.list`. [last] = the last row of it. */
@Composable
private fun ResultRow(r: SxRow, last: Boolean, actions: QuranActions) {
    val c = AppTheme.colors
    when (r) {
        // .group-title inside .list: margin 18 6 8, 16sp / 500 in --muted
        is SxRow.Head -> Text(
            r.text, style = cssText(16.sp, 500, 1.75f), color = c.muted,
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 8.dp),
        )
        is SxRow.Item -> NumRow(r.row.num, r.row.title, r.row.sub, r.row.arabic, last) { actions.onOpen(r.row.s, r.row.a) }
        is SxRow.Ayah -> AyahRow(r, last) { actions.onOpen(r.s, r.a) }
        // .muted.muted-pad: 16 / 1.6 in --muted, padding 2 6 8
        is SxRow.Note -> Text(
            r.text, style = cssText(16.sp, 500, 1.6f), color = c.muted,
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 8.dp),
        )
        // .pill-more: margin 8 auto, centred
        is SxRow.More -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
            FilterPill(r.label, false) { actions.onMore(r.type) }
        }
        is SxRow.TopicSug -> TopicSug(r, actions.onSuggest)
        // .tp-h: flex, baseline, space-between, gap 10, padding 16 4 8; b 19 / 600 in --g-t2, small 14 in --muted
        is SxRow.TopicHead -> Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(r.name, style = cssText(19.sp, 600, 1.75f), color = c.gT2, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Text(r.small, style = cssText(14.sp, 400, 1.75f), color = c.muted)
        }
        // .tp-sub: margin 12 4 4, 14 / 700 in --gold-text
        is SxRow.TopicSub -> Text(
            r.text, style = cssText(14.sp, 700, 1.75f), color = c.goldText,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
        )
        // .tp-more: block, margin 12 auto 4, padding 7 18, 1.3 --gold border, pill, --tint, 15 / 600 in --g-t2
        is SxRow.TopicMore -> Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), Alignment.Center) {
            val shape = RoundedCornerShape(999.dp)
            Text(
                r.label, style = cssText(15.sp, 600, 1.75f), color = c.gT2,
                modifier = Modifier
                    .clip(shape)
                    .background(c.tint, shape)
                    .border(BorderStroke(1.3.dp, c.gold), shape)
                    .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null) { actions.onTopicMore(r.key) }
                    .padding(horizontal = 18.dp, vertical = 7.dp),
            )
        }
    }
}

/**
 * ayItem(): the shared [NumRow] (number circle, title 18 / 500, chevron) with a body: the Arabic text (20sp, line 2, right aligned,
 * margin 6 0, --g-t2, Naskh; only when the row shows it) and the translation (16 / 1.6 in --muted, 2 above).
 */
@Composable
private fun AyahRow(r: SxRow.Ayah, last: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    NumRow(r.num, r.title, sub = "", last = last, body = {
        if (r.arabic != null) {
            Text(
                r.arabic,
                style = cssText(20.sp, 400, 2f, FontArabic).copy(textDirection = TextDirection.Rtl),
                color = c.gT2, textAlign = TextAlign.Right,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
        }
        val small = cssText(16.sp, 500, 1.6f)
        val marked = r.marked
        if (marked != null) {
            val text = buildAnnotatedString {
                if (marked.cutStart) append("… ")
                marked.pieces.forEach { p ->
                    if (p.mark) withStyle(SpanStyle(background = Palette.Gold77)) { append(p.text) } else append(p.text)
                }
                if (marked.cutEnd) append(" …")
            }
            Text(text, style = small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
        } else if (r.plain != null) {
            Text(r.plain, style = small, color = c.muted, modifier = Modifier.padding(top = 2.dp))
        }
    }, onClick = onClick)
}

// ======================================================================
// ReaderScreen: one surah, ayah by ayah
// ======================================================================
/** What the reader page does (HTML #quranread and #readList clicks). */
class ReaderActions(
    val onNavigate: (route: String) -> Unit = {},
    /** HTML `[data-nav="back"]`. */
    val onBack: () -> Unit = {},
    /** HTML `[data-nav="prev" / "next"]`: -1 or +1. */
    val onStep: (delta: Int) -> Unit = {},
    /** True once per render: scroll to the target ayah now. */
    val consumeScroll: (token: Int) -> Boolean = { false },
    val onMark: (ayah: Int) -> Unit = {},
    val onTafsir: (ayah: Int) -> Unit = {},
    /** HTML bmToggle: returns true if the ayah is saved now. */
    val onBookmark: (ayah: Int) -> Boolean = { false },
)

/** The list items before ayah 1: the header card and the first row of buttons. */
private const val HEADER_ITEMS = 2

private const val BISMILLAH = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"

/**
 * Section #quranread of the HTML. Measured in headless Chromium at 390px: card 8 below the header (245.7 high with the
 * bismillah line), 12 gap, buttons 38 high, 12 gap, the ayah list (4px gold line on top, 1.5 below), 12, buttons.
 * The ayahs are a LazyColumn (the HTML adds them in chunks of 60).
 */
@Composable
fun ReaderScreen(state: ReaderUiState, actions: ReaderActions) {
    val c = AppTheme.colors
    val list = rememberLazyListState()
    val toast = rememberToastState()
    val addedMsg = stringResource(R.string.rd_bm_added)
    val removedMsg = stringResource(R.string.rd_bm_removed)
    val markedMsg = stringResource(R.string.rd_marked)

    // HTML openSurah / prev / next: top of the page, or the target ayah in the middle of the screen
    LaunchedEffect(state.token, state.ayahs.isEmpty()) {
        if (state.ayahs.isEmpty() || !actions.consumeScroll(state.token)) return@LaunchedEffect
        if (state.target <= 1) {
            list.scrollToItem(0)
        } else {
            val index = HEADER_ITEMS + state.target - 1
            list.scrollToItem(index)
            val info = list.layoutInfo
            info.visibleItemsInfo.firstOrNull { it.index == index }?.let {
                val view = info.viewportEndOffset - info.viewportStartOffset
                list.scrollBy(-(view - it.size) / 2f)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_quranread),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                LazyColumn(
                    state = list,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine)),
                ) {
                    item(key = "head") {
                        SurahCard(state, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp))
                    }
                    item(key = "nav-top") {
                        Column {
                            NavPills(state, actions)
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(4.dp).background(c.gold))
                        }
                    }
                    items(
                        count = state.ayahs.size,
                        key = { "a${state.s}:${state.ayahs[it].n}" },
                    ) { i ->
                        val a = state.ayahs[i]
                        AyahItem(
                            a = a,
                            index = i,
                            count = state.ayahs.size,
                            marked = state.marked == a.n,
                            saved = a.n in state.bookmarked,
                            tafsir = state.tafsir,
                            onMark = { actions.onMark(a.n); toast.show(markedMsg) },
                            onTafsir = { actions.onTafsir(a.n) },
                            onBookmark = { toast.show(if (actions.onBookmark(a.n)) addedMsg else removedMsg) },
                        )
                    }
                    item(key = "nav-bottom") {
                        Column(Modifier.padding(bottom = 32.dp)) { // pills margin 12 + section 12 + main 8
                            Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.gold))
                            Spacer(Modifier.height(12.dp))
                            NavPills(state, actions)
                        }
                    }
                }
            }
            BottomBar(selected = "quran") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/**
 * `#quranread > .card.tc`: radius 22, 1px gold border, padding 14, green gradient with a gold glow in the top right corner
 * and a faint 48px star pattern. Arabic name 16 / 600, title 18 / 600 gold (18 above and below), meta 16 / 500 / 1.6,
 * bismillah 28 / 2.2 under a thin gold line.
 */
@Composable
private fun SurahCard(s: ReaderUiState, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val glowShadow = Palette.Green20A18
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = glowShadow, spotColor = glowShadow)
            .clip(shape)
            .drawBehind {
                drawRect(
                    cssLinearGradient(150f, listOf(Palette.Green36, Palette.Green28, Palette.Green20_a), listOf(0f, 0.45f, 1f)),
                )
                starPattern()
                cssEllipseGlow(size.width, 0f, size.width * 1.2f, size.height * 0.9f, Palette.Gold77A30, 0.55f)
            }
            .border(1.dp, c.gold, shape)
            .padding(15.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            s.arabicName,
            style = cssText(16.sp, 600, 1.75f, FontArabic).copy(
                textDirection = TextDirection.Rtl,
                shadow = Shadow(Palette.BlackA25, Offset(0f, 4f), 12f),
            ),
            color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Text(
            s.title, style = cssText(18.sp, 600, 1.75f), color = Palette.Gold74, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        )
        Text(
            s.meta, style = cssText(16.sp, 500, 1.6f), color = Palette.WhiteA88, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (s.bismillah) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Gold77A40))
            Text(
                BISMILLAH,
                style = cssText(28.sp, 400, 2.2f, FontArabic).copy(textDirection = TextDirection.Rtl),
                color = Palette.Gold74, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
            )
        }
    }
}

/** The card's background tile (SVG 48x48: a square and a diamond, white at 7 %). */
internal fun DrawScope.starPattern() {
    val u = 1.dp.toPx()
    val tile = 48f * u
    val color = Palette.WhiteA8
    val stroke = Stroke(u)
    val diamond = Path().apply {
        moveTo(24f * u, 4f * u); lineTo(44f * u, 24f * u); lineTo(24f * u, 44f * u); lineTo(4f * u, 24f * u); close()
    }
    var y = 0f
    while (y < size.height) {
        var x = 0f
        while (x < size.width) {
            withTransform({ translate(x, y) }) {
                drawRect(color, Offset(12f * u, 12f * u), Size(24f * u, 24f * u), style = stroke)
                drawPath(diamond, color, style = stroke)
            }
            x += tile
        }
        y += tile
    }
}

/** `#quranread .pills`: centred, gap 8; buttons 38 high, padding 0 16, 14sp. Prev / next are hidden at the two ends. */
@Composable
private fun NavPills(s: ReaderUiState, actions: ReaderActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (s.hasPrev) NavPill(stringResource(R.string.rd_prev)) { actions.onStep(-1) }
        NavPill(stringResource(
            when {
                s.fromBookmarks -> R.string.rd_back_bm
                s.fromSearch -> R.string.rd_back_search
                else -> R.string.rd_all
            },
        )) { actions.onBack() }
        if (s.hasNext) NavPill(stringResource(R.string.rd_next)) { actions.onStep(1) }
    }
}

@Composable
internal fun NavPill(label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .height(38.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, c.line), shape)
            .clickable(role = Role.Button, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(14.sp, 400, 1.2f), color = c.ink, maxLines = 1, softWrap = false)
    }
}

/**
 * HTML ayahRow() inside #readList: padding 18 16 22, 14 between the parts: number star, Arabic (28 / 2.2), divider and
 * translation (19 / 500 / 2), the tafsir box (when open), the three buttons. Every second row has a faint gold wash.
 */
@Composable
private fun AyahItem(
    a: ReaderAyah,
    index: Int,
    count: Int,
    marked: Boolean,
    saved: Boolean,
    tafsir: TafsirState,
    onMark: () -> Unit,
    onTafsir: () -> Unit,
    onBookmark: () -> Unit,
) {
    val c = AppTheme.colors
    val open = a.n in tafsir.open
    val last = index == count - 1
    // The list background goes from --cream to --tint over its whole height
    val top = lerp(c.cream, c.tint, index.toFloat() / count)
    val bottom = lerp(c.cream, c.tint, (index + 1f) / count)
    val rule = if (c.isDark) Palette.WhiteA8 else Palette.Gold35A16
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(top, bottom)))
                if (index % 2 == 1) drawRect(Brush.horizontalGradient(listOf(Palette.Gold77A10, Palette.Gold77A0)))
                if (!last) {
                    val h = 1.dp.toPx()
                    drawRect(rule, Offset(0f, size.height - h), Size(size.width, h))
                }
            }
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = if (last) 22.dp else 23.dp),
    ) {
        NumberStar(a.num)
        Text(
            a.arabic,
            style = cssText(28.sp, 400, 2.2f, FontArabic).copy(textDirection = TextDirection.Rtl),
            color = c.gT2, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 26.dp), // 14 gap + margin 10 / 12 + 14 gap
        )
        Divider(Modifier.fillMaxWidth().height(16.dp))
        Spacer(Modifier.height(14.dp))
        Text(
            a.translation, style = cssText(19.sp, 500, 2f), color = c.ink2, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        // tfIn: fades in from 4px above in .22s
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -12 },
            exit = ExitTransition.None,
        ) {
            TafsirBox(tafsir, a.n, Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(20.dp)) // the (empty) tafsir row's 14 gap + margin 6
        Actions(marked, open, saved, onMark, onTafsir, onBookmark, Modifier.align(Alignment.CenterHorizontally))
    }
}

/** `.num` of the reader: two gold-edged squares (one turned 45 degrees) behind the number; 38px, 44 for 3 digits. */
@Composable
private fun NumberStar(num: String) {
    val c = AppTheme.colors
    val box = if (num.length >= 3) 44.dp else 38.dp
    val fs = when {
        num.length >= 3 -> 12.5.sp
        num.length == 2 -> 14.sp
        else -> 16.sp
    }
    Box(
        Modifier.size(box).drawBehind {
            val inset = 6.dp.toPx()
            val side = size.width - 2 * inset
            val topLeft = Offset(inset, inset)
            val radius = CornerRadius(3.dp.toPx())
            val line = 1.6.dp.toPx()
            fun square() {
                drawRoundRect(c.cream2, topLeft, Size(side, side), radius)
                drawRoundRect(
                    c.gold, topLeft + Offset(line / 2, line / 2), Size(side - line, side - line), radius, Stroke(line),
                )
            }
            square()
            rotate(45f) { square() }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(num, style = cssText(fs, 700, 1.75f), color = c.gT2, maxLines = 1)
    }
}

/** HTML `--divider` (SVG 320x16, drawn min(300px, 88 %) wide): two fading lines, a diamond, two leaves and dots. */
@Composable
private fun Divider(modifier: Modifier) {
    val shapes = remember {
        listOf(
            "M160 2.8L164.6 8L160 13.2L155.4 8Z",
            "M154.6 8C152.6 3.6 144.6 3.6 138.6 8C144.6 12.4 152.6 12.4 154.6 8Z",
            "M165.4 8C167.4 3.6 175.4 3.6 181.4 8C175.4 12.4 167.4 12.4 165.4 8Z",
        ).map { PathParser().parsePathString(it).toPath() }
    }
    Box(modifier.drawBehind {
        val gold = Palette.Gold45_a
        val clear = gold.copy(alpha = 0f)
        val w = minOf(300.dp.toPx(), size.width * 0.88f)
        val k = minOf(w / 320f, size.height / 16f)
        withTransform({
            translate((size.width - 320f * k) / 2f, (size.height - 16f * k) / 2f)
            scale(k, k, Offset.Zero)
        }) {
            drawRect(Brush.horizontalGradient(listOf(clear, gold), startX = 8f, endX = 128f), Offset(8f, 7.6f), Size(120f, 0.8f))
            drawRect(Brush.horizontalGradient(listOf(gold, clear), startX = 192f, endX = 312f), Offset(192f, 7.6f), Size(120f, 0.8f))
            shapes.forEach { drawPath(it, gold, style = Stroke(0.8f, join = StrokeJoin.Round)) }
            listOf(
                160f to 1.1f, 147f to 0.9f, 173f to 0.9f, 134.2f to 1.2f, 185.8f to 1.2f, 130.6f to 0.7f, 189.4f to 0.7f,
            ).forEach { (x, r) -> drawCircle(gold, r, Offset(x, 8f)) }
        }
    })
}

/** `.tf-box`: dashed gold border 1.2, radius 14, --cream, padding 12 14, 16.5 / 1.9 in --ink-2. */
@Composable
private fun TafsirBox(t: TafsirState, ayah: Int, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val body = cssText(16.5.sp, 400, 1.9f)
    Column(
        modifier
            .fillMaxWidth()
            .background(c.cream, shape)
            .drawBehind {
                val w = 1.2.dp.toPx()
                drawRoundRect(
                    c.gold, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(14.dp.toPx()),
                    Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            .padding(horizontal = 15.2.dp, vertical = 13.2.dp),
    ) {
        val text = t.text
        when {
            text != null -> {
                Text(
                    stringResource(R.string.rd_tf_head),
                    style = cssText(14.sp, 700, 1.9f).copy(letterSpacing = 0.02.em), color = c.gT2,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Text(text.getOrElse(ayah - 1) { "" }, style = body, color = c.ink2)
            }
            t.failed -> Text(stringResource(R.string.rd_tf_failed), style = body, color = c.ink2)
            else -> Text(stringResource(R.string.rd_tf_loading), style = body, color = c.ink2)
        }
    }
}

private class AyIcon(vararg d: String) {
    val paths: List<Path> = d.map { PathParser().parsePathString(it).toPath() }
}

/** `.ay-acts`: one pill with the three 44x36 buttons: last read (flag), tafsir, bookmark. */
@Composable
private fun Actions(
    marked: Boolean,
    tafsirOpen: Boolean,
    saved: Boolean,
    onMark: () -> Unit,
    onTafsir: () -> Unit,
    onBookmark: () -> Unit,
    modifier: Modifier,
) {
    val flag = remember { AyIcon("M5 21V4m0 0h12l-2 4 2 4H5") }
    val tafsir = remember { AyIcon("M12 4 2.5 9 12 14l9.5-5L12 4Z", "M6 11.5V16c0 1.5 2.7 3 6 3s6-1.5 6-3v-4.5") }
    val bookmark = remember { AyIcon("M6 6a2 2 0 0 1 2-2h5M6 6v15l6-4 6 4v-9", "M18 3v6M15 6h6") }
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .clip(shape)
            .background(Palette.WhiteA55, shape)
            .border(1.dp, Palette.Gold35A28, shape)
            .padding(1.dp),
    ) {
        ActionButton(flag, stringResource(R.string.rd_mark), on = marked, filled = marked, divider = false, onMark)
        ActionButton(tafsir, stringResource(R.string.rd_tafsir), on = tafsirOpen, filled = false, divider = true, onTafsir)
        ActionButton(bookmark, stringResource(R.string.rd_bookmark), on = saved, filled = saved, divider = true, onBookmark)
    }
}

/** `.ay-act`: icon 19px, stroke 1.8, #5f6b62; on = #0b5a20 (flag and bookmark also get a light fill). */
@Composable
private fun ActionButton(
    icon: AyIcon,
    label: String,
    on: Boolean,
    filled: Boolean,
    divider: Boolean,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val color = if (on) Palette.Green20_b else Palette.Neutral40
    Box(
        Modifier
            .size(width = 44.dp, height = 36.dp)
            .background(if (pressed) Palette.BlackA7 else Color.Transparent)
            .drawBehind { if (divider) drawRect(Palette.Gold35A20, Offset.Zero, Size(1.dp.toPx(), size.height)) }
            .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
            .semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(19.dp).drawBehind {
                val k = size.width / 24f
                withTransform({ scale(k, k, Offset.Zero) }) {
                    icon.paths.forEach { p ->
                        if (filled) drawPath(p, Palette.Green20A18_a)
                        drawPath(p, color, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            },
        )
    }
}
