package com.islamic.sangi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.FontArabic
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/**
 * HTML `.item.tap` with a `.num` circle (Quran surah / juz / saved-ayah rows; later Bookmarks and Duas).
 * Measured in a browser at 390px: 76 high (12 + 51 text + 12 + 1 rule), the last row 75; 40px mint circle (18 / 500, --g-t),
 * title 18 / 500 over a 16 line in --muted, optional Arabic name (22 / 600, --g-t2, Naskh, line-height 1.8) pushed right,
 * chevron 21px in --g-t; gap 14.
 *
 * [arabic] null = no Arabic name: the text then takes the free width, which pushes the chevron to the right edge
 * (HTML `.item > div:not([class]) { flex: 1 }`; for the surah rows it is `.grow`, same thing).
 */
@Composable
fun NumRow(
    num: String,
    title: String,
    sub: String,
    arabic: String? = null,
    last: Boolean,
    arabicTitle: Boolean = false,
    /** Replaces the [sub] line under the title (the ayah rows of the Quran search put the Arabic text and the translation here). */
    body: (@Composable ColumnScope.() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val rule = c.rule
    val px = with(LocalDensity.current) { 1f.toDp() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (pressed) Palette.Green30A7 else Color.Transparent) // .item.tap:active rgba(31,122,74,.07)
            .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
            .drawBehind { if (!last) drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + (if (last) 0.dp else px)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.mint), Alignment.Center) {
            Text(num, style = cssText(18.sp, 500, 1.75f), color = c.gT, maxLines = 1)
        }
        Column(Modifier.weight(1f)) {
            if (arabicTitle) {
                // `b.ar-xl` (lang ar, dir rtl): 22sp Naskh, right aligned
                Text(
                    title, style = cssText(22.sp, 500, 1.3f, FontArabic).copy(textDirection = TextDirection.Rtl),
                    color = c.ink, modifier = Modifier.fillMaxWidth(),
                )
            } else Text(title, style = cssText(18.sp, 500, 1.3f), color = c.ink)
            if (body != null) body() else Text(sub, style = cssText(16.sp, 500, 1.6f), color = c.muted, modifier = Modifier.padding(top = 2.dp))
        }
        if (arabic != null) {
            Text(
                arabic,
                style = cssText(22.sp, 600, 1.8f, FontArabic).copy(textDirection = TextDirection.Rtl),
                color = c.gT2, maxLines = 1, softWrap = false,
            )
        }
        Icon(AppIcons.RowChevron, null, Modifier.size(21.dp), tint = c.gT)
    }
}
