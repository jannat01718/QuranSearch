package com.islamic.sangi.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.SoundMessage
import com.islamic.sangi.logic.SoundUiState
import com.islamic.sangi.ui.components.AppHeader
import com.islamic.sangi.ui.components.BottomBar
import com.islamic.sangi.ui.components.BottomTab
import com.islamic.sangi.ui.components.MainZoom
import com.islamic.sangi.ui.components.SettingRow
import com.islamic.sangi.ui.components.SettingsList
import com.islamic.sangi.ui.components.ToastHost
import com.islamic.sangi.ui.components.rememberToastState
import com.islamic.sangi.ui.icons.AppIcons
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.flow.Flow

/** What the rows do. */
class AdhanSoundActions(
    val onNavigate: (route: String) -> Unit = {},
    /** [id] = the row (default | bell | custom | silent | pick); call the second argument to open the file chooser. */
    val onSelect: (id: String, openPicker: () -> Unit) -> Unit = { _, _ -> },
    val onFile: (Uri?) -> Unit = {},
)

/** The Adhan Sound page. */
@Composable
fun AdhanSoundScreen(state: SoundUiState, messages: Flow<SoundMessage>, actions: AdhanSoundActions) {
    val c = AppTheme.colors
    val toast = rememberToastState()

    val msgTooBig = stringResource(R.string.snd_too_big)
    val msgNotAudio = stringResource(R.string.snd_not_audio)
    val msgSaveFailed = stringResource(R.string.snd_save_failed)
    LaunchedEffect(messages) {
        messages.collect { m ->
            toast.show(
                when (m) {
                    SoundMessage.TooBig -> msgTooBig
                    SoundMessage.NotAudio -> msgNotAudio
                    SoundMessage.SaveFailed -> msgSaveFailed
                },
            )
        }
    }

    // the system file chooser (audio only), no storage permission needed
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> actions.onFile(uri) }
    val openPicker: () -> Unit = { picker.launch("audio/*") }

    val customSub = if (state.hasCustom) {
        state.fileName.ifBlank { stringResource(R.string.snd_saved_file) }
    } else {
        stringResource(R.string.snd_custom_sub)
    }

    Box(Modifier.fillMaxSize().background(c.pale)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = stringResource(R.string.title_adhansound),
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
                        // measured in the browser: the hint starts 8 below the header; bottom = list margin 12 + section 12 + main 8
                        .padding(top = 8.dp, bottom = 32.dp),
                ) {
                    // p.sub.tc: 16 / 1.6, centered; its 16 bottom margin wins over the list's 12
                    Text(
                        stringResource(R.string.snd_hint),
                        style = cssText(16.sp, 400, 1.6f),
                        color = c.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(16.dp))

                    SettingsList {
                        SettingRow(
                            AppIcons.RowMusic, stringResource(R.string.snd_adhan), stringResource(R.string.snd_adhan_sub),
                            last = false, check = state.selected == "adhan",
                        ) { actions.onSelect("adhan", openPicker) }
                        SettingRow(
                            AppIcons.RowMusic, stringResource(R.string.snd_default), stringResource(R.string.snd_default_sub),
                            last = false, check = state.selected == "default",
                        ) { actions.onSelect("default", openPicker) }
                        SettingRow(
                            AppIcons.RowBell, stringResource(R.string.snd_bell), stringResource(R.string.snd_bell_sub),
                            last = false, check = state.selected == "bell",
                        ) { actions.onSelect("bell", openPicker) }
                        SettingRow(
                            AppIcons.RowFile, stringResource(R.string.snd_custom), customSub,
                            last = false, check = state.selected == "custom",
                        ) { actions.onSelect("custom", openPicker) }
                        SettingRow(
                            AppIcons.RowMute, stringResource(R.string.snd_silent), stringResource(R.string.snd_silent_sub),
                            last = true, check = state.selected == "silent",
                        ) { actions.onSelect("silent", openPicker) }
                    }

                    Spacer(Modifier.height(12.dp)) // list margin 12 (the two lists' margins collapse)
                    SettingsList {
                        SettingRow(
                            AppIcons.RowUpload, stringResource(R.string.snd_pick), stringResource(R.string.snd_pick_sub),
                            last = true,
                        ) { actions.onSelect("pick", openPicker) }
                    }
                }
            }
            BottomBar(selected = null) { tab: BottomTab -> actions.onNavigate(tab.route) }
        }
        ToastHost(toast)
    }
}
