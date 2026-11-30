package com.islamic.sangi.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.islamic.sangi.R
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Fs
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow
import com.islamic.sangi.ui.theme.Palette
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// ======================================================================
// AudioScreen: PART 1 - SCREEN UI (Compose)
// ======================================================================
/*
 * Section #audio of the HTML (CSS "Quran audio page", js/14-quran-audio.js): header, hero picture with its three invisible
 * buttons, "Select Reciter" card, "Surah List" card, the green player bar at the bottom (title, seek bar, previous /
 * play / next / repeat) and the duration of every row. The Home player lives in HomeScreen.
 *
 * The #audio colors are fixed in the CSS (they do not follow the theme), so they are constants here.
 */
private val AqBg = Palette.Lime85
private val AqPaper = Palette.Gold96
private val AqLine = Palette.Lime89
private val AqInk = Palette.Green18
private val AqIcon = Palette.Green23
private val AqCardLine = Palette.Lime88
private val AqCardHi = Palette.Gold96
private val AqCardLo = Palette.Gold92
private val AqLime = Palette.Green62 // CSS --aq-lime

/** CSS --row-h */
private val RowH = 68.dp

/** What the page does. */
class AudioActions(
    val onNavigate: (route: String) -> Unit = {},
    /** Hero button (HTML `tog`). */
    val onToggle: () -> Unit = {},
    val onReciter: (index: Int) -> Unit = {},
    /** [n] = surah 1..114 (HTML rows click). */
    val onRow: (n: Int) -> Unit = {},
    /** "See All" / "Show Less". */
    val onToggleAll: () -> Unit = {},
    /** Address of the mp3 behind the "⋮" button of a row. */
    val fileUrl: (n: Int) -> String? = { null },
    /** Player bar: previous (HTML `nav(-1)`), next, repeat. */
    val onPrev: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onRepeat: () -> Unit = {},
    /** Seek bar released at [fraction] (0..1) of the open file; the length is read when it is applied, never from an old screen. */
    val onSeekFraction: (fraction: Float) -> Unit = {},
    /** Key of the length of surah [n] ("" = no address). */
    val durationKey: (n: Int) -> String = { "" },
    /** A row shows up / leaves the screen: the length is looked up / given up. */
    val onNeedDuration: (n: Int) -> Unit = {},
    val onDropDuration: (key: String) -> Unit = {},
)

@Composable
fun AudioScreen(
    state: AudioState,
    expanded: Boolean,
    progress: StateFlow<AudioProgress>,
    durations: StateFlow<Map<String, String>>,
    actions: AudioActions,
) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_audio),
                onNotifications = { actions.onNavigate("notifications") },
                onSettings = { actions.onNavigate("settings") },
            )
            MainZoom {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(AqBg)
                        .verticalScroll(rememberScrollState())
                        // #audio padding-bottom 14 (body[data-page=audio] main has no padding at all)
                        .padding(bottom = 14.dp),
                ) {
                    Hero(state.playing, actions)
                    Spacer(Modifier.height(5.dp)) // .aq-hero margin-bottom 5
                    ReciterCard(state, actions)
                    Spacer(Modifier.height(12.dp)) // .aq-card margin-bottom 12
                    SurahCard(state, expanded, durations, actions)
                    Spacer(Modifier.height(16.dp)) // .aq-player margin-top 16 (wins over the card's 12, flex does not collapse)
                    PlayerBar(state, progress, durations, actions)
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

// ------------------------------------------------------------------ hero

/**
 * `.aq-hero`: the picture (1024 x 564, full width) with three invisible round buttons laid on it, placed in percent of
 * the picture: bell, gear and the small play button. A button is at least 44 x 44. While playing, the picture's play
 * button is covered by a white disc with a pause sign (`.aq-hplay.on:after`, 7.4% of the width).
 */
@Composable
private fun Hero(playing: Boolean, actions: AudioActions) {
    val c = AppTheme.colors
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        val h = w * (564f / 1024f)
        Image(
            painterResource(R.drawable.aq_hero),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(h),
            contentScale = ContentScale.FillBounds,
        )
        HeroHit(w, h, 0.829f, 0.227f, 0.088f, 0.16f, stringResource(R.string.cd_notifications),
            onClick = { actions.onNavigate("notifications") },
        )
        HeroHit(w, h, 0.928f, 0.227f, 0.088f, 0.16f, stringResource(R.string.cd_settings),
            onClick = { actions.onNavigate("settings") },
        )
        HeroHit(
            w, h, 0.912f, 0.833f, 0.076f, 0.136f,
            stringResource(if (playing) R.string.cd_aq_pause else R.string.cd_aq_play),
            onClick = actions.onToggle,
        ) {
            if (playing) {
                val d = w * 0.074f
                Box(Modifier.size(d).background(c.surface, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Pause, null, Modifier.size(d * 0.46f), tint = Palette.Green20)
                }
            }
        }
    }
}

