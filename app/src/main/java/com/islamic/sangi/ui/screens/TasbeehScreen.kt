package com.islamic.sangi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.islamic.sangi.R
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.Rosary
import com.islamic.sangi.logic.TasbeehKeys
import com.islamic.sangi.logic.TasbeehUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import com.islamic.sangi.ui.theme.Palette

/** What the page does: counting, undo, the settings sheet (dhikr, goal, vibration, volume keys) and Reset. */
class TasbeehActions(
    val onNavigate: (route: String) -> Unit = {},
    /** One count more. Returns true when the daily goal was just reached (then the toast shows). */
    val onCount: () -> Boolean = { false },
    val onDhikr: (Int) -> Unit = {},
    val onGoal: (Int) -> Unit = {},
    val onReset: () -> Unit = {},
    /** One count back (a wrong tap). */
    val onUndo: () -> Unit = {},
    /** The page was opened or came back to the front (the day may have changed meanwhile). */
    val onShow: () -> Unit = {},
    val onVibrate: (Boolean) -> Unit = {},
    val onVolume: (Boolean) -> Unit = {},
)

/**
 * The Tasbeeh page: the green hero (settings cog, dhikr name between two arrows, the 33-bead ring with the
 * count inside, the gold TAP button, a message), the "Today's Progress" card and the settings bottom sheet.
 * The bead shadows are approximated (a soft dark disc under each bead) and the TAP button has no inner highlight.
 */
