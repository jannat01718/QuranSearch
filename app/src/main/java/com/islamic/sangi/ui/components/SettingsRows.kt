package com.islamic.sangi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/*
 * Shared pieces of the HTML ".group-title / .list / .setting" pattern (Settings, Adhan, Zakat ...).
 * Measured in a browser at 390px: group title 28px high (16sp x 1.75), 18 above and 12 below; rows 76px high
 * (51 text + 24 padding + 1 rule), the last row of a list 75.
 */

/** `.group-title`: margin 18 6 12 (the 12 is the collapsed .list margin-top), --muted, 16sp / 500, line-height 1.75. */
@Composable
fun GroupTitle(text: String) {
    Text(
        text,
        style = cssText(16.sp, 500, 1.75f),
        color = AppTheme.colors.muted,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 12.dp),
    )
}

/**
 * `.list`: --surface, border 1px 0 (top and bottom only), full width (margin 12 -8 cancels the main padding).
 * For a list drawn row by row (LazyColumn) each row takes its part of that look: the top border on the [first] row,
 * the bottom border on the [last] one. [SettingsList] is the same look around a whole column.
 */
@Composable
fun Modifier.listEdges(first: Boolean, last: Boolean): Modifier {
    val c = AppTheme.colors
    val line = c.line
    return this
        .fillMaxWidth()
        .background(c.surface)
        .drawBehind {
            val w = 1.dp.toPx()
            if (first) drawRect(line, Offset.Zero, Size(size.width, w))
            if (last) drawRect(line, Offset(0f, size.height - w), Size(size.width, w))
        }
        .padding(top = if (first) 1.dp else 0.dp, bottom = if (last) 1.dp else 0.dp)
}

@Composable
fun SettingsList(content: @Composable () -> Unit) {
    Column(Modifier.listEdges(first = true, last = true)) { content() }
}

/**
 * `.setting.tap` / `.item`: 40px mint icon tile, title (18/500) over small (16, --muted), value pushed right (18, --muted),
 * optional chevron or switch. min-height 68, padding 12 16, gap 14, 1 device pixel rule under every row except the last.
 *
 * [switch] null = no switch; true/false = a `.sw` in that state. [check] null = not a radio row; true/false = a
 * `role="radio"` row (Notification Sound): the chosen one shows a check mark in the `.arrow` slot, the others keep the
 * empty slot (it takes no width, but the 14dp gap before it stays, exactly like the HTML). [disabled] = aria-disabled (opacity .5, still tappable
 * so the caller can explain why with a toast). [onClick] null = a plain `.item` row that does nothing.
 */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    sub: String,
    value: String? = null,
    arrow: Boolean = false,
    switch: Boolean? = null,
    disabled: Boolean = false,
    last: Boolean,
    check: Boolean? = null,
    onClick: (() -> Unit)?,
) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val rule = c.rule
    val px = with(LocalDensity.current) { 1f.toDp() }
    val tap = if (onClick != null) {
        Modifier
            .background(if (pressed) Palette.Green30A7 else Color.Transparent) // .setting.tap:active rgba(31,122,74,.07)
            .clickable(
                role = when {
                    check != null -> Role.RadioButton
                    switch != null -> Role.Switch
                    else -> Role.Button
                },
                interactionSource = src, indication = null, onClick = onClick,
            )
            .then(if (check != null) Modifier.semantics { selected = check } else Modifier)
    } else Modifier
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (disabled) 0.5f else 1f)
            .then(tap)
            .drawBehind { if (!last) drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + (if (last) 0.dp else px)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.sm)).background(c.mint), Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = c.gT)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = cssText(18.sp, 500, 1.3f), color = c.ink)
            Text(sub, style = cssText(16.sp, 400, 1.6f), color = c.muted, modifier = Modifier.padding(top = 2.dp))
        }
        if (value != null) {
            Text(value, style = cssText(18.sp, 400, 1.75f), color = c.muted, maxLines = 1, softWrap = false)
        }
        if (arrow) Icon(AppIcons.RowChevron, null, Modifier.size(21.dp), tint = c.gT)
        if (switch != null) SwitchTrack(switch)
        if (check == true) Icon(AppIcons.RowCheck, null, Modifier.size(21.dp), tint = c.gT)
        if (check == false) Spacer(Modifier.size(0.dp))
    }
}

/** `.setting .sw`: 48x28 pill, #cfd8d2 off / --g on, 22px white knob at 3px, slides 20px in .2s. */
@Composable
private fun SwitchTrack(on: Boolean) {
    val c = AppTheme.colors
    val bg by animateColorAsState(if (on) c.g else Palette.Green83, tween(200), label = "swBg")
    val x by animateDpAsState(if (on) 23.dp else 3.dp, tween(200), label = "swX")
    Box(Modifier.size(48.dp, 28.dp).clip(CircleShape).background(bg)) {
        Box(Modifier.offset(x = x, y = 3.dp).size(22.dp).clip(CircleShape).background(Color.White))
    }
}
