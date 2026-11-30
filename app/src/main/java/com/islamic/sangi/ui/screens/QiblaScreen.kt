package com.islamic.sangi.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.islamic.sangi.R
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.GuideState
import com.islamic.sangi.logic.LocationFinder
import com.islamic.sangi.logic.QiblaUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontUi
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import com.islamic.sangi.ui.theme.cssText
import kotlin.math.cos
import kotlin.math.sin
import com.islamic.sangi.ui.theme.Palette

/** What the page does: location button, calibrate tip, automatic start, and the sensor lifecycle. */
class QiblaActions(
    val onNavigate: (route: String) -> Unit = {},
    val onEnable: () -> Unit = {},
    /** Page opened: take a live location (true = the screen must show the permission dialog now). */
    val onAuto: (hasPermission: Boolean) -> Boolean = { false },
    val onCalibrate: () -> Unit = {},
    /** Called with the id of the display this page is on, just before [onAttach] (decides the rotation correction). */
    val onDisplay: (Int) -> Unit = {},
    val onAttach: () -> Unit = {},
    val onDetach: () -> Unit = {},
)

/**
 * The Qibla page: the green compass card (guide pill, calibrate button, dial, coordinates) and the white direction card
 * (location button, status, accuracy / sensor read-outs). The dial is drawn in a 360x360 unit box.
 */
