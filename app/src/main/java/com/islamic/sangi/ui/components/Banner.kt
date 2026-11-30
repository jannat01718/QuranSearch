package com.islamic.sangi.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssLinearGradient
import kotlin.math.hypot
import com.islamic.sangi.ui.theme.Palette

/**
 * HTML `.banner` (Adhan, Quran ...): radius 8, padding 22 16, gap 15, 1px --line ring (box-shadow 0 0 0 1px), background
 * radial-gradient(circle at 88% 15%, white .18, transparent 30%) over linear-gradient(125deg, g-hi, g-mid 60%, g-lo).
 */
@Composable
fun BannerSurface(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.md)
    Box(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val r = 1.dp.toPx()
                drawRoundRect(c.line, Offset(-r, -r), Size(size.width + 2 * r, size.height + 2 * r), CornerRadius(Radius.md.toPx() + r))
            }
            .clip(shape)
            .drawBehind {
                drawRect(cssLinearGradient(125f, listOf(c.gHi, c.gMid, c.gLo), listOf(0f, 0.6f, 1f)))
                val center = Offset(size.width * 0.88f, size.height * 0.15f)
                // circle default size = farthest-corner; the glow fades out at 30% of that radius
                val radius = 0.3f * hypot(center.x, size.height - center.y)
                drawCircle(
                    Brush.radialGradient(0f to Palette.WhiteA18, 1f to Palette.WhiteA0, center = center, radius = radius),
                    radius = radius, center = center,
                )
            },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(15.dp),
            content = content,
        )
    }
}