@Composable
fun TasbeehScreen(state: TasbeehUiState, actions: TasbeehActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    val goalDone = stringResource(R.string.ts_goal_done)
    var sheet by rememberSaveable { mutableStateOf(false) }
    // a long dhikr must not be cut by the screen timeout: the screen stays on while this page is shown
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { actions.onShow() }
    val count = { if (actions.onCount()) toast.show(goalDone) }
    // the volume buttons count while the setting is on, the page is shown and the settings sheet is closed
    val latestCount by rememberUpdatedState(count)
    DisposableEffect(state.volume, sheet) {
        if (state.volume && !sheet) TasbeehKeys.onVolumeKey = { latestCount() }
        onDispose { TasbeehKeys.onVolumeKey = null }
    }

    // the bead just counted pops (0.28 s) and the TAP button ripples (0.4 s); idle = 1f. Not replayed when the page is reopened.
    var seen by remember { mutableIntStateOf(state.tick) }
    val pop = remember { Animatable(1f) }
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(state.tick) {
        if (state.tick != seen) {
            seen = state.tick
            coroutineScope {
                launch { pop.snapTo(0f); pop.animateTo(1f, tween(280, easing = LinearEasing)) }
                launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(400, easing = EaseOut)) }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        // while the settings sheet is open, TalkBack only sees the sheet
        Column(Modifier.fillMaxSize().then(if (sheet) Modifier.clearAndSetSemantics { } else Modifier)) {
            AppHeader(
                title = stringResource(R.string.title_tasbeeh),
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
                        // first child margin-top 8; bottom = #tasbeeh padding 4 + main 8
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
                ) {
                    Hero(
                        state, pop = { pop.value }, ripple = { ripple.value },
                        onCount = count, onUndo = actions.onUndo, onDhikr = actions.onDhikr, onGear = { sheet = true },
                    )
                    ProgressCard(state)
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        if (sheet) SettingsSheet(state, actions, onClose = { sheet = false })
        ToastHost(toast)
    }
}

/** The green card: padding 14 / 16 / 16, 1 dp gold border, large corners, 115 degree gradient, 1 dp dark outline. */
@Composable
private fun Hero(
    state: TasbeehUiState,
    pop: () -> Float,
    ripple: () -> Float,
    onCount: () -> Unit,
    onUndo: () -> Unit,
    onDhikr: (Int) -> Unit,
    onGear: () -> Unit,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    val screenW = LocalConfiguration.current.screenWidthDp
    val ringSize = minOf(screenW * 0.66f, 252f).dp // 66% of the screen width, at most 252 dp
    val messages = listOf(R.string.ts_msg_begin, R.string.ts_msg_going, R.string.ts_goal_done)
    val dhikrNames = stringArrayResource(R.array.ts_dhikr)
    val dhikrArabic = stringArrayResource(R.array.ts_dhikr_ar)
    val dhikrMeaning = stringArrayResource(R.array.ts_dhikr_mean)
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val e = 1.dp.toPx()
                drawRoundRect(c.gLo, Offset(-e, -e), Size(size.width + 2 * e, size.height + 2 * e), CornerRadius(Radius.xl.toPx() + e))
            }
            .clip(shape)
            .background(cssLinearGradient(115f, listOf(c.gHi, Palette.Green31, Palette.Green22), listOf(0f, 0.45f, 1f)), shape)
            .border(1.dp, Palette.Gold62A40, shape),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The dhikr name with an arrow on each side. It is also the dhikr switch: a tap on the left half = the dhikr before,
            // on the right half = the next one (the arrows point outwards, like back / forward). 48dp high; the ring's top margin is
            // 30 - 19 so everything below stays where it was. TalkBack gets one button (next) with "previous" as a custom action.
            val nextCd = stringResource(R.string.ts_dhikr_next_cd)
            val prevCd = stringResource(R.string.ts_dhikr_prev_cd)
            val last = Rosary.DHIKR_COUNT - 1
            val goPrev = { onDhikr(if (state.dhikr <= 0) last else state.dhikr - 1) }
            val goNext = { onDhikr(if (state.dhikr >= last) 0 else state.dhikr + 1) }
            val latestPrev by rememberUpdatedState(goPrev)
            val latestNext by rememberUpdatedState(goNext)
            Row(
                Modifier
                    .padding(start = 40.dp, end = 40.dp, top = 2.dp)
                    .heightIn(min = 48.dp)
                    .pointerInput(Unit) { detectTapGestures { p -> if (p.x < size.width / 2f) latestPrev() else latestNext() } }
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        onClick(label = nextCd) { goNext(); true }
                        customActions = listOf(CustomAccessibilityAction(prevCd) { goPrev(); true })
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                DhikrArrow(mirrored = true)
                Text(
                    dhikrNames[state.dhikr.coerceIn(0, dhikrNames.lastIndex)],
                    style = cssText(22.sp, 400, 1.3f), color = c.white, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                DhikrArrow(mirrored = false)
            }
            // the chosen dhikr in Arabic and what it means (full width: the row above only holds the arrows and the name)
            val di = state.dhikr.coerceIn(0, dhikrNames.lastIndex)
            Text(
                dhikrArabic[di],
                style = cssText(26.sp, 400, 1.6f, FontArabic).copy(textDirection = TextDirection.Rtl),
                color = c.goldSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Text(
                dhikrMeaning[di],
                style = cssText(14.sp, 400, 1.4f), color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )
            // the ring: a tap anywhere on it counts
            val latestCount by rememberUpdatedState(onCount) // the tap handler is not restarted when the lambda is rebuilt
            Box(
                Modifier
                    .padding(top = 14.dp)
                    .size(ringSize)
                    // no semantics here: the TAP button below is the one TalkBack button for counting (two with the same name were read twice)
                    .pointerInput(Unit) { detectTapGestures { latestCount() } },
                contentAlignment = Alignment.Center,
            ) {
                val tassel = c.plGold
                val lit = state.lit
                Canvas(Modifier.fillMaxSize()) { drawRosary(lit, lit - 1, popScale(pop()), tassel) } // pop() is read here: a frame redraws the ring, it does not recompose the page
                Face(state, ringSize.value, screenW)
            }
            // TAP stays centred; the undo button sits at the right end of the same row
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TapButton(ripple, onCount)
                UndoButton(enabled = state.cur > 0, onClick = onUndo, modifier = Modifier.align(Alignment.CenterEnd).padding(top = 14.dp))
            }
            Text(
                stringResource(messages[state.message]),
                style = cssText(16.sp, 400, 1.4f), color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        // settings button: top right corner, a 36 dp circle with a thin light border
        val gearCd = stringResource(R.string.ts_settings_cd)
        // 48dp tap target (Material minimum) around the 36dp button; 6dp less margin keeps the drawn circle where it was
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
                .size(48.dp)
                .clip(CircleShape)
                .semantics { contentDescription = gearCd }
                .clickable(role = Role.Button, onClick = onGear),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Palette.WhiteA8).border(1.dp, Palette.WhiteA22, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.TsGear, null, Modifier.size(20.dp), tint = c.goldSoft)
            }
        }
    }
}

