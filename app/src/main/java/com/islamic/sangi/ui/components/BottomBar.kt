package com.islamic.sangi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.islamic.sangi.R
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Fs
import com.islamic.sangi.ui.theme.FontBody
import com.islamic.sangi.ui.theme.cssText

enum class BottomTab(val route: String, val icon: ImageVector, val label: Int) {
    Home("home", AppIcons.Home, R.string.nav_home),
    Quran("quran", AppIcons.QuranSolid, R.string.nav_quran),
    Prayer("prayer", AppIcons.Clock, R.string.nav_prayer),
    Bookmarks("bookmarks", AppIcons.Bookmark, R.string.nav_bookmarks),
    Profile("profile", AppIcons.Profile, R.string.nav_profile),
}

/** CSS .bottom: height 70 + inset, surface bg, 1px top border (--line), 5 equal columns, active pill 56x28 (--mint). */
@Composable
fun BottomBar(selected: String?, onSelect: (BottomTab) -> Unit) {
    val c = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surface)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        Row(Modifier.fillMaxWidth().height(69.dp)) {
            BottomTab.values().forEach { tab ->
                val active = tab.route == selected
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(interactionSource = interaction, indication = null) { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = 8.dp)
                                .width(56.dp).height(28.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.mint),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(tab.icon, null, Modifier.size(21.dp), tint = if (active) c.gInk else c.muted)
                        Text(
                            stringResource(tab.label),
                            style = cssText(Fs.s1, if (active) 600 else 500, 1.4f, FontBody),
                            color = if (active) c.gInk else c.muted,
                        )
                    }
                }
            }
        }
    }
}
