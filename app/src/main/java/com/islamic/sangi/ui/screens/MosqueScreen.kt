package com.islamic.sangi.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import androidx.core.app.ActivityCompat
import com.islamic.sangi.logic.FILTER_EIDGAH
import com.islamic.sangi.logic.FILTER_JAME
import com.islamic.sangi.logic.LocationFinder
import com.islamic.sangi.logic.MosqueEvent
import com.islamic.sangi.logic.MosqueRow
import com.islamic.sangi.logic.MosqueUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.FilterPill
import com.islamic.sangi.ui.components.AppSearchBar
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.TileMap
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.openWebLink
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.islamic.sangi.ui.theme.Palette
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** What the page does (HTML `#mosqueSearch`, `#mosqueChips`, `#mosqueNear`, `.mq-item`). */
class MosqueActions(
    val onNavigate: (route: String) -> Unit = {},
    val onInput: (String) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onChip: (query: String, hasPermission: Boolean) -> Unit = { _, _ -> },
    val onNear: (hasPermission: Boolean) -> Unit = {},
    val onLocate: () -> Unit = {},
    /** [blocked] = Android will not show the permission dialog again. */
    val onPermissionDenied: (blocked: Boolean) -> Unit = {},
    val onRow: (String) -> Unit = {},
    val onEventShown: () -> Unit = {},
    /** The map has used the row tap (centred on the pin). */
    val onFocusConsumed: () -> Unit = {},
)

/**
 * Section #mosque of the HTML: banner, gold search bar (searches on Enter / the gold button), two chips, the 300 high map,
 * the "find nearby mosques" button, status line, result list and the note. The map is OpenStreetMap tiles drawn by Compose
 * ([TileMap]): no WebView and no script from a CDN, so it works inside the app and keeps working from the tile cache.
 * CSS numbers come from the stylesheet (.mq-*), not measured.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MosqueScreen(
    state: MosqueUiState,
    input: String,
    events: StateFlow<MosqueEvent?>,
    actions: MosqueActions,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val toast = rememberToastState()
    val event by events.collectAsStateWithLifecycle()
    // Set when Android will no longer show the permission dialog (denied twice / "don't ask again"): "near me" then opens Settings.
    var blocked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (LocationFinder.hasPermission(context)) {
            blocked = false
            actions.onLocate()
        } else {
            val activity = context.findActivity()
            blocked = activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
            actions.onPermissionDenied(blocked)
        }
    }
    LaunchedEffect(event) {
        when (val e = event) {
            is MosqueEvent.Toast -> { toast.show(e.text); actions.onEventShown() }
            MosqueEvent.NeedLocation -> { actions.onEventShown(); permission.launch(LocationFinder.PERMISSIONS) }
            null -> {}
        }
    }
    val hasPermission = { LocationFinder.hasPermission(context) }
    val onNearTap = {
        if (blocked && !hasPermission()) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        } else {
            actions.onNear(hasPermission())
        }
    }
    val mapsLabel = stringResource(R.string.mq_open_maps)
    val noAppText = stringResource(R.string.mq_no_app)
    // every link of the page goes through here: with no browser / maps app the person gets a message, not silence
    val openLink: (String) -> Unit = { url -> if (!openWebLink(context, url)) toast.show(noAppText) }
    val openLocationSettings = {
        val opened = runCatching {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!opened) toast.show(noAppText)
    }
    // a tap on a list row moves the map, which may have scrolled out of sight: bring it back into view
    val scope = rememberCoroutineScope()
    val mapInView = remember { BringIntoViewRequester() }
    val onRowTap: (String) -> Unit = remember(actions, scope, mapInView) {
        { id ->
            actions.onRow(id)
            scope.launch { mapInView.bringIntoView() }
        }
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        // imePadding: the keyboard pushes the page (and the bar) up instead of covering the results (same as Home and Quran)
        Column(Modifier.fillMaxSize().imePadding()) {
            AppHeader(
                title = stringResource(R.string.title_mosque),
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
                            Icon(AppIcons.RowMosque, null, Modifier.size(40.dp), tint = c.goldSoft)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.mq_banner_title), style = cssText(22.sp, 600, 1.75f), color = c.white)
                            Text(
                                stringResource(R.string.mq_banner_sub),
                                style = cssText(14.sp, 400, 1.75f), color = Palette.Green93,
                                modifier = Modifier.padding(top = 5.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    AppSearchBar(
                        value = input,
                        hint = stringResource(R.string.mq_search_hint),
                        description = stringResource(R.string.mq_search_cd),
                        onValue = actions.onInput,
                        onSearch = actions.onSearch,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterPill(stringResource(R.string.mq_jame), state.filter == FILTER_JAME) { actions.onChip(FILTER_JAME, hasPermission()) }
                        FilterPill(stringResource(R.string.mq_eidgah), state.filter == FILTER_EIDGAH) { actions.onChip(FILTER_EIDGAH, hasPermission()) }
                    }
                    Spacer(Modifier.height(12.dp)) // pills margin-bottom 12, the map's margin-top 12 collapses into it
                    MapBox(
                        state, openLink, actions.onFocusConsumed,
                        Modifier.padding(horizontal = 8.dp).bringIntoViewRequester(mapInView),
                    )
                    Spacer(Modifier.height(12.dp)) // map margin-bottom
                    NearButton(
                        label = stringResource(if (state.locating) R.string.mq_locating else R.string.mq_near),
                        enabled = !state.busy && !state.locating,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) { onNearTap() }
                    Spacer(Modifier.height(8.dp)) // .mq-near margin-bottom
                    StatusLine(
                        state, mapsLabel, stringResource(R.string.mq_open_loc_settings), openLink, openLocationSettings,
                        Modifier.padding(horizontal = 8.dp),
                    )
                    state.rows?.let { rows ->
                        Spacer(Modifier.height(12.dp)) // .list margin 12 -8
                        if (rows.isEmpty()) {
                            // .list holds `.empty.muted`: padding 18 4, centred
                            SettingsList {
                                Text(
                                    state.emptyText,
                                    style = cssText(16.sp, 500, 1.6f), color = c.muted, textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 18.dp),
                                )
                            }
                        } else {
                            SettingsList {
                                rows.forEach { r -> key(r.id) { MosqueItem(r, onRowTap) } }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // .note
                    val noteShape = RoundedCornerShape(Radius.sm)
                    Text(
                        stringResource(R.string.mq_note),
                        style = cssText(14.sp, 400, 1.5f), color = c.goldText,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .fillMaxWidth()
                            .clip(noteShape)
                            .background(c.cream2)
                            .border(1.dp, c.creamLine, noteShape)
                            .padding(11.dp),
                    )
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/** `.btn.mq-near`: full width, 2px --g border, pill, padding 11 18, white 600 text on --g; disabled = opacity .65. */
@Composable
private fun NearButton(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.65f)
            .clip(shape)
            .background(c.g)
            .border(2.dp, c.g, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(16.sp, 600, 1.75f), color = Color.White, textAlign = TextAlign.Center)
    }
}

