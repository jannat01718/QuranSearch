package com.islamic.sangi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.NameCard
import com.islamic.sangi.logic.NamesMessage
import com.islamic.sangi.logic.NamesUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.FilterPill
import com.islamic.sangi.ui.components.AppSearchBar
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.flow.StateFlow
import com.islamic.sangi.ui.theme.Palette
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** What the page does (HTML `#namesSearch`, `#namesChips`, `#namesReset` and the `.nm` click). */
class NamesActions(
    val onNavigate: (route: String) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onFilter: (Int) -> Unit = {},
    val onToggle: (Int) -> Unit = {},
    val onReset: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/**
 * Section #names of the HTML: banner (no icon), gold search bar, three filter pills, the "N/99 learned" line with the Reset
 * pill, and the two-column grid of cards (gap 10). The CSS numbers come from the stylesheet (.banner, .qs-bar, .pills, .nm);
 * they were not measured in Chromium.
 */
@Composable
fun NamesScreen(
    state: NamesUiState,
    input: String,
    messages: StateFlow<NamesMessage?>,
    actions: NamesActions,
) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    val undo = stringResource(R.string.nm_undo)
    val message by messages.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        if (m.undo != null) toast.show(m.text, undo, m.undo) else toast.show(m.text)
        actions.onMessageShown()
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        // imePadding: the keyboard pushes the page (and the bar) up instead of covering the results (same as Home and Quran)
        Column(Modifier.fillMaxSize().imePadding()) {
            AppHeader(
                title = stringResource(R.string.title_names),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine))
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = 20.dp), // banner margin-top 8; section 12 + main 8 below the grid
                ) {
                    BannerSurface(Modifier.padding(horizontal = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.nm_banner_title), style = cssText(22.sp, 600, 1.75f), color = c.white)
                            Text(
                                stringResource(R.string.nm_banner_sub),
                                style = cssText(16.sp, 400, 1.75f), color = Palette.Green93,
                                modifier = Modifier.padding(top = 5.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp)) // banner margin-bottom
                    AppSearchBar(
                        value = input,
                        hint = stringResource(R.string.nm_search_hint),
                        description = stringResource(R.string.nm_search_cd),
                        onValue = actions.onQuery,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(14.dp)) // bar margin-bottom (wins over the pills' 12)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterPill(stringResource(R.string.nm_all), state.filter == 0) { actions.onFilter(0) }
                        FilterPill(stringResource(R.string.nm_learned), state.filter == 1) { actions.onFilter(1) }
                        FilterPill(stringResource(R.string.nm_left), state.filter == 2) { actions.onFilter(2) }
                    }
                    Spacer(Modifier.height(12.dp)) // pills margin-bottom
                    // count (#namesCount, margin 8 0) and the Reset pill, space-between
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            state.count,
                            style = cssText(16.sp, 500, 1.6f), color = c.muted,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        )
                        FilterPill(
                            stringResource(if (state.confirmReset) R.string.nm_confirm else R.string.nm_reset),
                            on = false,
                        ) { actions.onReset() }
                    }
                    if (state.cards.isEmpty()) {
                        Text(
                            stringResource(R.string.nm_no_match),
                            style = cssText(16.sp, 500, 1.6f), color = c.muted,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        )
                    } else {
                        // `.names-grid`: 2 equal columns, gap 10; every row is as high as its tallest card
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            state.cards.chunked(2).forEach { pair ->
                                Row(
                                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    pair.forEach { card ->
                                        NameCardView(card, Modifier.weight(1f).fillMaxHeight()) { actions.onToggle(card.i) }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/**
 * `.nm`: centred card, padding 12 8 11, 1px --line, radius 8; number (14, muted) at top 8 / left 10, Arabic name 28sp
 * (line 2), spelling 16 / 600 --g-t, meaning 14 muted (+2). `.nm.done`: cream gradient, #e9c65b border, a gold check at top 6 / right 10.
 */
@Composable
private fun NameCardView(n: NameCard, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.md)
    Box(
        modifier
            .clip(shape)
            .background(if (n.done) Brush.verticalGradient(listOf(c.cream2, c.cream)) else Brush.verticalGradient(listOf(c.surface, c.surface)))
            .border(1.dp, if (n.done) Palette.Gold64 else c.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = n.done },
    ) {
        Text(n.num, style = cssText(14.sp, 400, 1.75f), color = c.muted, modifier = Modifier.padding(start = 10.dp, top = 8.dp))
        if (n.done) {
            Text(
                "✓", style = cssText(16.sp, 600, 1.75f), color = Palette.Gold40,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 6.dp),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                n.ar,
                style = cssText(28.sp, 400, 2f, FontArabic).copy(textDirection = TextDirection.Rtl),
                color = c.gT2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Text(n.tr, style = cssText(16.sp, 600, 1.75f), color = c.gT, textAlign = TextAlign.Center)
            Text(
                n.mean,
                style = cssText(14.sp, 500, 1.6f), color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
