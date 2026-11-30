package com.islamic.sangi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.NotificationsUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.cssText

/** What the page does (HTML `#noticeClear` click). */
class NotificationsActions(
    val onNavigate: (route: String) -> Unit = {},
    val onClear: () -> Unit = {},
    /** Called each time the page opens, so the times are worked out again (HTML repaints on every show). */
    val onShow: () -> Unit = {},
)

/**
 * Section #notifications of the HTML. Measured in headless Chromium at 390px:
 * - with alerts: the list starts 8 below the header, rows 76 high (last 75, same as .setting rows), the Clear all button
 *   (44 high, centred) is 12 below the list; below it section 12 + main 8
 * - empty: the block starts right under the header, padding 18 / 4, icon 44 (+8), line 16/500 x 1.6 (+4), line 14 in a
 *   25.6 line box, 143.2 high in total
 */
@Composable
fun NotificationsScreen(state: NotificationsUiState, actions: NotificationsActions) {
    val c = AppTheme.colors
    val empty = state.rows.isEmpty()
    LaunchedEffect(Unit) { actions.onShow() }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_notifications),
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
                        .padding(top = if (empty) 0.dp else 8.dp, bottom = 20.dp), // section 12 + main 8 below
                ) {
                    if (empty) {
                        EmptyState()
                    } else {
                        // `.list .item`: icon tile, title (b) over body (small), time (.val) on the right; no tap action
                        SettingsList {
                            state.rows.forEachIndexed { i, r ->
                                SettingRow(
                                    AppIcons.RowBell, r.title, r.body,
                                    value = r.time, last = i == state.rows.lastIndex, onClick = null,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp)) // list margin-bottom
                        ClearAllButton(actions.onClear)
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

/** `.empty.muted`: bell icon (44, --g-dk), "No new notifications" and the small hint, centred. */
@Composable
private fun EmptyState() {
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 18.dp), // main 8 + .empty 4 sides; .empty 18 top/bottom
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(AppIcons.RowBell, null, Modifier.size(44.dp), tint = c.gDk)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.nt_empty),
            style = cssText(16.sp, 500, 1.6f), color = c.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp)) // p margin-bottom
        Text(
            stringResource(R.string.nt_empty_sub),
            style = cssText(14.sp, 500, 25.6f / 14f), color = c.muted, textAlign = TextAlign.Center, // <small> sits in a 25.6 line box
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** `.btn`: 2px --g border, pill, --g fill (--gd while pressed), white 16 / 600, padding 11 18 -> 44 high, centred in `.tc`. */
@Composable
private fun ClearAllButton(onClick: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val fill = if (pressed) c.gd else c.g
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), Alignment.Center) {
        Box(
            Modifier
                .height(44.dp)
                .clip(CircleShape)
                .background(fill)
                .border(BorderStroke(2.dp, fill), CircleShape)
                .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
                .padding(horizontal = 20.dp), // 18 padding + 2 border
            Alignment.Center,
        ) {
            Text(stringResource(R.string.nt_clear), style = cssText(16.sp, 600, 1.0f), color = Color.White, maxLines = 1)
        }
    }
}
