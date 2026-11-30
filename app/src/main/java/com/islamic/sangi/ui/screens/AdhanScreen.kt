package com.islamic.sangi.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.islamic.sangi.R
import com.islamic.sangi.logic.AdhanService
import com.islamic.sangi.logic.AdhanUiState
import com.islamic.sangi.logic.Notifications
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BannerSurface
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.GroupTitle
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import com.islamic.sangi.ui.theme.Palette

/** What the Adhan rows do. Sound opens "adhansound". */
class AdhanActions(
    val onNavigate: (route: String) -> Unit = {},
    val onSetNotify: (Boolean) -> Unit = {},
    val onToggleRemind: () -> Unit = {},
    val onCycleLead: () -> Unit = {},
    val onToggleVibrate: () -> Unit = {},
    val onTogglePray: (key: String) -> Unit = {},
    val onStopSound: () -> Unit = {},
)

/** The Adhan page. */
@Composable
fun AdhanScreen(state: AdhanUiState, actions: AdhanActions) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val toast = rememberToastState()
    val canVib = remember { Notifications.canVibrate(context) }

    // Re-checked whenever the page comes back (the user may change it in system settings).
    var enabled by remember { mutableStateOf(Notifications.isEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = Notifications.isEnabled(context)
    }

    val msgDenied = stringResource(R.string.ad_perm_denied)
    val msgBlocked = stringResource(R.string.ad_perm_blocked)
    val lockAdhan = stringResource(R.string.ad_lock_adhan)
    val lockRemind = stringResource(R.string.ad_lock_remind)
    val lockVibrate = stringResource(R.string.ad_lock_vibrate)
    val msgPlaying = stringResource(R.string.ad_playing_toast)

    // Granted -> go on; denied -> toast. Android 13+ shows the system dialog.
    var pending by remember { mutableStateOf<String?>(null) }
    fun proceed(what: String?) {
        when (what) {
            "notify" -> actions.onSetNotify(true)
            "test" -> {
                // Test alert: vibrate, play the chosen sound, then the notification
                if (state.vibrate && canVib) Notifications.buzzPattern(context)
                // same path as a real prayer-time alert (sound service, alarm volume), so the test proves the real thing
                val played = state.sound != "silent" && AdhanService.start(context, state.sound)
                if (played && (state.sound == "custom" || state.sound == "adhan")) toast.show(msgPlaying)
                Notifications.postTest(context, silent = state.sound == "silent" || played)
            }
        }
    }
    // Set when Android will no longer show the permission dialog (denied twice / "don't ask again"): taps then open Settings.
    var blocked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = Notifications.isEnabled(context)
        val what = pending
        pending = null
        if (granted) {
            blocked = false
            proceed(what)
        } else {
            val activity = context.findActivity()
            blocked = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Notifications.PERMISSION)
            toast.show(msgDenied)
        }
    }
    val openNotificationSettings = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            // very old / unusual ROMs: the app details page is the fallback
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        Unit
    }
    fun ask(what: String) {
        when {
            Notifications.isEnabled(context) -> proceed(what)
            blocked || !Notifications.needsRuntimePermission -> { toast.show(msgBlocked); openNotificationSettings() }
            else -> { pending = what; permission.launch(Notifications.PERMISSION) }
        }
    }

    // Locks: remind needs Adhan; lead needs Adhan + reminders; vibrate needs hardware.
    val off = !state.notify
    val remindLocked = off
    val leadLocked = off || !state.remind
    val vibrateLocked = !canVib

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_adhan),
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
                        // main padding-top 0 + banner margin-top 8; bottom = list margin 12 + section 12 + main 8
                        .padding(top = 8.dp, bottom = 32.dp),
                ) {
                    Banner(Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(12.dp)) // banner margin-bottom
                    if (state.notify && !enabled) {
                        WarnCard(
                            stringResource(R.string.ad_warn_title), stringResource(R.string.ad_warn_blocked),
                            Modifier.padding(horizontal = 8.dp), onClick = openNotificationSettings,
                        )
                        Spacer(Modifier.height(12.dp)) // card margin-bottom
                    }
                    if (state.playing) {
                        // `.card.tc#adhanStopBar` (shown while the person's own file plays): 74 high, button centered
                        StopCard(Modifier.padding(horizontal = 8.dp), actions.onStopSound)
                        Spacer(Modifier.height(12.dp)) // card margin-bottom
                    }
                    // p.sub.tc: margin 4 0 16, the 4 and 16 collapse into the neighbours above and below
                    Text(
                        state.info,
                        style = cssText(16.sp, 400, 1.6f),
                        color = c.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )

                    GroupTitle(stringResource(R.string.ad_group_notifications))
                    SettingsList {
                        SettingRow(
                            AppIcons.RowBell, stringResource(R.string.ad_enable), stringResource(R.string.ad_enable_sub),
                            switch = state.notify, last = false,
                        ) { if (state.notify) actions.onSetNotify(false) else ask("notify") }
                        SettingRow(
                            AppIcons.RowMusic, stringResource(R.string.ad_sound), stringResource(R.string.ad_sound_sub),
                            value = state.soundText, arrow = true, last = false,
                        ) { actions.onNavigate("adhansound") }
                        SettingRow(
                            AppIcons.RowClock, stringResource(R.string.ad_remind), stringResource(R.string.ad_remind_sub),
                            switch = state.remind && !remindLocked, disabled = remindLocked, last = false,
                        ) { if (remindLocked) toast.show(lockAdhan) else actions.onToggleRemind() }
                        SettingRow(
                            AppIcons.RowTimer, stringResource(R.string.ad_lead), stringResource(R.string.ad_lead_sub),
                            value = state.leadText, disabled = leadLocked, last = false,
                        ) { if (leadLocked) toast.show(if (state.notify) lockRemind else lockAdhan) else actions.onCycleLead() }
                        SettingRow(
                            AppIcons.RowVibrate, stringResource(R.string.ad_vibrate),
                            if (canVib) stringResource(R.string.ad_vibrate_sub) else stringResource(R.string.ad_vibrate_unsupported),
                            switch = state.vibrate && !vibrateLocked, disabled = vibrateLocked, last = false,
                        ) {
                            if (vibrateLocked) {
                                toast.show(lockVibrate)
                            } else {
                                actions.onToggleVibrate()
                                if (!state.vibrate) Notifications.buzz(context) // short buzz when switched on
                            }
                        }
                        SettingRow(
                            AppIcons.RowPlay, stringResource(R.string.ad_test), stringResource(R.string.ad_test_sub),
                            last = true,
                        ) { ask("test") }
                    }

                    GroupTitle(stringResource(R.string.ad_group_each))
                    SettingsList {
                        state.prayers.forEachIndexed { i, row ->
                            SettingRow(
                                PrayerIcon.getValue(row.key), row.name,
                                if (row.on && !off) stringResource(R.string.ad_adhan_on) else stringResource(R.string.ad_off),
                                switch = row.on && !off, disabled = off, last = i == state.prayers.lastIndex,
                            ) { if (off) toast.show(lockAdhan) else actions.onTogglePray(row.key) }
                            if (row.key == "fajr") {
                                // `.item` (not tappable): sunrise ends the Fajr time
                                SettingRow(
                                    AppIcons.RowSunrise, stringResource(R.string.ad_sunrise), stringResource(R.string.ad_sunrise_sub),
                                    value = state.sunrise, last = false, onClick = null,
                                )
                            }
                        }
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

private val PrayerIcon = mapOf(
    "fajr" to AppIcons.RowFajr, "dhuhr" to AppIcons.RowDhuhr, "asr" to AppIcons.RowAsr,
    "maghrib" to AppIcons.RowMaghrib, "isha" to AppIcons.RowIsha,
)

/** `.banner` of #adhan: speaker icon + title + sub (the shared surface is [BannerSurface]). */
@Composable
private fun Banner(modifier: Modifier) {
    val c = AppTheme.colors
    BannerSurface(modifier) {
        // .art: 40px icon in a 75px-high box (measured), --gold-soft
        Box(Modifier.size(width = 40.dp, height = 75.dp), Alignment.Center) {
            Icon(AppIcons.RowSpeaker, null, Modifier.size(40.dp), tint = c.goldSoft)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ad_banner_title), style = cssText(22.sp, 600, 1.75f), color = c.white)
            Text(
                stringResource(R.string.ad_banner_sub),
                style = cssText(14.sp, 400, 1.75f),
                color = Palette.Green93,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
    }
}

/** `.card.tc#notifyWarn`: centered card, bold green title, muted explanation. */
@Composable
private fun WarnCard(title: String, text: String, modifier: Modifier, onClick: (() -> Unit)? = null) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface, shape)
            .border(1.dp, c.line, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = cssText(16.sp, 600, 1.75f), color = c.gT, textAlign = TextAlign.Center)
        Text(
            text,
            style = cssText(16.sp, 400, 1.6f),
            color = c.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** `.card.tc#adhanStopBar`: card (radius 8, padding 14, 1px --line) holding one `.btn`. */
@Composable
private fun StopCard(modifier: Modifier, onStop: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        modifier
            .fillMaxWidth()
            .background(c.surface, shape)
            .border(1.dp, c.line, shape)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        StopButton(onStop)
    }
}

/**
 * `.btn`: pill, 2px border + 11px padding around 18px of text = 44 high (measured), --g background (--gd while
 * pressed), white 16sp / 600 text, 18px side padding.
 */
@Composable
private fun StopButton(onClick: () -> Unit) {
    val c = AppTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        Modifier
            .height(44.dp)
            .background(if (pressed) c.gd else c.g, CircleShape)
            .clickable(role = Role.Button, interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp), // 18 padding + 2 border
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.ad_stop), style = cssText(16.sp, 600, 1.15f), color = Color.White)
    }
}

private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
