package com.islamic.sangi.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.LocationFinder
import com.islamic.sangi.logic.PrayerCalc
import com.islamic.sangi.logic.SettingsUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.GroupTitle
import com.islamic.sangi.ui.components.SettingRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.Radius
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * What the Settings rows do. Each cycle* is the HTML `actions.*`: a tap steps to the next value and
 * wraps around. [onCycleMethod] returns the full method name for the toast. [onSetLocation] stores a GPS fix.
 */
class SettingsActions(
    val onNavigate: (route: String) -> Unit = {},
    val onCycleMethod: () -> String = { "" },
    val onCycleAsr: () -> Unit = {},
    val onCycleAppearance: () -> Unit = {},
    val onCycleSize: () -> Unit = {},
    val onSetLocation: (lat: Double, lon: Double, label: String) -> Unit = { _, _, _ -> },
    /** Saves the app language ("bn" / "en") and restarts the screen in it. */
    val onSetLanguage: (activity: android.app.Activity, code: String) -> Unit = { _, _ -> },
)

/** Section #settings of the HTML. */
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberToastState()

    val msgFinding = stringResource(R.string.toast_finding_location)
    val msgUpdated = stringResource(R.string.toast_location_updated)
    val msgDenied = stringResource(R.string.toast_location_denied)
    val msgTz = stringResource(R.string.toast_tz_mismatch)
    val shareChooser = stringResource(R.string.share_chooser)
    val shareText = stringResource(R.string.share_text)
    val asrText = stringResource(when (state.asrKey) { "shafi" -> R.string.st_asr_shafi; "hanafi" -> R.string.st_asr_hanafi; else -> R.string.st_asr_auto })
    val adhanText = stringResource(if (state.adhanOn) R.string.common_on else R.string.common_off)
    val themeText = stringResource(when (state.themeKey) { "dark" -> R.string.st_theme_dark; "auto" -> R.string.st_theme_auto; else -> R.string.st_theme_light })
    val sizeText = stringResource(when (state.sizeKey) { "small" -> R.string.st_size_small; "large" -> R.string.st_size_large; else -> R.string.st_size_medium })
    val langText = stringResource(if (AppLang.isBn) R.string.lang_bn else R.string.lang_en)

    // HTML actions.location: one GPS fix (<= 60 s old, 15 s timeout), label "lat, lon" with 2 decimals.
    fun findLocation() {
        scope.launch {
            val loc = LocationFinder.find(context)
            if (loc == null) {
                toast.show(msgDenied)
            } else {
                val label = String.format(Locale.ROOT, "%.2f, %.2f", loc.latitude, loc.longitude)
                actions.onSetLocation(loc.latitude, loc.longitude, label)
                toast.show(msgUpdated)
                // HTML setLocation(): warn when the device timezone is far from the place's longitude.
                if (abs(loc.longitude - PrayerCalc.deviceTzHours() * 15) > 45) toast.show(msgTz)
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) findLocation() else toast.show(msgDenied)
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_settings),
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
                    AboutCard(Modifier.padding(horizontal = 8.dp))

                    GroupTitle(stringResource(R.string.st_group_prayer))
                    SettingsList {
                        SettingRow(
                            AppIcons.RowPin, stringResource(R.string.st_location), stringResource(R.string.st_location_sub),
                            value = state.location, last = false,
                        ) {
                            toast.show(msgFinding)
                            if (LocationFinder.hasPermission(context)) findLocation() else permission.launch(LocationFinder.PERMISSIONS)
                        }
                        SettingRow(
                            AppIcons.RowClock, stringResource(R.string.st_method), stringResource(R.string.st_method_sub),
                            value = state.method, last = false,
                        ) { toast.show(actions.onCycleMethod()) }
                        SettingRow(
                            AppIcons.RowAsr, stringResource(R.string.st_asr), stringResource(R.string.st_asr_sub),
                            value = asrText, last = false,
                        ) { actions.onCycleAsr() }
                        SettingRow(
                            AppIcons.RowBell, stringResource(R.string.st_adhan), stringResource(R.string.st_adhan_sub),
                            value = adhanText, arrow = true, last = true,
                        ) { actions.onNavigate("adhan") }
                    }

                    GroupTitle(stringResource(R.string.st_group_display))
                    SettingsList {
                        SettingRow(
                            AppIcons.RowAppearance, stringResource(R.string.st_appearance), stringResource(R.string.st_appearance_sub),
                            value = themeText, last = false,
                        ) { actions.onCycleAppearance() }
                        SettingRow(
                            AppIcons.RowFontSize, stringResource(R.string.st_size), stringResource(R.string.st_size_sub),
                            value = sizeText, last = false,
                        ) { actions.onCycleSize() }
                        // Language: a tap switches between বাংলা and English; the app restarts on this page in the new language.
                        SettingRow(
                            AppIcons.RowGlobe, stringResource(R.string.st_language), stringResource(R.string.st_language_sub),
                            value = langText, last = true,
                        ) {
                            context.findActivity()?.let { actions.onSetLanguage(it, if (AppLang.isBn) AppLang.EN else AppLang.BN) }
                        }
                    }

                    GroupTitle(stringResource(R.string.st_group_more))
                    SettingsList {
                        SettingRow(
                            AppIcons.RowShield, stringResource(R.string.st_privacy), stringResource(R.string.st_privacy_sub),
                            last = false,
                        ) { actions.onNavigate("about") }
                        SettingRow(
                            AppIcons.RowShare, stringResource(R.string.st_share), stringResource(R.string.st_share_sub),
                            last = true,
                        ) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(send, shareChooser))
                        }
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}

/** The Activity behind a Compose context (it can be wrapped). */
private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/* ---------------- App card (.card > .row > .logo + text) ---------------- */
@Composable
private fun AboutCard(modifier: Modifier) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    // .card: margin 12 0 (top is 8 as first child), padding 14, 1px --line border, --surface background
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
            Icon(AppIcons.Brand, null, Modifier.size(27.dp), tint = c.gT)
        }
        Column {
            Text(stringResource(R.string.app_name), style = cssText(16.sp, 600, 1.75f), color = c.ink)
            Text(
                stringResource(R.string.st_version),
                style = cssText(16.sp, 400, 1.6f),
                color = c.muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
