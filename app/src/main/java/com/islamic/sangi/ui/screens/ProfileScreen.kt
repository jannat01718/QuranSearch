package com.islamic.sangi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.GroupTitle
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText

/** What the page does: the rows go to other pages. */
class ProfileActions(
    val onNavigate: (route: String) -> Unit = {},
    /** HTML `data-go="quranread"`: the reader, at the last read place (1:1 when nothing is marked). */
    val onOpenLast: () -> Unit = {},
)

/**
 * Profile page: the guest card, a group title and three rows (reading progress, bookmarks, settings).
 * The app has no accounts, so there is no sign-in row. [lastRead] is the Home "last read" label and shows where
 * "Reading Progress" will open.
 */
@Composable
fun ProfileScreen(lastRead: String, actions: ProfileActions) {
    val c = AppTheme.colors

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_profile),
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
                        // main padding-top 0 + first child margin-top 8; bottom = list margin 12 + section 12 + main 8
                        .padding(top = 8.dp, bottom = 32.dp),
                ) {
                    GuestCard(Modifier.padding(horizontal = 8.dp))

                    GroupTitle(stringResource(R.string.pf_group_personal))
                    SettingsList {
                        SettingRow(
                            AppIcons.RowBookOpen, stringResource(R.string.pf_progress), lastRead,
                            arrow = true, last = false,
                        ) { actions.onOpenLast() }
                        SettingRow(
                            AppIcons.RowBookmark, stringResource(R.string.pf_bookmarks), stringResource(R.string.pf_bookmarks_sub),
                            arrow = true, last = false,
                        ) { actions.onNavigate("bookmarks") }
                        SettingRow(
                            AppIcons.RowGear, stringResource(R.string.pf_settings), stringResource(R.string.pf_settings_sub),
                            arrow = true, last = true,
                        ) { actions.onNavigate("settings") }
                    }
                }
            }
            BottomBar(selected = "profile") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

/** `.card` + `.row` + `.logo`: padding 14, 1px --line border, radius 8; 45px mint circle with a 27px user icon, gap 12. */
@Composable
private fun GuestCard(modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Row(
        modifier
            .fillMaxWidth()
            .background(c.surface, shape)
            .border(1.dp, c.line, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(45.dp).clip(CircleShape).background(c.mint), Alignment.Center) {
            Icon(AppIcons.Profile, null, Modifier.size(27.dp), tint = c.gT)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.pf_guest), style = cssText(16.sp, 600, 1.75f), color = c.ink)
            Text(
                stringResource(R.string.pf_guest_sub),
                style = cssText(16.sp, 400, 1.6f), color = c.muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
