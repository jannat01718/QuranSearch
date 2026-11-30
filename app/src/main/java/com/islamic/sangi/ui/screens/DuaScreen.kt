package com.islamic.sangi.ui.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.DuaUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.FilterPill
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.NumRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/** What the page does (HTML `#duaTabs` and `#duaList` clicks). */
class DuaActions(
    val onNavigate: (route: String) -> Unit = {},
    val onTab: (String) -> Unit = {},
    val onOpen: (String) -> Unit = {},
)

/**
 * Section #dua of the HTML: banner (hand icon), the category pills (they wrap, `#duaTabs { flex-wrap: wrap }`) and the list of
 * duas: number circle, title, category, chevron (the shared [NumRow]). CSS numbers come from the stylesheet, not measured.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuaScreen(state: DuaUiState, tabs: List<String>, actions: DuaActions) {
    val c = AppTheme.colors
    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_dua),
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
                        .padding(top = 8.dp, bottom = 20.dp),
                ) {
                    BannerSurface(Modifier.padding(horizontal = 8.dp)) {
                        Box(Modifier.size(width = 40.dp, height = 75.dp), Alignment.Center) {
                            Icon(AppIcons.RowHand, null, Modifier.size(40.dp), tint = c.goldSoft)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.du_banner_title), style = cssText(22.sp, 600, 1.75f), color = c.white)
                            Text(
                                stringResource(R.string.du_banner_sub),
                                style = cssText(14.sp, 400, 1.75f), color = Palette.Green93,
                                modifier = Modifier.padding(top = 5.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp)) // banner margin-bottom; the pills' margin 12 collapses into it
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tabs.forEach { t -> FilterPill(tabLabel(t), state.cat == t) { actions.onTab(t) } }
                    }
                    Spacer(Modifier.height(12.dp)) // pills margin-bottom 12 (the list's margin 12 collapses into it)
                    SettingsList {
                        state.rows.forEachIndexed { i, r ->
                            NumRow(
                                num = r.num, title = r.title, sub = r.category,
                                last = i == state.rows.lastIndex,
                            ) { actions.onOpen(r.id) }
                        }
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
    }
}

/** The tab text: the HTML button text, translated by applyLang (All -> সব, the category names -> DUACAT). */
@Composable
private fun tabLabel(key: String): String = when (key) {
    "All" -> stringResource(R.string.nm_all)
    "Daily Life" -> stringResource(R.string.du_cat_daily)
    "Protection" -> stringResource(R.string.du_cat_protection)
    "Worship" -> stringResource(R.string.du_cat_worship)
    else -> stringResource(R.string.du_cat_forgiveness)
}
