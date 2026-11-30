package com.islamic.sangi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.islamic.sangi.R
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Fs
import com.islamic.sangi.ui.theme.cssText

/** CSS: header { padding: 17px 19px; background: var(--g); font 22sp/600; sticky } */
@Composable
fun AppHeader(
    title: String = stringResource(R.string.app_name),
    onNotifications: () -> Unit,
    /** The gear button; null = no gear (the Home page, where Settings is a tile). */
    onSettings: (() -> Unit)?,
) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.g)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 19.dp, end = 19.dp, top = 17.dp, bottom = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(AppIcons.Brand, null, Modifier.size(22.dp), tint = Color.White)
            Text(title, style = cssText(Fs.s7, 600, 1.2f), color = Color.White)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            HeaderAction(AppIcons.Bell, stringResource(R.string.cd_notifications), onNotifications)
            if (onSettings != null) HeaderAction(AppIcons.Gear, stringResource(R.string.cd_settings), onSettings)
        }
    }
}

@Composable
private fun HeaderAction(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size(23.dp), tint = Color.White) }
}