@Composable
fun QiblaScreen(state: QiblaUiState, actions: QiblaActions) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    // The sensor only runs while this page is on screen (and the app is in front).
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                actions.onDisplay(view.display?.displayId ?: 0)
                actions.onAttach()
            }
            if (e == Lifecycle.Event.ON_PAUSE) actions.onDetach()
        }
        owner.lifecycle.addObserver(observer) // replays ON_RESUME itself when the owner is already resumed
        onDispose {
            owner.lifecycle.removeObserver(observer)
            actions.onDetach()
        }
    }
    // Set when Android will no longer show the permission dialog (denied twice / "don't ask again"): the button then opens Settings.
    var blocked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val activity = context.findActivity()
        blocked = !LocationFinder.hasPermission(context) && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        actions.onEnable() // denied -> the saved (or default) location is used and the note says so
    }
    // The compass starts by itself; the location is taken (or asked for once) as soon as the page opens.
    LaunchedEffect(Unit) {
        if (actions.onAuto(LocationFinder.hasPermission(context))) permission.launch(LocationFinder.PERMISSIONS)
    }
    val onEnableTap = {
        when {
            LocationFinder.hasPermission(context) -> { blocked = false; actions.onEnable() }
            blocked -> {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                actions.onEnable() // still show the saved-location Qibla while the person is away in Settings
            }
            else -> permission.launch(LocationFinder.PERMISSIONS)
        }
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_qibla),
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
                        .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 20.dp),
                ) {
                    CompassCard(state, actions.onCalibrate)
                    DirectionCard(
                        state.button, state.busy, state.status, state.note, state.accuracyMetric, state.accuracy, state.sensor,
                        onEnableTap,
                    )
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** `.qibla-compass-card`: radius 12, 1px gold border (.4), 115deg green gradient, padding 12 14 14. */
@Composable
private fun CompassCard(s: QiblaUiState, onCalibrate: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind { drawRect(cssLinearGradient(115f, listOf(c.gHi, Palette.Green31, Palette.Green22), listOf(0f, 0.45f, 1f))) }
            .border(1.dp, Palette.Gold62A40, shape)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GuidePill(s.guide, s.guideText, Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            CalibrateButton(onCalibrate)
        }
        Spacer(Modifier.height(22.dp)) // shell margin-top 22
        val side = minOf(LocalConfiguration.current.screenWidthDp * 0.72f, 320f).dp
        // The read-out text inside the dial is hidden from TalkBack (it changes every frame), so the description carries it.
        val dialDescription = stringResource(R.string.title_qibla) + ": " + s.guideText + ". " +
            s.headingDeg + " " + s.headingDir + ". " + stringResource(R.string.qb_label_qibla) + " " + s.qiblaValue
        Box(
            Modifier.size(side).clearAndSetSemantics { contentDescription = dialDescription },
            contentAlignment = Alignment.Center,
        ) {
            CompassDial(s.heading, s.bearing, s.aligned, Modifier.size(side))
            CenterReadout(s.headingDeg, s.headingDir, s.qiblaValue, side.value)
        }
        Spacer(Modifier.height(16.dp)) // shell margin-bottom 6 + coords margin-top 10
        val line = Palette.WhiteA16
        Row(
            Modifier
                .fillMaxWidth()
                // dark strip: white text on the mid-green of the gradient is only ~3.7:1 without it
                .background(Palette.BlackA28, RoundedCornerShape(Radius.sm))
                .drawBehind { drawRect(line, Offset.Zero, Size(size.width, 1f)) }
                .padding(top = 10.dp),
        ) {
            Coord(stringResource(R.string.qb_lat), s.lat, Modifier.weight(1f))
            Box(Modifier.size(1.dp, 48.dp).background(line))
            Coord(stringResource(R.string.qb_lon), s.lon, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Coord(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = cssText(14.sp, 400, 1.3f), color = Palette.WhiteA92)
        Text(value, style = cssText(16.sp, 500, 1.5f), color = Color.White, maxLines = 1, softWrap = false)
    }
}

/** `.qibla-guide`: pill, 44 high, padding 0 16, 8px dot; aligned = solid gold with dark green text. */
@Composable
private fun GuidePill(guide: GuideState, guideText: String, modifier: Modifier) {
    val c = AppTheme.colors
    val aligned = guide == GuideState.Aligned
    val dot = when (guide) {
        GuideState.Idle -> Palette.WhiteA55
        GuideState.Live -> c.gold
        GuideState.Aligned -> Palette.Green14
    }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            // dark scrim instead of WhiteA10: white 16 px text on the bright top of the gradient was ~2.7:1
            .background(if (aligned) c.gold else Palette.BlackA35)
            .border(1.dp, if (aligned) c.gold else Palette.WhiteA24, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(guideText, style = cssText(16.sp, 600, 1.3f), color = if (aligned) Palette.Green14 else Color.White)
    }
}

/** `#calibrateQibla`: 44 high pill, padding 0 14 0 12, gold-soft 14 / 600 text, 20px infinity icon. */
@Composable
private fun CalibrateButton(onClick: () -> Unit) {
    val c = AppTheme.colors
    val tint = c.goldSoft
    val infinity = remember {
        PathParser().parsePathString(
            "M12 12C10.2 9.6 8.6 8 6.8 8a4 4 0 0 0 0 8c1.8 0 3.4-1.6 5.2-4s3.4-4 5.2-4a4 4 0 0 1 0 8c-1.8 0-3.4-1.6-5.2-4Z",
        ).toPath()
    }
    Row(
        Modifier
            .heightIn(min = 48.dp) // 48 dp minimum touch target
            .clip(CircleShape)
            .background(Palette.BlackA25)
            .border(1.dp, Palette.WhiteA24, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 12.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(20.dp)) {
            val k = size.width / 24f
            scale(k, pivot = Offset.Zero) { drawPath(infinity, tint, style = Stroke(2f, cap = StrokeCap.Round)) }
        }
        Text(stringResource(R.string.qb_calibrate), style = cssText(14.sp, 600, 1.3f), color = tint)
    }
}

/** `.qibla-center`: heading degrees, direction word and the gold "Qibla" chip, centred over the dial. */
@Composable
private fun CenterReadout(headingDeg: String, headingDir: String, qiblaValue: String, sideDp: Float) {
    val c = AppTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // `font-size: 19cqw; weight 300; letter-spacing -0.04em; Roboto`; sized in dp so the system font scale cannot push it out of the dial
        val degSize = with(LocalDensity.current) { (sideDp * 0.19f).dp.toSp() }
        Text(
            headingDeg,
            style = cssText(degSize, 300, 1f, FontFamily.SansSerif).copy(letterSpacing = (-0.04).em),
            color = Color.White, textAlign = TextAlign.Center,
        )
        Text(headingDir, style = cssText(14.sp, 500, 1.4f), color = Color.White, textAlign = TextAlign.Center)
        Row(
            Modifier
                .padding(top = 8.dp)
                .clip(CircleShape)
                .background(Palette.Gold62A16)
                .border(1.dp, Palette.Gold62A60, CircleShape)
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(stringResource(R.string.qb_label_qibla), style = cssText(14.sp, 600, 1.5f), color = c.goldSoft)
            Text(qiblaValue, style = cssText(14.sp, 700, 1.5f), color = c.goldSoft)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// The dial: SVG viewBox 0 0 360 360, centre (180, 180). All numbers below are SVG units.
// ---------------------------------------------------------------------------------------------------------------------

private const val RIM_R = 132.3f
private const val TRI = 4.05f

// Shapes, brushes and dash effects that never change are built once, not on every frame (the dial repaints ~30x per second).
private val MarkerPath: Path by lazy { Path().apply { moveTo(167.5f, -7f); lineTo(192.5f, -7f); lineTo(180f, 11.5f); close() } }
private val NorthTriPath: Path by lazy { Path().apply { moveTo(170.7f, 48.6f); lineTo(189.3f, 48.6f); lineTo(180f, 32.7f); close() } }
private val PointerDash: PathEffect by lazy { PathEffect.dashPathEffect(floatArrayOf(2f, 4f)) }
private val ShadowBrush: Brush by lazy {
    Brush.radialGradient(0.78f to Palette.BlackA50, 1f to Palette.BlackA0, center = Offset(180f, 186f), radius = 152f)
}
private val FaceBrush: Brush by lazy {
    Brush.radialGradient(0f to Palette.Green29, 1f to Palette.Green16, center = Offset(180f, 158.8f), radius = 164f)
}
private val SheenBrush: Brush by lazy {
    Brush.linearGradient(
        0f to Palette.WhiteA70, 0.4f to Palette.WhiteA0, 1f to Palette.WhiteA16,
        start = Offset(49.4f, 49.4f), end = Offset(310.6f, 310.6f),
    )
}
private val DegreeLabels = listOf(30, 60, 120, 150, 210, 240, 300, 330)

@Composable
private fun CompassDial(heading: Float?, bearing: Float?, aligned: Boolean, modifier: Modifier) {
    val c = AppTheme.colors
    val measurer = rememberTextMeasurer(cacheSize = 16) // 12 dial labels; default cache (8) thrashes every frame
    val density = LocalDensity.current
    val unitSp = with(density) { 1f.toSp() } // 1 unit-pixel as sp: text is measured in unit pixels, then the canvas scale applies
    val ringColor = if (aligned) c.gold else Palette.WhiteA30
    val markerColor = if (aligned) c.gold else Palette.WhiteA92
    val north = c.north
    val gold = c.gold
    // Text styles and label strings are rebuilt only when their inputs change, not per frame.
    val degreeStyle = remember(unitSp) {
        cssText(1.sp, 500, 1f, FontUi).copy(lineHeight = TextUnit.Unspecified, fontSize = unitSp * 11f, color = Palette.WhiteA78)
    }
    val northStyle = remember(unitSp, north) {
        cssText(1.sp, 500, 1f, FontUi).copy(lineHeight = TextUnit.Unspecified, fontSize = unitSp * 17f, fontWeight = FontWeight.Bold, color = north)
    }
    val cardStyle = remember(unitSp) {
        cssText(1.sp, 500, 1f, FontUi).copy(lineHeight = TextUnit.Unspecified, fontSize = unitSp * 17f, fontWeight = FontWeight.Bold, color = Color.White)
    }
    val degreeTexts = remember { DegreeLabels.map { Bn.digits(it.toString()) } } // Bengali digits like the rest of the app
    val cardN = stringResource(R.string.qb_card_n)
    val cardE = stringResource(R.string.qb_card_e)
    val cardS = stringResource(R.string.qb_card_s)
    val cardW = stringResource(R.string.qb_card_w)
    Canvas(modifier) {
        val k = size.width / 360f
        scale(k, pivot = Offset.Zero) {
            // two outer ring arcs (gold when aligned)
            drawArc(ringColor, -82f, 149.5f, false, Offset(8f, 8f), Size(344f, 344f), style = Stroke(1.2f))
            drawArc(ringColor, 112.5f, 149.5f, false, Offset(8f, 8f), Size(344f, 344f), style = Stroke(1.2f))
            // fixed marker at the top
            drawPath(MarkerPath, markerColor, style = Fill)
            // shadow, face, sheen
            drawCircle(ShadowBrush, radius = 152f, center = Offset(180f, 186f))
            drawCircle(FaceBrush, radius = RIM_R, center = Offset(180f, 180f))
            drawCircle(SheenBrush, radius = 130.6f, center = Offset(180f, 180f), style = Stroke(1.2f))
            // the rotating dial
            rotate(-(heading ?: 0f), pivot = Offset(180f, 180f)) {
                drawTicks()
                DegreeLabels.forEachIndexed { i, deg ->
                    rotate(deg.toFloat(), pivot = Offset(180f, 180f)) { drawCentered(measurer, degreeTexts[i], 180f, 74.4f, degreeStyle) }
                }
                rotate(0f, pivot = Offset(180f, 180f)) { drawCentered(measurer, cardN, 180f, 75.6f, northStyle) }
                rotate(90f, pivot = Offset(180f, 180f)) { drawCentered(measurer, cardE, 180f, 75.6f, cardStyle) }
                rotate(180f, pivot = Offset(180f, 180f)) { drawCentered(measurer, cardS, 180f, 75.6f, cardStyle) }
                rotate(270f, pivot = Offset(180f, 180f)) { drawCentered(measurer, cardW, 180f, 75.6f, cardStyle) }
                drawPath(NorthTriPath, north)
                if (bearing != null) rotate(bearing, pivot = Offset(180f, 180f)) { drawPointer(gold) }
            }
            // rim with a gap around the north triangle, and the north-coloured arc from the marker to it
            if (heading != null) drawRimAndArc(heading, north)
            else drawArc(Palette.WhiteA60, -90f + TRI, 360f - 2 * TRI, false, Offset(180f - RIM_R, 180f - RIM_R), Size(RIM_R * 2, RIM_R * 2), style = Stroke(2f))
        }
    }
}

/** `.qibla-tick`: a tick every 2 degrees (0.9 wide, 11 long, 50% white) and four heavier ticks every 90. Built once, not per frame. */
private fun tickPath(stepDeg: Int): Path {
    val cx = 180f
    val cy = 180f
    val r0 = 114.6f
    val r1 = 125.6f
    return Path().apply {
        var d = 0
        while (d < 360) {
            val a = Math.toRadians(d.toDouble())
            val sn = sin(a).toFloat()
            val cs = cos(a).toFloat()
            moveTo(cx + r0 * sn, cy - r0 * cs)
            lineTo(cx + r1 * sn, cy - r1 * cs)
            d += stepDeg
        }
    }
}

private val TicksFine: Path by lazy { tickPath(2) }
private val TicksCardinal: Path by lazy { tickPath(90) }

private fun DrawScope.drawTicks() {
    drawPath(TicksFine, Palette.WhiteA50, style = Stroke(0.9f))
    drawPath(TicksCardinal, Color.White, style = Stroke(1.5f))
}

private fun DrawScope.drawCentered(m: TextMeasurer, text: String, x: Float, y: Float, style: TextStyle) {
    val r = m.measure(text, style)
    drawText(r, topLeft = Offset(x - r.size.width / 2f, y - r.size.height / 2f))
}

private class KaabaFace(val path: Path, val fill: Color, val stroke: Color?)

/** The Kaaba drawing: `translate(180 30) scale(.27) translate(-180 -184)` applied to each polygon once. */
private val KaabaFaces: List<KaabaFace> by lazy {
    fun face(fill: Color, vararg p: Float, stroke: Color? = null): KaabaFace {
        val path = Path()
        for (i in p.indices step 2) {
            val x = 180f + (p[i] - 180f) * 0.27f
            val y = 30f + (p[i + 1] - 184f) * 0.27f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return KaabaFace(path, fill, stroke)
    }
    listOf(
        face(Palette.Neutral22, 180f, 126f, 222f, 148f, 180f, 171f, 138f, 148f, stroke = Palette.Teal10),
        face(Palette.Teal14, 138f, 148f, 180f, 171f, 180f, 242f, 138f, 219f, stroke = Palette.Teal8),
        face(Palette.Teal8, 180f, 171f, 222f, 148f, 222f, 219f, 180f, 242f, stroke = Palette.Teal5),
        face(Palette.Gold49, 138f, 159f, 180f, 182f, 180f, 191f, 138f, 168f),
        face(Palette.Gold59, 180f, 182f, 222f, 159f, 222f, 168f, 180f, 191f),
    )
}
private val KaabaStroke = Stroke(1.2f * 0.27f)

/** Gold dashed line + the Kaaba (`#qiblaPointer`): the group is rotated by the Qibla bearing inside the dial. */
private fun DrawScope.drawPointer(gold: Color) {
    drawLine(
        gold.copy(alpha = 0.9f), Offset(180f, 62f), Offset(180f, 114f), 1.8f,
        cap = StrokeCap.Round, pathEffect = PointerDash,
    )
    for (f in KaabaFaces) {
        drawPath(f.path, f.fill)
        if (f.stroke != null) drawPath(f.path, f.stroke, style = KaabaStroke)
    }
}

/**
 * The white rim covers everything except a gap of +-TRI around the north triangle; the north-coloured
 * arc joins the top marker to that gap. Angles: SVG "left of top" is positive, so on screen it runs counter-clockwise.
 */
private fun DrawScope.drawRimAndArc(h: Float, north: Color) {
    val dev = if (h > 180f) 360f - h else h
    val dir = if (h > 180f) 1f else -1f // screen direction of the north triangle (clockwise = +)
    val start = dev + TRI
    val end = minOf(0f, dev - TRI)
    val tl = Offset(180f - RIM_R, 180f - RIM_R)
    val sz = Size(RIM_R * 2, RIM_R * 2)
    drawArc(Palette.WhiteA60, -90f + dir * start, dir * (360f + end - start), false, tl, sz, style = Stroke(2f))
    val arcEnd = dev - TRI
    if (arcEnd >= 0.5f) drawArc(north, -90f, dir * arcEnd, false, tl, sz, style = Stroke(2.3f, cap = StrokeCap.Round))
}

/** `.card.qibla-direction-card`: white card, 1px line, radius 8, padding 14, margin-top 12. */
@Composable
private fun DirectionCard(
    button: String,
    busy: Boolean,
    status: String,
    note: String?,
    accuracyMetric: String,
    accuracy: String,
    sensor: String,
    onEnable: () -> Unit,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(14.dp),
    ) {
        // #enableQibla: full width pill, 48 high, gradient 100deg #087a4c -> #00623d, 2px --g border, 65% when busy
        val pill = RoundedCornerShape(percent = 50)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .alpha(if (busy) 0.65f else 1f)
                .clip(pill)
                .drawBehind { drawRect(cssLinearGradient(100f, listOf(Palette.Green25, Palette.Green19))) }
                .border(2.dp, c.g, pill)
                .clickable(enabled = !busy, role = Role.Button, onClick = onEnable)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(button, style = cssText(16.sp, 600, 1.3f), color = Color.White, textAlign = TextAlign.Center)
        }
        Text(
            status,
            style = cssText(16.sp, 400, 1.6f), color = c.muted,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (note != null) {
            Text(
                note,
                style = cssText(14.sp, 400, 1.6f), color = c.gInk,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.md))
                    .background(c.mint)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Readout(stringResource(R.string.qb_accuracy), accuracyMetric, accuracy, Modifier.weight(1f))
            Readout(stringResource(R.string.qb_sensor_label), sensor, null, Modifier.weight(1f))
        }
    }
}

/** `.qibla-readout`: tint box, radius 6, padding 10 12; label 14 muted, value 18 / --g-dk, optional sub 14 muted. */
@Composable
private fun Readout(label: String, value: String, sub: String?, modifier: Modifier) {
    val c = AppTheme.colors
    Column(
        modifier.clip(RoundedCornerShape(Radius.md)).background(c.tint).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = cssText(14.sp, 500, 1.65f), color = c.muted)
        Text(value, style = cssText(18.sp, 600, 1.4f), color = c.gDk)
        if (sub != null) Text(sub, style = cssText(14.sp, 400, 1.4f), color = c.muted)
    }
}
