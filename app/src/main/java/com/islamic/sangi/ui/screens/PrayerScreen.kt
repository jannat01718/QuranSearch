package com.islamic.sangi.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.PrayerUiState
import com.islamic.sangi.logic.PtCol
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssEllipseGlow
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

class PrayerActions(
    val onNavigate: (route: String) -> Unit = {},
    val onIqama: (key: String) -> Unit = {},
)

private val GoldRule = Palette.Gold62_a   // .pp-next border-bottom
private val GoldLabel = Palette.Gold74  // .pp-lab
private val NextBlue = Palette.Gold63_a   // .pt-next .pt-time gradient end

private val DrawableOf = mapOf(
    "fajr" to R.drawable.ic_pt_fajr, "dhuhr" to R.drawable.ic_pt_dhuhr, "asr" to R.drawable.ic_pt_asr,
    "maghrib" to R.drawable.ic_pt_maghrib, "isha" to R.drawable.ic_pt_isha,
)

/** Section #prayer of the HTML. */
@Composable
fun PrayerScreen(state: PrayerUiState, actions: PrayerActions) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxSize().background(c.pale)) {
        AppHeader(
            title = stringResource(R.string.title_prayer),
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
                    // main padding-top 0 + card margin-top 8; bottom = list margin 12 + section padding 12 + main padding 8
                    .padding(top = 8.dp, bottom = 32.dp),
            ) {
                UnifiedCard(state, Modifier.padding(horizontal = 8.dp))
                // card margin-bottom 14 (collapses with p margin-top 4)
                Text(
                    state.note,
                    style = cssText(16.sp, 400, 1.6f),
                    color = c.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 14.dp),
                )
                // p margin-bottom 16 (1em) collapses with .list margin-top 12
                Spacer(Modifier.height(16.dp))
                QuickList(state, actions)
                Text(
                    stringResource(R.string.pp_iqama_title),
                    style = cssText(16.sp, 500, 1.65f),
                    color = c.muted,
                    modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 12.dp),
                )
                IqamaList(state, actions)
            }
        }
        BottomBar(selected = "prayer") { tab: BottomTab -> actions.onNavigate(tab.route) }
    }
}

/* ---------------- .pp-unified card ---------------- */
@Composable
private fun UnifiedCard(s: PrayerUiState, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val shadowColor = Palette.Green20A18 // rgba(2,100,28,.18)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
            .background(cssLinearGradient(160f, listOf(c.cream, c.tint)), shape)
            .border(1.dp, c.gold, shape)
            .clip(shape)
            .padding(1.dp),
    ) {
        NextBlock(s)
        Text(
            s.hijriLine,
            style = cssText(14.sp, 400, 1.6f),
            color = c.ink2,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp),
        )
        TimesRow(s.cols)
    }
}

/* ---------------- .pp-next: green block ---------------- */
@Composable
private fun NextBlock(s: PrayerUiState) {
    val density = LocalDensity.current
    Column {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .drawBehind { paintNextBackground(this) },
        ) {
            val padX = maxWidth * 0.04f
            val contentW = maxWidth - padX * 2
            val cqw = contentW.value / 100f
            val nameSize = (10.5f * cqw).coerceIn(26f, 40f)
            val leftSize = (8.2f * cqw).coerceIn(22f, 32f)
            val textShadow = Shadow(Palette.BlackA28, Offset(0f, with(density) { 2.dp.toPx() }), with(density) { 6.dp.toPx() })
            val progress by animateFloatAsState(s.progress, tween(900, easing = LinearEasing), label = "pBar")

            PpGrid(
                colGap = contentW * 0.04f,
                rowGap = 5.dp,
                modifier = Modifier.padding(start = padX, end = padX, top = 20.dp, bottom = 18.dp),
            ) {
                Text(stringResource(R.string.next_prayer), style = cssText(14.sp, 600, 1.3f), color = GoldLabel, textAlign = TextAlign.Center)
                Text(
                    s.nextLeft,
                    style = cssText(leftSize.sp, 700, 1.2f).copy(shadow = textShadow, fontFeatureSettings = "tnum"),
                    color = Color.White, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                )
                Text(
                    s.nextName,
                    style = cssText(nameSize.sp, 700, 1.2f).copy(shadow = textShadow),
                    color = Color.White, textAlign = TextAlign.Center,
                )
                Box(Modifier.height(7.dp).clip(CircleShape).background(Palette.WhiteA26)) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Palette.Gold81, Palette.Gold62))),
                    )
                }
                Text(
                    if (s.hasNext) s.nextTime else "",
                    style = cssText(14.sp, 500, 1.65f), color = Palette.WhiteA90,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                )
                Text(stringResource(R.string.time_left), style = cssText(14.sp, 600, 1.3f), color = GoldLabel, textAlign = TextAlign.Center)
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(GoldRule))
    }
}