/** `.aq-hit`: centered on ([cx], [cy]) of the picture, size = [wPct] x [hPct] of it, never smaller than 44. */
@Composable
private fun HeroHit(
    w: Dp, h: Dp, cx: Float, cy: Float, wPct: Float, hPct: Float,
    desc: String,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val bw = (w * wPct).coerceAtLeast(44.dp)
    val bh = (h * hPct).coerceAtLeast(44.dp)
    Box(
        Modifier
            .offset(x = w * cx - bw / 2, y = h * cy - bh / 2)
            .size(bw, bh)
            .clip(CircleShape)
            .semantics {
                contentDescription = desc
                role = Role.Button
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// ------------------------------------------------------------------ cards

/**
 * `.aq-card`: margin 0 12, padding 10 12, radius 8, 1px --aq-card-line border, vertical gradient, and
 * `--shadow-sm` = a 1px --line ring around the border.
 */
@Composable
private fun AqCard(content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .drawBehind {
                val r = 1.dp.toPx()
                drawRoundRect(c.line, Offset(-r, -r), Size(size.width + 2 * r, size.height + 2 * r), CornerRadius(Radius.lg.toPx() + r))
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(AqCardHi, AqCardLo)))
            .border(1.dp, AqCardLine, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        content = content,
    )
}

/** `.aq-card h3`: 22 / 600 --aq-ink, 22px icon in #0b6a37, gap 12. */
@Composable
private fun CardTitle(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = AqIcon)
        Text(text, style = cssText(Fs.s7, 600, 1.65f), color = AqInk)
    }
}

// ------------------------------------------------------------------ select reciter

@Composable
private fun ReciterCard(state: AudioState, actions: AudioActions) {
    val visible = AudioReciters.all.indices.filter { it !in state.hiddenReciters }
    AqCard {
        CardTitle(AppIcons.AqMic, stringResource(R.string.aq_select_reciter))
        // .aq-chips: flex-wrap, gap 8, margin-top 8; every chip is "flex: 1 1 calc(50% - 4px)": two per row, a lone one fills its row
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { i ->
                        ReciterChip(
                            AudioReciters.all[i].name, i == state.reciter, Modifier.weight(1f),
                        ) { actions.onReciter(i) }
                    }
                }
            }
        }
    }
}

/**
 * `.aq-chip`: min-height 44, padding 4 8, radius 8, 16sp / 1.35 centered. Off: 1px --line border on --tint-2.
 * On: green gradient (#14893f to #0a5d2c), white text, glow shadow, and the wave badge before the name (gap 8).
 */
@Composable
private fun ReciterChip(name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val look = if (on) {
        Modifier
            .shadow(4.dp, shape, clip = false, ambientColor = Palette.Green19A30, spotColor = Palette.Green19A30)
            .background(Brush.verticalGradient(listOf(Palette.Green31_a, Palette.Green20)), shape)
            .border(1.dp, Palette.Green20, shape)
    } else {
        Modifier
            .background(c.tint2, shape)
            .border(1.dp, c.line, shape)
    }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .then(look)
            .clip(shape)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (on) Image(AppIcons.AqWave, null, Modifier.size(24.dp))
        Text(
            name,
            style = cssText(Fs.s3, 400, 1.35f),
            color = if (on) c.white else c.gInk,
            textAlign = TextAlign.Center,
        )
    }
}

// ------------------------------------------------------------------ surah list

@Composable
private fun SurahCard(
    state: AudioState,
    expanded: Boolean,
    durations: StateFlow<Map<String, String>>,
    actions: AudioActions,
) {
    val c = AppTheme.colors
    val ctx = LocalContext.current
    AqCard {
        // .aq-lh: title left, "See All" right
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            CardTitle(AppIcons.AqBook, stringResource(R.string.aq_surah_list))
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.Button, onClick = actions.onToggleAll)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(if (expanded) R.string.aq_show_less else R.string.aq_see_all),
                    style = cssText(Fs.s3, 400, 1.65f),
                    color = c.gInk,
                )
                Icon(AppIcons.AqArrow, null, Modifier.size(18.dp), tint = c.gInk)
            }
        }
        SurahRows(state, expanded, durations, actions, Modifier.padding(top = 8.dp)) { n ->
            // HTML: window.open(url, "_blank"): the browser opens the mp3 address
            actions.fileUrl(n)?.let { u ->
                try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                } catch (e: ActivityNotFoundException) {
                    // no app can open it
                }
            }
        }
    }
}

