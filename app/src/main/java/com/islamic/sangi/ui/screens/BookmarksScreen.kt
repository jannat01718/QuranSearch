package com.islamic.sangi.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.Bn
import com.islamic.sangi.logic.BookmarkRow
import com.islamic.sangi.logic.BookmarksUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/** What the page does (HTML `#bmSort`, `#bmClear`, `[data-rm]` and `[data-open]` clicks). */
class BookmarksActions(
    val onNavigate: (route: String) -> Unit = {},
    val onSort: () -> Unit = {},
    /** Returns true if something was removed (then the Undo toast shows). */
    val onClear: () -> Boolean = { false },
    val onRemove: (key: String) -> Boolean = { false },
    val onUndo: () -> Unit = {},
    /** HTML openSurah(s, a) with `bmBack = true`. */
    val onOpen: (s: Int, a: Int) -> Unit = { _, _ -> },
    /** HTML `duaTab("All"); duaBack = true; openDua(id)`. */
    val onOpenDua: (id: String) -> Unit = {},
)

/**
 * Section #bookmarks of the HTML (the same stack as #adhan: banner 8 below the header, 12 gap, then the bar and the list).
 * Saved ayahs and saved duas are listed together in the saved order.
 * The CSS numbers are taken from the stylesheet (.bm-bar, .bm, .empty, .item); they were not measured in Chromium.
 */
@Composable
fun BookmarksScreen(state: BookmarksUiState, actions: BookmarksActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()
    val removedMsg = stringResource(R.string.bm_removed)
    val allRemovedMsg = stringResource(R.string.bm_all_removed)
    val undoLabel = stringResource(R.string.bm_undo)

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_bookmarks),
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
                        // banner margin-top 8; bottom = #bookmarks::after 56 + main 8
                        .padding(top = 8.dp, bottom = 64.dp),
                ) {
                    BookmarksBanner(Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(12.dp)) // banner margin-bottom (the bar's own 4 collapses into it)
                    if (state.count > 0) {
                        Bar(state, actions.onSort) {
                            if (actions.onClear()) toast.show(allRemovedMsg, undoLabel, actions.onUndo)
                        }
                        Spacer(Modifier.height(12.dp)) // list margin-top
                        SettingsList {
                            state.rows.forEachIndexed { i, r ->
                                BookmarkItem(r, last = i == state.rows.lastIndex,
                                    onOpen = { if (r.id != null) actions.onOpenDua(r.id) else actions.onOpen(r.s, r.a) },
                                    onRemove = { if (actions.onRemove(r.key)) toast.show(removedMsg, undoLabel, actions.onUndo) })
                            }
                        }
                    } else {
                        Empty { actions.onNavigate("quran") }
                    }
                }
            }
            BottomBar(selected = "bookmarks") { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/** `.banner`: bookmark icon + title + sub (the shared surface is [BannerSurface]). */
@Composable
private fun BookmarksBanner(modifier: Modifier) {
    val c = AppTheme.colors
    BannerSurface(modifier) {
        Box(Modifier.size(width = 40.dp, height = 75.dp), Alignment.Center) {
            Icon(AppIcons.Bookmark, null, Modifier.size(40.dp), tint = c.goldSoft)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.bm_banner_title), style = cssText(22.sp, 600, 1.75f), color = c.white)
            Text(
                stringResource(R.string.bm_banner_sub),
                style = cssText(14.sp, 400, 1.75f), color = Palette.Green93,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
    }
}

/** `.bm-bar`: margin 0 4 (+ main 8), gap 8: the count (grows), "Newest first" and "Clear all" pills (min 40 high, 1px --line, --g-t). */
@Composable
private fun Bar(state: BookmarksUiState, onSort: () -> Unit, onClear: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            pluralStringResource(R.plurals.bm_count, state.count, Bn.digits(state.count)),
            style = cssText(16.sp, 400, 1.6f), color = c.muted, modifier = Modifier.weight(1f),
        )
        BarButton(stringResource(if (state.newestFirst) R.string.bm_newest else R.string.bm_oldest), onSort)
        BarButton(stringResource(R.string.bm_clear), onClear)
    }
}

@Composable
private fun BarButton(label: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(if (pressed) c.tint else c.surface)
            .border(BorderStroke(1.dp, c.line), CircleShape)
            .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 400, 1.6f), color = c.gT, maxLines = 1)
    }
}

/** `.item.tap` of a saved ayah (mint Quran tile, "Surah · Ayah N" over "Quran reading bookmark") or dua (heart tile, title over "Saved dua"), the filled bookmark button (.bm.on). */
@Composable
private fun BookmarkItem(r: BookmarkRow, last: Boolean, onOpen: () -> Unit, onRemove: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val rule = c.rule
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { 1f.toDp() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (pressed) Palette.Green30A7 else Color.Transparent) // .item.tap:active
            .drawBehind { if (!last) drawRect(rule, Offset(0f, size.height - 1f), Size(size.width, 1f)) }
            .heightIn(min = 68.dp)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp + (if (last) 0.dp else px)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // the title area is the tap target (`.grow role=button`); the remove button is its own target
        Row(
            Modifier
                .weight(1f)
                .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onOpen)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.sm)).background(c.mint), Alignment.Center) {
                if (r.isDua) Icon(AppIcons.DuaHeart, null, Modifier.size(21.dp), tint = c.gT)
                else Icon(AppIcons.QuranSolid, null, Modifier.size(21.dp), tint = c.gT)
            }
            Column(Modifier.weight(1f)) {
                Text(r.title, style = cssText(18.sp, 500, 1.3f), color = c.ink)
                Text(
                    stringResource(if (r.isDua) R.string.bm_row_sub_dua else R.string.bm_row_sub),
                    style = cssText(16.sp, 400, 1.6f), color = c.muted, modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        FilledBookmark(stringResource(R.string.cd_bm_remove), onRemove)
    }
}

private val BookmarkPath: Path = PathParser().parsePathString("M6 4a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v18l-6-4-6 4V4Z").toPath()

/** `.bm.on`: 44 x 44 hit area, the bookmark icon 22 px filled with --bm-on (`.bm.on .ico { fill: currentColor }`). */
@Composable
private fun FilledBookmark(description: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val color = c.bmOn
    Box(
        Modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        Alignment.Center,
    ) {
        Box(
            Modifier.size(22.dp).drawBehind {
                val k = size.width / 24f
                withTransform({ scale(k, k, Offset.Zero) }) {
                    drawPath(BookmarkPath, color)
                    drawPath(BookmarkPath, color, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            },
        )
    }
}

/** `.empty.muted`: bookmark icon (44, --g-dk), the hint, and the "Browse Quran" button (12 above). */
@Composable
private fun Empty(onBrowse: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val fill = if (pressed) c.gd else c.g
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(AppIcons.Bookmark, null, Modifier.size(44.dp), tint = c.gDk)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.bm_empty),
            style = cssText(16.sp, 500, 1.6f), color = c.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp)) // p margin-bottom 4 + .btn margin-top 12
        Box(
            Modifier
                .height(44.dp)
                .clip(CircleShape)
                .background(fill)
                .border(BorderStroke(2.dp, fill), CircleShape)
                .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onBrowse)
                .padding(horizontal = 20.dp),
            Alignment.Center,
        ) {
            Text(stringResource(R.string.bm_browse), style = cssText(16.sp, 600, 1.0f), color = Color.White, maxLines = 1)
        }
    }
}