/** Layers of the CSS background (top to bottom in CSS = last to first drawn here) + the center divider. */
private fun paintNextBackground(d: androidx.compose.ui.graphics.drawscope.DrawScope) = with(d) {
    val w = size.width
    val h = size.height
    // linear-gradient(150deg, #12a838 0%, #078a26 45%, #04601a 100%)
    drawRect(
        cssLinearGradient(150f, listOf(Palette.Green36, Palette.Green28, Palette.Green20_a), listOf(0f, 0.45f, 1f)),
    )
    // 48px diamond/square pattern, stroke white @ .06
    val line = Palette.WhiteA6
    val tile = 48.dp.toPx()
    val stroke = Stroke(width = 1.dp.toPx())
    var ty = 0f
    while (ty < h) {
        var tx = 0f
        while (tx < w) {
            val k = tile / 48f
            drawRect(line, Offset(tx + 12f * k, ty + 12f * k), Size(24f * k, 24f * k), style = stroke)
            val p = Path().apply {
                moveTo(tx + 24f * k, ty + 4f * k); lineTo(tx + 44f * k, ty + 24f * k)
                lineTo(tx + 24f * k, ty + 44f * k); lineTo(tx + 4f * k, ty + 24f * k); close()
            }
            drawPath(p, line, style = stroke)
            tx += tile
        }
        ty += tile
    }
    // radial-gradient(90% 80% at 0% 100%, rgba(60,220,90,.22), transparent 60%)
    cssEllipseGlow(0f, h, w * 0.9f, h * 0.8f, Palette.Green55A22, 0.6f)
    // radial-gradient(120% 90% at 100% 0%, rgba(255,226,138,.28), transparent 55%)
    cssEllipseGlow(w, 0f, w * 1.2f, h * 0.9f, Palette.Gold77A28, 0.55f)
    // ::after center divider: left 50%, top/bottom 16%, 1px
    drawRect(
        Brush.verticalGradient(listOf(Palette.Gold67A0, Palette.Gold67A85, Palette.Gold67A0), startY = h * 0.16f, endY = h * 0.84f),
        topLeft = Offset(w * 0.5f, h * 0.16f), size = Size(1.dp.toPx(), h * 0.68f),
    )
}

/** 2 x 3 grid of .pp-next: columns 1fr 1fr, items centered in their cell. Children order = row-major. */
@Composable
private fun PpGrid(colGap: Dp, rowGap: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val w = constraints.maxWidth
        val gap = colGap.roundToPx()
        val colW = (w - gap) / 2
        val inset = 4.dp.roundToPx() // .pp-bar margin: 0 4px
        val ps = measurables.mapIndexed { i, m ->
            if (i == 3) m.measure(Constraints.fixedWidth(colW - 2 * inset)) else m.measure(Constraints(maxWidth = colW))
        }
        val rowH = IntArray(3) { r -> maxOf(ps[r * 2].height, ps[r * 2 + 1].height) }
        val rg = rowGap.roundToPx()
        layout(w, rowH.sum() + rg * 2) {
            var y = 0
            for (r in 0 until 3) {
                for (col in 0..1) {
                    val p = ps[r * 2 + col]
                    val x = col * (colW + gap) + (colW - p.width) / 2
                    p.placeRelative(x, y + (rowH[r] - p.height) / 2)
                }
                y += rowH[r] + rg
            }
        }
    }
}