/**
 * `#aqRows`: radius 8, 1px --aq-line border, --aq-paper. Short = exactly 4 rows (68 x 4 + 2 border), cannot be scrolled by hand;
 * long = 5.5 rows (68 x 5.5), scrolls. The surah that is open is brought into view like the HTML `reveal()`:
 * above the window -> it becomes the first row; below it -> short: first row, long: last row; inside -> nothing moves.
 * Closing the long list first goes back to the top (`rows.scrollTop = 0`).
 */
@Composable
private fun SurahRows(
    state: AudioState,
    expanded: Boolean,
    durationsFlow: StateFlow<Map<String, String>>,
    actions: AudioActions,
    modifier: Modifier,
    onOpenFile: (Int) -> Unit,
) {
    val durations by durationsFlow.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(Radius.lg)
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val rowPx = with(density) { RowH.toPx() }
    val outerH = if (expanded) RowH * 5.5f else RowH * 4 + 2.dp
    val viewPx = with(density) { (outerH - 2.dp).toPx() }

    var lastExpanded by remember { mutableStateOf(expanded) }
    LaunchedEffect(state.surah, expanded) {
        if (lastExpanded != expanded) {
            if (!expanded) listState.scrollToItem(0)
            lastExpanded = expanded
        }
        val y = (state.surah - 1) * rowPx
        val top = listState.firstVisibleItemIndex * rowPx + listState.firstVisibleItemScrollOffset
        val target = when {
            y < top -> y
            y + rowPx > top + viewPx -> if (!expanded) y else y + rowPx - viewPx
            else -> top
        }
        if (target != top) {
            val index = (target / rowPx).toInt()
            listState.scrollToItem(index, (target - index * rowPx).roundToInt())
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(outerH)
            .clip(shape)
            .background(AqPaper)
            .border(1.dp, AqLine, shape)
            .padding(1.dp),
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, userScrollEnabled = expanded) {
            items(114, key = { it }) { i ->
                val n = i + 1
                // HTML IntersectionObserver: a row that is on the screen asks for its length, one that leaves gives it up.
                // The key changes with the reciter and when the API answer changes the address (HTML `times()`).
                val key = remember(state.reciter, state.apiRev) { actions.durationKey(n) }
                DisposableEffect(n, key) {
                    if (key.isNotEmpty()) actions.onNeedDuration(n)
                    onDispose { if (key.isNotEmpty()) actions.onDropDuration(key) }
                }
                SurahRow(
                    n = n,
                    name = QuranIndex.names[i],
                    current = n == state.surah,
                    playing = n == state.surah && state.playing,
                    last = n == 114,
                    onPick = { actions.onRow(n) },
                    onOpenFile = { onOpenFile(n) },
                    time = if (key.isEmpty()) "--:--" else durations[key] ?: "--:--",
                )
            }
        }
    }
}

/**
 * `.aq-row`: height 68, padding 0 4 0 12, 1px --aq-line under every row but the last.
 * Pick area (`.aq-pick`): 36 green disc with a 14 white play / pause sign, name (18, 600 when it is the open surah, gap 14),
 * duration box (`.aq-time`: min 49 x 23, radius 6, --tint-2, 18sp --g-t2). Then the 44 x 44 "⋮" button (margin-left 8).
 * [time] is the length found by [AudioDurations] while the row is visible ("--:--" until then).
 */
