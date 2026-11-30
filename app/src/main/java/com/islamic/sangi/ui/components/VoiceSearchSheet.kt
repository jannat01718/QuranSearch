package com.islamic.sangi.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.VoiceController
import com.islamic.sangi.logic.VoiceMode
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontUi
import com.islamic.sangi.ui.theme.Palette

/** HTML `#vsFab`: the floating mic that opens the voice sheet (shown by AppNav on every main page). */
@Composable
fun VoiceFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val t = rememberInfiniteTransition(label = "vsFab")
    // HTML vs-float: 3.4 s up and down by 5px; vs-pulse: a gold ring grows to 1.7x and fades
    val float by t.animateFloat(0f, -5f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), "float")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), "pulse")
    val label = stringResource(R.string.vs_title)
    Box(modifier.size(44.8.dp).graphicsLayer { translationY = float.dp.toPx() }) {
        Box(
            Modifier.matchParentSize().graphicsLayer { scaleX = 1f + 0.7f * pulse; scaleY = 1f + 0.7f * pulse; alpha = 0.7f * (1f - pulse) }
                .border(1.6.dp, c.gold, CircleShape),
        )
        Box(
            Modifier.matchParentSize()
                .shadow(10.dp, CircleShape, ambientColor = Palette.Green22A38, spotColor = Palette.Green22A38)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.gHi, c.gLo)))
                .border(1.6.dp, c.gold, CircleShape)
                .clickable(onClickLabel = label, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Mic, label, Modifier.size(20.8.dp), tint = c.white)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * HTML `#vsSheet`: bottom sheet with the language switch, the mic, the heard text, a text box and the tips.
 * [onSubmit] gets the final text; the caller closes the sheet and runs the Quran search.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceSearchSheet(onDismiss: () -> Unit, onSubmit: (String, List<String>) -> Unit) {
    val c = AppTheme.colors
    val ctx = LocalContext.current
    val submitNow = rememberUpdatedState(onSubmit)
    val holder = remember { arrayOfNulls<VoiceController>(1) }
    val vc = remember { VoiceController(ctx) { q -> submitNow.value(q, holder[0]?.alternatives.orEmpty()) }.also { holder[0] = it } }
    val field = remember { FocusRequester() }
    fun hasMic() = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vc.start()
        else {
            // refused and the system will not ask again -> offer the app settings
            val act = ctx.findActivity()
            val permanent = act != null && !act.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
            vc.denied(permanent)
        }
    }
    fun startOrAsk() { if (hasMic()) vc.start() else askMic.launch(Manifest.permission.RECORD_AUDIO) }
    fun submit(q: String) {
        val s = q.trim()
        if (s.isEmpty()) field.requestFocus() else { vc.cancelCountdown(); onSubmit(s, if (s == vc.text.trim()) vc.alternatives else emptyList()) }
    }
    // HTML open(): reset, and start listening at once only if the mic permission is already granted
    // (tapping the text box stops the mic, so writing by hand is not disturbed)
    LaunchedEffect(Unit) { vc.reset(); if (vc.supported && hasMic()) vc.start() }
    DisposableEffect(Unit) { onDispose { vc.stop() } }

    val live = vc.mode == VoiceMode.Live
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 430.dp,
        shape = shape,
        containerColor = Color.Transparent,
        scrimColor = Palette.Green7A55,
        dragHandle = null,
        tonalElevation = 0.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(c.mint, c.surface), endY = 400f)),
        ) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(c.gold))
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(c.line))
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.vs_title), Modifier.weight(1f), color = c.gInk, fontFamily = FontUi, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(c.surface).border(1.dp, c.line, CircleShape)
                            .clickable(onClickLabel = stringResource(R.string.vs_close), onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(18.dp)) {
                            val w = 2.dp.toPx()
                            drawLine(c.gInk, Offset(size.width * .25f, size.height * .25f), Offset(size.width * .75f, size.height * .75f), w, StrokeCap.Round)
                            drawLine(c.gInk, Offset(size.width * .75f, size.height * .25f), Offset(size.width * .25f, size.height * .75f), w, StrokeCap.Round)
                        }
                    }
                }
                if (vc.supported) {
                    Row(
                        Modifier.padding(bottom = 14.dp).clip(CircleShape).background(c.surface).border(1.dp, c.line, CircleShape).padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LangChip(if (AppLang.isBn) "বাংলা" else "English", vc.lang == vc.appVoice) { vc.setLang(vc.appVoice); startOrAsk() }
                        LangChip("العربية", vc.lang == "ar-SA") { vc.setLang("ar-SA"); startOrAsk() }
                    }
                }
                MicButton(live, vc.supported) { if (hasMic()) vc.toggle() else askMic.launch(Manifest.permission.RECORD_AUDIO) }
                EqBars(live)
                Text(
                    stringResource(vc.message), Modifier.fillMaxWidth().height(22.dp),
                    color = if (vc.mode == VoiceMode.Error) (if (c.isDark) Palette.Red78 else Palette.Red41) else c.muted,
                    fontFamily = FontUi, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
                Box(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                    if (vc.text.isEmpty()) {
                        Text(stringResource(R.string.vs_text_ph), color = c.muted2, fontFamily = FontUi, fontSize = 16.sp, textAlign = TextAlign.Center)
                    } else {
                        Text(vc.text, color = c.gInk, fontFamily = FontUi, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 33.sp, textAlign = TextAlign.Center)
                    }
                }
                // 1.8 s countdown before the Quran page opens: a bar that empties, and a cancel button
                vc.countdown?.let { left ->
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(c.line)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(left).background(Brush.linearGradient(listOf(c.gHi, c.gLo))))
                        }
                        Box(
                            Modifier.clip(CircleShape).border(1.dp, c.gold, CircleShape).clickable { vc.cancelCountdown() }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) { Text(stringResource(R.string.vs_cancel), color = c.gInk, fontFamily = FontUi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                // a permanent "no" to the mic: the way to the app settings
                if (vc.needSettings) {
                    Box(
                        Modifier.padding(top = 6.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c.gHi, c.gLo)))
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) { Text(stringResource(R.string.vs_settings), color = c.white, fontFamily = FontUi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
                // other guesses of the engine: one tap fixes a misheard word
                if (vc.alternatives.isNotEmpty() && vc.mode != VoiceMode.Live) {
                    Text(stringResource(R.string.vs_alts), Modifier.padding(top = 6.dp), color = c.muted, fontFamily = FontUi, fontSize = 13.sp)
                    FlowRow(
                        Modifier.padding(top = 6.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        vc.alternatives.forEach { alt ->
                            Box(
                                Modifier.clip(CircleShape).background(c.surface).border(1.dp, c.line, CircleShape)
                                    .clickable { vc.pick(alt) }.padding(horizontal = 14.dp, vertical = 6.dp),
                            ) { Text(alt, color = c.gInk, fontFamily = FontUi, fontSize = 14.sp) }
                        }
                    }
                }
                Row(
                    // heightIn: the box keeps its height when the 48dp clear button appears with the first letter
                    Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 56.dp).clip(CircleShape).background(c.surface).border(1.5.dp, c.line, CircleShape)
                        .padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BasicTextField(
                        value = vc.text,
                        onValueChange = { vc.text = it; vc.typed() },
                        modifier = Modifier.weight(1f).focusRequester(field).onFocusChanged { if (it.isFocused) vc.typed() },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontFamily = FontUi, fontSize = 16.sp),
                        cursorBrush = SolidColor(c.g),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit(vc.text) }),
                        decorationBox = { inner ->
                            Box(Modifier.padding(vertical = 8.dp)) {
                                if (vc.text.isEmpty()) Text(stringResource(R.string.vs_input_ph), color = c.muted2, fontFamily = FontUi, fontSize = 16.sp)
                                inner()
                            }
                        },
                    )
                    if (vc.text.isNotEmpty()) SearchClearButton(stringResource(R.string.search_clear)) { vc.text = ""; vc.typed() }
                    Box(
                        Modifier.clip(CircleShape).background(Brush.linearGradient(listOf(c.gHi, c.gLo))).clickable { submit(vc.text) }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.vs_go), color = c.white, fontFamily = FontUi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                FlowRow(
                    Modifier.padding(top = 16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(R.string.vs_tip1, R.string.vs_tip2, R.string.vs_tip3, R.string.vs_tip4).forEach { id ->
                        val tip = stringResource(id)
                        Box(
                            Modifier.clip(CircleShape).background(c.cream).border(BorderStroke(1.dp, c.gold), CircleShape)
                                .clickable { submit(tip) }.padding(horizontal = 14.dp, vertical = 7.dp),
                        ) { Text(tip, color = c.gInk, fontFamily = FontUi, fontSize = 14.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LangChip(label: String, on: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val bg = if (on) Modifier.background(Brush.linearGradient(listOf(c.gHi, c.gLo))) else Modifier
    Box(Modifier.clip(CircleShape).then(bg).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 6.dp)) {
        Text(label, color = if (on) c.white else c.muted, fontFamily = FontUi, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** HTML `.vs-mic`: 92px gold-ringed button; while listening it turns orange with two expanding rings. */
@Composable
private fun MicButton(live: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val t = rememberInfiniteTransition(label = "vsRings")
    val r1 by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), "r1")
    val r2 by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), initialStartOffset = androidx.compose.animation.core.StartOffset(900)), "r2")
    Box(Modifier.padding(top = 4.dp, bottom = 6.dp).size(92.dp), contentAlignment = Alignment.Center) {
        if (live) {
            listOf(r1, r2).forEach { p ->
                Box(
                    Modifier.size(98.dp).graphicsLayer { scaleX = 1f + 0.65f * p; scaleY = 1f + 0.65f * p; alpha = 0.6f * (1f - p) }
                        .border(2.dp, c.north, CircleShape),
                )
            }
        }
        val colors = if (live) listOf(Palette.Red71, c.north) else listOf(c.gHi, c.gLo)
        Box(
            Modifier.size(92.dp).alpha(if (enabled) 1f else 0.45f)
                .shadow(14.dp, CircleShape, ambientColor = if (live) Palette.Red64A40 else Palette.Green22A35, spotColor = if (live) Palette.Red64A40 else Palette.Green22A35)
                .clip(CircleShape).background(Brush.linearGradient(colors)).border(3.dp, c.gold, CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(AppIcons.Mic, stringResource(R.string.vs_mic), Modifier.size(38.dp), tint = c.white) }
    }
}

/** HTML `.vs-eq`: five bars that dance while listening. */
@Composable
private fun EqBars(live: Boolean) {
    val c = AppTheme.colors
    val t = rememberInfiniteTransition(label = "vsEq")
    Row(
        Modifier.padding(top = 10.dp, bottom = 8.dp).height(26.dp).alpha(if (live) 1f else 0f),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 0 until 5) {
            val s by t.animateFloat(
                0.25f, 1f,
                infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse, androidx.compose.animation.core.StartOffset(i * 150)),
                "bar$i",
            )
            Box(
                Modifier.width(5.dp).height(26.dp).graphicsLayer { scaleY = if (live) s else 0.25f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
                    .clip(CircleShape).background(c.gHi),
            )
        }
    }
}
