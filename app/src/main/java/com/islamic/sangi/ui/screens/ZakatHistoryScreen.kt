package com.islamic.sangi.ui.screens

import com.islamic.sangi.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import com.islamic.sangi.logic.ZakatHistUiState
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.strokeIcon
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/** What #zakathistory does (HTML `data-hdel`, `#zkHistClear`, `#zkHistBack`). */
class ZakatHistoryActions(
    val onNavigate: (route: String) -> Unit = {},
    val onBack: () -> Unit = {},
    val onDelete: (index: Int) -> Unit = {},
    val onClear: () -> Unit = {},
)

private val ZkHistTrash: ImageVector = strokeIcon("ZkHistTrash", 2f, "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")

/**
 * Section #zakathistory: back button ("Zakat Calculator"), the card of saved calculations (number circle, due amount,
 * "date · Net ... · Nisab ..." line, trash button), the empty text, and "Clear all" (hidden when the list is empty).
 */
@Composable
fun ZakatHistoryScreen(state: ZakatHistUiState, actions: ZakatHistoryActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    ZkPage(stringResource(R.string.title_zakathistory), actions.onNavigate, toast) {
        ZkBackButton(stringResource(R.string.zk_calc_title), actions.onBack)
        ZkCard {
            if (state.isEmpty) {
                // .zk-empty: padding 18 0, muted 16, centred
                Text(
                    stringResource(R.string.zk_hist_empty),
                    style = cssText(16.sp, 400, 1.6f), color = c.muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                )
            } else {
                state.rows.forEachIndexed { i, x ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .drawBehind { drawRect(c.rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
                            .heightIn(min = 68.dp)
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(c.mint), Alignment.Center) {
                            Text(x.num, style = cssText(18.sp, 600, 1.75f), color = c.gT, maxLines = 1)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(x.title, style = cssText(18.sp, 500, 1.3f), color = c.ink)
                            Text(x.sub, style = cssText(14.sp, 400, 1.6f), color = c.muted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Box(Modifier.clip(CircleShape).clickable(role = Role.Button) { actions.onDelete(i) }.padding(6.dp)) {
                            Icon(ZkHistTrash, stringResource(R.string.zk_delete), Modifier.size(20.dp), tint = Palette.Red58)
                        }
                    }
                }
            }
        }
        if (!state.isEmpty) ZkLink(stringResource(R.string.zk_clear_all), actions.onClear)
    }
}