@Composable
private fun SurahRow(
    n: Int,
    name: String,
    current: Boolean,
    playing: Boolean,
    last: Boolean,
    onPick: () -> Unit,
    onOpenFile: () -> Unit,
    time: String = "--:--",
) {
    val c = AppTheme.colors
    val discShadow = Palette.Green19A30 // rgba(8,90,40,.3)
    val nowPlaying = stringResource(R.string.aq_now_playing)
    Box(
        Modifier
            .fillMaxWidth()
            .height(RowH)
            .drawBehind {
                if (!last) drawRect(AqLine, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 4.dp, bottom = if (last) 0.dp else 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics(mergeDescendants = true) {
                        selected = current
                        if (playing) stateDescription = nowPlaying
                    }
                    .clickable(role = Role.Button, onClick = onPick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .shadow(2.dp, CircleShape, clip = false, ambientColor = discShadow, spotColor = discShadow)
                        .background(Brush.verticalGradient(listOf(Palette.Green31_a, Palette.Green20)), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (playing) AppIcons.Pause else AppIcons.Play, null, Modifier.size(14.dp), tint = c.white)
                }
                Text(
                    name,
                    style = cssText(Fs.s4, if (current) 600 else 400, 1.65f),
                    color = c.gInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 14.dp),
                )
                Box(
                    Modifier
                        .defaultMinSize(minWidth = 49.dp)
                        .height(23.dp)
                        .background(c.tint2, RoundedCornerShape(Radius.sm))
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(time, style = cssText(Fs.s4, 400, 1.0f), color = c.gT2, maxLines = 1)
                }
            }
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(44.dp)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.cd_aq_open_file), onClick = onOpenFile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.AqDots, stringResource(R.string.cd_aq_open_file), Modifier.size(18.dp), tint = c.gInk)
            }
        }
    }
}

// ------------------------------------------------------------------ player bar

/**
 * `.aq-player`: margin 0 12, height 79, border 2 rgba(150,230,160,.85), radius 12, vertical gradient #128540 to #0a5a2b,
 * glow shadow; inside (padding 0 14, gap 10): round music badge (48), 1px divider, the middle part (title, seek bar,
 * times) and the controls (previous, play / pause 44, next, repeat).
 *
 * Position and length come from [progress] (collected here, so only the bar redraws 4 times a second). While the finger is
 * on the seek bar the bar shows the finger's place; the file is moved when the finger is lifted (HTML `dg`, pointerup).
 * When the file has no length yet the length found for the row is shown (HTML `D[dkn(st.n)]`).
 */
@Composable
private fun PlayerBar(
    state: AudioState,
    progress: StateFlow<AudioProgress>,
    durations: StateFlow<Map<String, String>>,
    actions: AudioActions,
) {
    val p by progress.collectAsStateWithLifecycle()
    val known by durations.collectAsStateWithLifecycle()
    var drag by remember { mutableStateOf(-1f) }
    val shape = RoundedCornerShape(12.dp)
    val white = Color.White

    val d = p.durationMs
    val t = if (drag >= 0f && d > 0) (drag * d).toInt() else p.positionMs
    val f = if (d > 0) min(1f, t.toFloat() / d) else 0f
    val title = stringResource(
        when {
            state.bad -> R.string.aq_cant_play
            state.hasSource -> R.string.aq_now_playing
            else -> R.string.aq_selected
        },
    ) + " \u2022 " + QuranIndex.names[state.surah - 1]
    val total = if (d > 0) {
        AudioDurations.fmt(d)
    } else {
        known[actions.durationKey(state.surah)] ?: "--:--"
    }

    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(79.dp)
            .shadow(10.dp, shape, clip = false, ambientColor = Palette.Green67A45, spotColor = Palette.Green17A30)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Palette.Green30, Palette.Green20)))
            .border(2.dp, Palette.Green75A85, shape),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 2.dp), // 2 border + 14 padding
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // .aq-music
            Box(
                Modifier
                    .size(48.dp)
                    .shadow(6.dp, CircleShape, clip = false, ambientColor = Palette.Green73A60, spotColor = Palette.Green73A60)
                    .background(Brush.radialGradient(listOf(Palette.Green36_a, Palette.Green23_a)), CircleShape)
                    .border(2.dp, Palette.Green72, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.AqMusic, null, Modifier.size(26.dp), tint = white)
            }
            // .aq-sep: width 1, margin 14 2
            Box(
                Modifier
                    .padding(horizontal = 2.dp, vertical = 14.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Palette.WhiteA35),
            )
            // .aq-mid
            Column(Modifier.weight(1f)) {
                Text(title, style = cssText(Fs.s4, 400, 1.65f), color = white, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SeekBar(
                    frac = f,
                    enabled = d > 0,
                    desc = stringResource(R.string.cd_aq_seek),
                    onDrag = { drag = it },
                    onDone = { v ->
                        drag = -1f
                        actions.onSeekFraction(v)
                    },
                    onCancel = { drag = -1f },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(AudioDurations.fmt(t), style = cssText(Fs.s3, 400, 1.65f), color = white, maxLines = 1)
                    Text(total, style = cssText(Fs.s3, 400, 1.65f), color = white, maxLines = 1)
                }
            }
            // .aq-ctrl
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BarButton(AppIcons.Prev, stringResource(R.string.cd_aq_prev), white, actions.onPrev)
                PlayButton(state.playing, state.loading, actions.onToggle)
                BarButton(AppIcons.Next, stringResource(R.string.cd_aq_next), white, actions.onNext)
                BarButton(
                    AppIcons.Repeat, stringResource(R.string.cd_aq_repeat),
                    if (state.repeat) AqLime else white, actions.onRepeat,
                    selected = state.repeat,
                )
            }
        }
    }
}