/**
 * `.mq-status`: min-height 20, margin 6 2, muted 14sp. After the text comes an underlined action when the status has one: the
 * Google Maps link (opens outside the app) or "location settings" (when the phone's location is off).
 */
@Composable
private fun StatusLine(
    state: MosqueUiState,
    mapsLabel: String,
    settingsLabel: String,
    onOpenLink: (String) -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier,
) {
    val c = AppTheme.colors
    val s = state.status
    val link = s.link
    val actionLabel = when {
        s.opensLocationSettings -> settingsLabel
        link != null -> mapsLabel
        else -> null
    }
    val onAction: (() -> Unit)? = when {
        s.opensLocationSettings -> onOpenLocationSettings
        link != null -> ({ onOpenLink(link) })
        else -> null
    }
    val text: AnnotatedString = buildAnnotatedString {
        append(s.text)
        if (actionLabel != null) {
            append(" ")
            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(actionLabel) }
        }
    }
    Text(
        text,
        style = cssText(14.sp, 400, 1.6f), color = c.muted,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp)
            // TalkBack reads "৮টি মসজিদ পাওয়া গেছে" and the error texts when they change
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .then(if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier),
    )
}

/** `.mq-item`: row, gap 10, padding 12, radius 12, surface, 1px --line, margin-bottom 8. A tap reports the row's id. */
@Composable
private fun MosqueItem(r: MosqueRow, onTap: (String) -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(onClickLabel = stringResource(R.string.mq_row_cd), role = Role.Button) { onTap(r.id) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("🕌", style = cssText(16.sp, 400, 1.75f))
        Column(Modifier.weight(1f)) {
            Text(r.name, style = cssText(16.sp, 700, 1.75f), color = c.ink)
            if (r.street.isNotEmpty()) Text(r.street, style = cssText(14.sp, 400, 1.6f), color = c.muted)
        }
        Text(r.distance, style = cssText(16.sp, 600, 1.75f), color = c.ink, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false)
    }
}

/**
 * `.mq-map`: 300 high, radius 16, 1px #ddd border, surface background. Before the first search it holds the placeholder text
 * (`.mq-ph`); after that the [TileMap] (OpenStreetMap tiles drawn in the app).
 */
@Composable
private fun MapBox(state: MosqueUiState, onOpenLink: (String) -> Unit, onFocusConsumed: () -> Unit, modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape),
    ) {
        if (!state.hasMap) {
            Box(Modifier.fillMaxSize().padding(20.dp), Alignment.Center) {
                Text(stringResource(R.string.mq_map_ph), style = cssText(16.sp, 400, 1.75f), color = c.muted, textAlign = TextAlign.Center)
            }
        } else {
            TileMap(
                centerLat = state.map.centerLat,
                centerLng = state.map.centerLng,
                centerIsUser = state.map.centerIsUser,
                pins = state.map.pins,
                fitVersion = state.map.version,
                focus = state.focus,
                onOpenLink = onOpenLink,
                onFocusConsumed = onFocusConsumed,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