/** Takes one count back (a wrong tap). 48dp, a dim ring like the gear; greyed out at 0. */
@Composable
private fun UndoButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = AppTheme.colors
    val cd = stringResource(R.string.ts_undo_cd)
    Box(
        modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(Palette.WhiteA8)
            .border(1.dp, Palette.WhiteA22, CircleShape)
            .semantics { contentDescription = cd }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("\u2212", style = cssText(26.sp, 400, 1f), color = c.goldSoft) // minus sign
    }
}

/** The dhikr arrow: 20 x 10 dp, soft gold stroke; the left one is the right one mirrored. */
@Composable
private fun DhikrArrow(mirrored: Boolean) {
    val color = AppTheme.colors.goldSoft
    val path = remember { PathParser().parsePathString("M2 5h17M14.2 1.4 19 5l-4.8 3.6M5.2 2 8 5 5.2 8").toPath() }
    Canvas(Modifier.size(width = 20.dp, height = 10.dp)) {
        val k = minOf(size.width / 22f, size.height / 10f)
        withTransform({
            if (mirrored) scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f))
            translate((size.width - 22f * k) / 2f, (size.height - 10f * k) / 2f)
            scale(k, k, Offset.Zero)
        }) {
            drawPath(path, color, style = Stroke(1.4f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

/** The middle of the ring: the app mark (10% of the ring), the count (size by length) and the word "taps". */
@Composable
private fun Face(state: TasbeehUiState, ring: Float, screenW: Int) {
    val c = AppTheme.colors
    val onePercent = screenW / 100f
    val size = when {
        state.countLength >= 6 -> (8.5f * onePercent).coerceIn(28f, 34f) // 6 or more characters
        state.countLength >= 4 -> (11f * onePercent).coerceIn(36f, 44f) // 4 or 5 characters
        else -> (14f * onePercent).coerceIn(44f, 56f)
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Icon(AppIcons.Brand, null, Modifier.size((ring * 0.1f).dp), tint = c.goldSoft)
        Text(
            state.countText, style = cssText(size.sp, 400, 1.1f), color = c.white, maxLines = 1,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, // TalkBack reads the new count after each tap
        )
        Text(stringResource(R.string.ts_taps), style = cssText(14.sp, 500, 1.3f), color = Color.White.copy(alpha = 0.75f))
    }
}

/**
 * The TAP button: an 84 dp gold circle (radial gradient), a 5 dp light ring around it (grows to 18 dp and fades on a tap),
 * soft shadow, press scale .94 (0.12 s). [ripple] is 1f when idle.
 */
@Composable
private fun TapButton(ripple: () -> Float, onClick: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "tsTapScale")
    val tapCd = stringResource(R.string.ts_tap_cd)
    Box(
        Modifier
            .padding(top = 14.dp)
            .size(84.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(8.dp, CircleShape, clip = false, ambientColor = Palette.Green8, spotColor = Palette.Green8)
            .drawBehind {
                val r = ripple()
                val running = r < 1f
                val spread = if (running) 5f + 13f * r else 5f
                val alpha = if (running) 0.35f * (1f - r) else 0.16f
                drawCircle(Color.White.copy(alpha = alpha), size.width / 2f + spread.dp.toPx())
                drawCircle(
                    Brush.radialGradient(
                        0f to c.plGoldHi, 0.55f to c.gold, 1f to c.plGoldLo,
                        center = Offset(size.width * 0.36f, size.height * 0.28f),
                        radius = hypot(size.width * 0.64f, size.height * 0.72f), // farthest-corner
                    ),
                )
            }
            .clip(CircleShape)
            .semantics { contentDescription = tapCd }
            .clickable(interactionSource = src, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.ts_tap), style = cssText(18.sp, 600, 1f), color = c.gInk)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// The bead ring (drawn on a 300 x 300 unit square that is scaled to the ring size)
// ---------------------------------------------------------------------------------------------------------------

private val PearlStops = arrayOf(0f to Palette.White, 0.55f to Palette.Gold87_a, 1f to Palette.Gold67)
private val GoldStops = arrayOf(0f to Palette.Gold87, 0.5f to Palette.Gold62, 1f to Palette.Gold37)
private val ImamStops = arrayOf(0f to Palette.Green39, 0.55f to Palette.Green20, 1f to Palette.Green9)
private val BeadInk = Palette.Green9

/** Radial gradient of a bead: (fx, fy) is the light spot as a fraction of the bead's box, the radius is .85 of its width. */
private fun beadBrush(stops: Array<Pair<Float, Color>>, cx: Float, cy: Float, r: Float, fx: Float, fy: Float): Brush =
    Brush.radialGradient(*stops, center = Offset(cx - r + fx * 2f * r, cy - r + fy * 2f * r), radius = 1.7f * r)

/** Bead centres in the 300-unit ring space, and the brushes that never change (built once, not on every frame). */
private object RosaryParts {
    private val step = (2.0 * PI / 34.0).toFloat()
    val xs = FloatArray(Rosary.BEADS) { 150f + 120f * sin((it + 1) * step) }
    val ys = FloatArray(Rosary.BEADS) { 150f - 120f * cos((it + 1) * step) }
    val gold: List<Brush> by lazy { List(Rosary.BEADS) { beadBrush(GoldStops, xs[it], ys[it], 9.7f, 0.35f, 0.3f) } }
    val pearl: List<Brush> by lazy { List(Rosary.BEADS) { beadBrush(PearlStops, xs[it], ys[it], 9.7f, 0.36f, 0.3f) } }
    private val shadowColor = Palette.Green8.copy(alpha = 0.4f)
    private fun soft(cx: Float, cy: Float, r: Float): Brush =
        Brush.radialGradient(0f to shadowColor, r / (r + 5f) to shadowColor, 1f to shadowColor.copy(alpha = 0f), center = Offset(cx, cy + 4f), radius = r + 5f)
    val shadows: List<Brush> by lazy { List(Rosary.BEADS) { soft(xs[it], ys[it], 9.7f) } }
    val imamShadow: Brush by lazy { soft(150f, 30f, 13.5f) }
    val tasselKnob: Brush by lazy { beadBrush(GoldStops, 150f, 9f, 3.2f, 0.35f, 0.3f) }
    val imam: Brush by lazy { beadBrush(ImamStops, 150f, 30f, 13.5f, 0.36f, 0.3f) }
}

/** Bead pop: scale 1 -> 1.45 at half time -> 1 (ease-out in each half). [p] is 0..1, 1f = idle. */
private fun popScale(p: Float): Float =
    if (p >= 1f) 1f else if (p < 0.5f) 1f + 0.45f * EaseOut.transform(p * 2f) else 1f + 0.45f * (1f - EaseOut.transform((p - 0.5f) * 2f))

/**
 * The 33 beads on a circle (r 120 around 150,150) at slots 1..33 of 34 (slot 0 is the imam bead at the top), the first
 * [lit] gold and the rest pearl; the bead at [popIndex] is scaled by [popScale]; then the tassel and the imam bead.
 */
private fun DrawScope.drawRosary(lit: Int, popIndex: Int, popScale: Float, tassel: Color) {
    val k = size.width / 300f
    withTransform({ scale(k, k, Offset.Zero) }) {
        val xs = RosaryParts.xs
        val ys = RosaryParts.ys

        // string
        drawCircle(BeadInk.copy(alpha = 0.55f), 120f, Offset(150f, 150f), style = Stroke(1.6f))

        // shadow approximation: a soft dark disc, 4 units lower, under every bead
        for (i in 0 until Rosary.BEADS) drawCircle(RosaryParts.shadows[i], 9.7f + 5f, Offset(xs[i], ys[i] + 4f))
        drawCircle(RosaryParts.imamShadow, 13.5f + 5f, Offset(150f, 30f + 4f))

        // beads
        for (i in 0 until Rosary.BEADS) {
            val x = xs[i]
            val y = ys[i]
            val brush = if (i < lit) RosaryParts.gold[i] else RosaryParts.pearl[i]
            val s = if (i == popIndex) popScale else 1f
            withTransform({ scale(s, s, Offset(x, y)) }) {
                drawCircle(brush, 9.7f, Offset(x, y))
                drawCircle(BeadInk.copy(alpha = 0.35f), 9.7f, Offset(x, y), style = Stroke(0.7f))
            }
            // highlight: a small ellipse up and left of the bead centre, rotated -35 degrees
            val hx = x - 3f
            val hy = y - 3.6f
            withTransform({ rotate(-35f, Offset(hx, hy)) }) {
                drawOval(Color.White.copy(alpha = 0.55f), Offset(hx - 3.6f, hy - 2.2f), Size(7.2f, 4.4f))
            }
        }

        // tassel: thin pale-gold strokes with round caps
        val tasselStroke = Stroke(1.5f, cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(150f, 18f); lineTo(150f, 9f) }, tassel, style = tasselStroke)
        val ends = listOf(141f to 145.5f, 144f to 147f, 147f to 148.5f, 150f to 150f, 153f to 151.5f, 156f to 153f, 159f to 154.5f)
        for ((endX, ctrlX) in ends) {
            drawPath(Path().apply { moveTo(150f, 9f); quadraticBezierTo(ctrlX, 0f, endX, -15f) }, tassel, style = tasselStroke)
        }
        drawCircle(RosaryParts.tasselKnob, 3.2f, Offset(150f, 9f))

        // imam bead at (150, 30): r 13.5, two gold bands, highlight
        drawCircle(RosaryParts.imam, 13.5f, Offset(150f, 30f))
        drawCircle(BeadInk.copy(alpha = 0.5f), 13.5f, Offset(150f, 30f), style = Stroke(1f))
        withTransform({ rotate(-35f, Offset(145.5f, 25f)) }) {
            drawOval(Color.White.copy(alpha = 0.35f), Offset(140.5f, 22f), Size(10f, 6f))
        }
        val band = Palette.Gold62.copy(alpha = 0.85f)
        drawLine(band, Offset(137f, 26.8f), Offset(163f, 26.8f), strokeWidth = 1.3f)
        drawLine(band, Offset(137f, 33.2f), Offset(163f, 33.2f), strokeWidth = 1.3f)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Today's Progress card
// ---------------------------------------------------------------------------------------------------------------

/** The "Today's progress" card: padding 12 / 14 / 14, 1 dp border and outline, surface colour. */
@Composable
private fun ProgressCard(state: TasbeehUiState) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val frac by animateFloatAsState(state.pct / 100f, tween(300, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)), label = "tsFill")
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .drawBehind {
                val e = 1.dp.toPx()
                drawRoundRect(c.line, Offset(-e, -e), Size(size.width + 2 * e, size.height + 2 * e), CornerRadius(Radius.lg.toPx() + e))
            }
            .clip(shape)
            .background(c.surface, shape)
            .border(1.dp, c.line, shape)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(stringResource(R.string.ts_progress), style = cssText(16.sp, 600, 1.65f), color = c.ink)
            Text(state.progText, style = cssText(18.sp, 600, 1.65f), color = c.gDk)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(state.pct / 100f, 0f..1f) }
                    .clip(CircleShape)
                    .background(c.mint),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(frac)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(c.gHi, c.g))),
                )
            }
            Text(
                state.pctText,
                style = cssText(14.sp, 400, 1.65f), color = c.muted, textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 36.dp),
            )
        }
        // footer of the card: a dashed line on top
        Row(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .drawBehind {
                    val d = 3.dp.toPx()
                    drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(d, d)))
                }
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(AppIcons.TsTarget, null, Modifier.size(20.dp), tint = c.gT)
                Text(stringResource(R.string.ts_goal_row), style = cssText(16.sp, 400, 1.65f), color = c.muted)
            }
            val goalLabel = stringResource(R.string.ts_goal_label)
            Text(
                buildAnnotatedString {
                    append("$goalLabel ")
                    withStyle(SpanStyle(color = c.gDk, fontWeight = FontWeight.SemiBold)) { append(state.goalText) }
                },
                style = cssText(16.sp, 400, 1.65f), color = c.muted,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Settings bottom sheet
// ---------------------------------------------------------------------------------------------------------------

/**
 * Full-screen dark scrim with the card at the bottom (at most 430 dp wide, padding 10 / 18 / 18, rounded top corners):
 * grab bar, title, Dhikr chips, Daily Goal chips, "Reset Count" (first tap arms it for 3 s) and "Done".
 * Back closes the sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(state: TasbeehUiState, actions: TasbeehActions, onClose: () -> Unit) {
    val c = AppTheme.colors
    var arm by remember { mutableStateOf(false) }
    LaunchedEffect(arm) { if (arm) { delay(3000); arm = false } }
    val close = { arm = false; onClose() }
    BackHandler(onBack = close)
    val dhikrNames = stringArrayResource(R.array.ts_dhikr)
    val sheetTitle = stringResource(R.string.ts_sheet_title)

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Green7A55)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .semantics { paneTitle = sheetTitle }
                .clip(RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl))
                .background(c.surface)
                // taps on the card must not reach the scrim
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(c.line))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.ts_sheet_title), style = cssText(22.sp, 600, 1.65f), color = c.ink)
            OptTitle(stringResource(R.string.ts_dhikr_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dhikrNames.forEachIndexed { i, name -> Chip(name, i == state.dhikr) { actions.onDhikr(i) } }
            }
            OptTitle(stringResource(R.string.ts_goal_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Rosary.GOALS.forEach { g -> Chip(Bn.digits(g), g == state.goal) { actions.onGoal(g) } }
            }
            OptTitle(stringResource(R.string.ts_vibrate_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.ts_on), state.vibrate) { actions.onVibrate(true) }
                Chip(stringResource(R.string.ts_off), !state.vibrate) { actions.onVibrate(false) }
            }
            OptTitle(stringResource(R.string.ts_volume_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.ts_on), state.volume) { actions.onVolume(true) }
                Chip(stringResource(R.string.ts_off), !state.volume) { actions.onVolume(false) }
            }
            // Reset (18 dp above) and Done (10 dp above)
            Spacer(Modifier.height(18.dp))
            val resetColor = if (arm) Palette.Red46 else c.ink
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .border(1.dp, if (arm) Palette.Red58_a else c.line, CircleShape)
                    .clickable(role = Role.Button) {
                        if (!arm) {
                            arm = true
                        } else {
                            actions.onReset()
                            close()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (arm) R.string.ts_reset_confirm else R.string.ts_reset),
                    style = cssText(16.sp, 400, 1.65f), color = resetColor,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(cssLinearGradient(100f, listOf(Palette.Green25, Palette.Green19)))
                    .clickable(role = Role.Button, onClick = close),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.ts_done), style = cssText(16.sp, 600, 1.65f), color = c.white)
            }
        }
    }
}

/** Title of an option group: 14 sp, muted, 14 dp above and 8 dp below. */
@Composable
private fun OptTitle(text: String) {
    Text(text, style = cssText(14.sp, 400, 1.65f), color = AppTheme.colors.muted, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
}

/** An option chip: at least 48 dp high (tap minimum), padding 8 / 14, 1 dp border; the chosen one has the green fill and white text. */
@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (on) c.g else c.mint, shape)
            .border(1.dp, if (on) c.g else c.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 400, 1.65f), color = if (on) c.white else c.ink)
    }
}