/** `.aq-cb` / `.aq-rp`: 26 x 34, 22 icon. */
@Composable
private fun BarButton(icon: ImageVector, desc: String, tint: Color, onClick: () -> Unit, selected: Boolean? = null) {
    Box(
        Modifier
            .size(26.dp, 34.dp)
            .semantics {
                contentDescription = desc
                if (selected != null) this.selected = selected
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint)
    }
}

/** `.aq-pp`: 44 round button, 2px #e6ffd9 ring, glow; while loading a lime quarter ring turns around it (`.ld:after`). */
@Composable
private fun PlayButton(playing: Boolean, loading: Boolean, onClick: () -> Unit) {
    // the outer box is not clipped, so the turning ring (inset -6) can be drawn outside the button
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .shadow(6.dp, CircleShape, clip = false, ambientColor = Palette.Green83A55, spotColor = Palette.Green83A55)
                .background(Palette.WhiteA6, CircleShape)
                .border(2.dp, Palette.Green93_a, CircleShape)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val desc = stringResource(if (playing) R.string.cd_aq_pause else R.string.cd_aq_play)
            Icon(if (playing) AppIcons.Pause else AppIcons.Play, desc, Modifier.size(22.dp), tint = Color.White)
        }
        if (loading) Spinner()
    }
}

/** inset -6, 3px border, only the top side lime, 0.9 s per turn. */
@Composable
private fun Spinner() {
    val turn = rememberInfiniteTransition(label = "aqSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "aqSpinAngle",
    )
    Canvas(Modifier.requiredSize(56.dp)) {
        val w = 3.dp.toPx()
        rotate(turn.value) {
            drawArc(
                color = AqLime,
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w / 2, w / 2),
                size = Size(size.width - w, size.height - w),
                style = Stroke(w),
            )
        }
    }
}

/**
 * `.aq-bar`: 20 high; 4px track (white 28%) 8px from the top, lime fill, 14px white knob. Touch or drag anywhere on it
 * (Compose widens the touch area to 48 like the CSS `:after inset -12px 0`); [onDone] gets the place where the finger
 * was lifted. Not usable until the length of the file is known ([enabled]).
 */
@Composable
private fun SeekBar(
    frac: Float,
    enabled: Boolean,
    desc: String,
    onDrag: (Float) -> Unit,
    onDone: (Float) -> Unit,
    onCancel: () -> Unit,
) {
    val dragNow by rememberUpdatedState(onDrag)
    val doneNow by rememberUpdatedState(onDone)
    val cancelNow by rememberUpdatedState(onCancel)
    Box(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            .semantics {
                contentDescription = desc
                progressBarRangeInfo = ProgressBarRangeInfo(frac, 0f..1f)
                if (enabled) setProgress { v ->
                    onDone(v.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    var last = (down.position.x / w).coerceIn(0f, 1f)
                    dragNow(last)
                    val finished = drag(down.id) { ch ->
                        last = (ch.position.x / w).coerceIn(0f, 1f)
                        dragNow(last)
                        ch.consume()
                    }
                    if (finished) doneNow(last) else cancelNow()
                }
            }
            .drawBehind {
                val top = 8.dp.toPx()
                val bar = 4.dp.toPx()
                val r = CornerRadius(2.dp.toPx())
                drawRoundRect(Palette.WhiteA28, Offset(0f, top), Size(size.width, bar), r)
                drawRoundRect(AqLime, Offset(0f, top), Size(size.width * frac, bar), r)
                val cx = size.width * frac
                val cy = 10.dp.toPx()
                drawCircle(Palette.BlackA35, 8.dp.toPx(), Offset(cx, cy + 1.dp.toPx())) // knob shadow 0 1 4
                drawCircle(Color.White, 7.dp.toPx(), Offset(cx, cy))
            },
    )
}
