package com.islamic.sangi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.DuaReaderUi
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.cssEllipseGlow
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/** What the page does (HTML `#duaread [data-nav]` and `#duaBm`). */
class DuaReadActions(
    val onNavigate: (route: String) -> Unit = {},
    val onBack: () -> Unit = {},
    val onStep: (delta: Int) -> Unit = {},
    /** HTML bmToggle: returns true if the dua is saved now. */
    val onBookmark: () -> Boolean = { false },
)

/**
 * Section #duaread of the HTML: the green reader card (same look as the Surah card: radius 22, gold border, star pattern, gold
 * glow) with title, "category · n / total", source and the bookmark button; the prev / back / next pills; the cream parts card
 * (4px gold top line, 1.5px gold border, radius 22, full width like `.list { margin: 12px -8px }`); the pills again.
 * CSS numbers come from the stylesheet, not measured.
 */
@Composable
fun DuaReadScreen(d: DuaReaderUi, actions: DuaReadActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    val savedMsg = stringResource(R.string.du_bm_saved)
    val removedMsg = stringResource(R.string.du_bm_removed)
    val scroll = rememberScrollState()
    // HTML prev / next: window.scrollTo top
    LaunchedEffect(d.id) { scroll.scrollTo(0) }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_duaread),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to c.rowLine, 0.42f to c.page, 1f to c.rowLine))
                        .verticalScroll(scroll)
                        .padding(top = 8.dp, bottom = 32.dp), // pills margin 12 + section 12 + main 8
                ) {
                    DuaCard(d, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)) {
                        toast.show(if (actions.onBookmark()) savedMsg else removedMsg)
                    }
                    DuaPills(d, actions)
                    Spacer(Modifier.height(12.dp))
                    PartsCard(d)
                    Spacer(Modifier.height(12.dp))
                    DuaPills(d, actions)
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/** `#duaread > .card.tc`: h3 18 / 600 #ffe27a (default h3 margins 15), two muted lines, the 44 high bookmark button. */
@Composable
private fun DuaCard(d: DuaReaderUi, modifier: Modifier, onBookmark: () -> Unit) {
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
            d.title, style = cssText(18.sp, 600, 1.75f), color = Palette.Gold74, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
        )
        val muted = Palette.WhiteA88
        Text(d.meta, style = cssText(16.sp, 500, 1.6f), color = muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(d.src, style = cssText(16.sp, 500, 1.6f), color = muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        // `#duaBm`: 44 wide (min 44 high), margin 6 auto 0, white; `.on` = --gold-soft and filled
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(44.dp)
                .clickable(role = Role.Button, onClick = onBookmark)
                .semantics { contentDescription = d.title; selected = d.saved },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (d.saved) AppIcons.BookmarkOn else AppIcons.Bookmark, null, Modifier.size(22.dp),
                tint = if (d.saved) c.goldSoft else Color.White,
            )
        }
    }
}

/** `#duaread .pills`: centred, gap 8, 38 high, 14sp; prev / next are hidden at the ends; the middle one goes back. */
@Composable
private fun DuaPills(d: DuaReaderUi, actions: DuaReadActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (d.hasPrev) NavPill(stringResource(R.string.du_prev)) { actions.onStep(-1) }
        NavPill(stringResource(if (d.fromBookmarks) R.string.rd_back_bm else R.string.du_all)) { actions.onBack() }
        if (d.hasNext) NavPill(stringResource(R.string.du_next)) { actions.onStep(1) }
    }
}

/**
 * `#duaParts`: no padding, 1.5px gold border with a 4px top, radius 22, cream -> tint gradient, shadow 0 8 22.
 * `.dua-part`: padding 18 16 20, a 0.25px rule between parts; label 14 / 600 --g-t2 centred; Arabic 24 / 2.1 centred --g-t2
 * (margin 10 0); meaning 18 / 1.9 in --ink with a "অর্থ: " prefix in --g-t2 600.
 */
@Composable
private fun PartsCard(d: DuaReaderUi) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val shadowColor = Palette.Green20A12
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, shape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.cream, c.tint)))
            .border(1.5.dp, c.gold, shape),
    ) {
        Box(Modifier.fillMaxWidth().height(2.5.dp).background(c.gold)) // the 4px top border (1.5 is the common border)
        d.parts.forEachIndexed { i, p ->
            val last = i == d.parts.lastIndex
            val rule = c.rule
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawBehind { if (!last) drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 20.dp),
            ) {
                if (p.lbl != null) {
                    Text(p.lbl, style = cssText(14.sp, 600, 1.75f), color = c.gT2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Text(
                    p.ar,
                    style = cssText(24.sp, 400, 2.1f, FontArabic).copy(textDirection = TextDirection.Rtl),
                    color = c.gT2, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                )
                val meaning = stringResource(R.string.du_meaning)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.gT2, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(meaning) }
                        append(p.bn)
                    },
                    style = cssText(18.sp, 400, 1.9f), color = c.ink,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