/* ---------------- .pt-body: five prayer columns ---------------- */
@Composable
private fun TimesRow(cols: List<PtCol>) {
    val c = AppTheme.colors
    val vw = LocalConfiguration.current.screenWidthDp / 100f
    val nameSize = (3.9f * vw).coerceIn(13.5f, 15.5f)
    Row(
        Modifier.fillMaxWidth().padding(start = 3.dp, end = 3.dp, top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cols.forEachIndexed { i, col ->
            val last = i == cols.lastIndex
            Column(
                Modifier
                    .weight(1f)
                    .alpha(if (col.isPast) 0.7f else 1f)
                    .drawBehind {
                        if (!last) drawRect(c.line, Offset(size.width - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height))
                    }
                    .padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    Modifier
                        .size(46.dp)
                        .drawBehind {
                            // approximates filter: drop-shadow(0 0 5px rgba(240,198,78,.75))
                            if (col.isNext) drawCircle(
                                Brush.radialGradient(
                                    0.55f to Palette.Gold62A50, 1f to Palette.Gold62A0,
                                    center = center, radius = size.minDimension / 2f + 5.dp.toPx(),
                                ),
                                radius = size.minDimension / 2f + 5.dp.toPx(),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(DrawableOf.getValue(col.key)), null, Modifier.size(46.dp), contentScale = ContentScale.Fit)
                }
                Text(col.name, style = cssText(nameSize.sp, 600, 1.4f), color = c.gT2, maxLines = 1, softWrap = false)
                val timeShape = RoundedCornerShape(Radius.sm)
                Text(
                    col.time,
                    style = cssText(14.sp, if (col.isNext) 700 else 500, 1.65f),
                    color = if (col.isNext) c.gLo else c.gT2,
                    maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(timeShape)
                        .background(if (col.isNext) Brush.verticalGradient(listOf(c.goldSoft, NextBlue)) else Brush.verticalGradient(listOf(c.tint2, c.tint2)))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/* ---------------- .list.pp-quick ---------------- */
@Composable
private fun ListBox(content: @Composable () -> Unit) {
    val c = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surface)
            .drawBehind { // border: 1px 0 -> top and bottom only
                drawRect(c.line, Offset.Zero, Size(size.width, 1.dp.toPx()))
                drawRect(c.line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            }
            .padding(vertical = 1.dp),
    ) { content() }
}

@Composable
private fun QuickList(s: PrayerUiState, a: PrayerActions) {
    ListBox {
        QuickRow(AppIcons.RowPin, stringResource(R.string.pp_location), s.location, last = false) { a.onNavigate("settings") }
        QuickRow(AppIcons.RowClock, stringResource(R.string.pp_method), s.method, last = false) { a.onNavigate("settings") }
        QuickRow(AppIcons.RowSpeaker, stringResource(R.string.pp_adhan), s.adhan, last = true) { a.onNavigate("adhan") }
    }
}

/** `.item.pp-link`: 40px mint icon tile, label, value pushed right, chevron. min-height 68, padding 12 16. */
@Composable
private fun QuickRow(icon: ImageVector, label: String, value: String, last: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick, interactionSource = remember { MutableInteractionSource() }, indication = null)
            .heightIn(min = 68.dp)
            .hairline(!last)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.sm)).background(c.mint), Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = c.gT)
        }
        Text(label, style = cssText(18.sp, 500, 1.3f), color = c.ink, modifier = Modifier.weight(1f))
        Text(value, style = cssText(18.sp, 400, 1.65f), color = c.muted, maxLines = 1, softWrap = false)
        Icon(AppIcons.RowChevron, null, Modifier.size(21.dp), tint = c.gT)
    }
}

/* ---------------- .list.pp-iqama ---------------- */
@Composable
private fun IqamaList(s: PrayerUiState, a: PrayerActions) {
    val c = AppTheme.colors
    ListBox {
        s.iqama.forEachIndexed { i, row ->
            val src = remember { MutableInteractionSource() }
            val pressed by src.collectIsPressedAsState()
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (pressed) Palette.Green30A7 else Color.Transparent) // rgba(31,122,74,.07)
                    .clickable(role = Role.Button, interactionSource = src, indication = null) { a.onIqama(row.key) }
                    .heightIn(min = 68.dp)
                    .hairline(i != s.iqama.lastIndex)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(row.name, style = cssText(18.sp, 500, 1.3f), color = c.ink, modifier = Modifier.weight(1f))
                Text(row.value, style = cssText(18.sp, 400, 1.65f), color = c.muted, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** `border-bottom: .25px solid var(--rule)` renders as one device pixel in the browser. */
@Composable
private fun Modifier.hairline(show: Boolean): Modifier {
    val rule = AppTheme.colors.rule
    return if (!show) this else this.drawBehind {
        drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f))
    }
}
