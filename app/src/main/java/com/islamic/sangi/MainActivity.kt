package com.islamic.sangi

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.SettingsViewModel
import com.islamic.sangi.logic.TasbeehKeys
import com.islamic.sangi.ui.AppNav
import com.islamic.sangi.ui.theme.IslamicSangiTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    // The Tasbeeh page can take the volume buttons as a counter (its own setting); then the volume does not change.
    private fun isVolume(code: Int) = code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val h = TasbeehKeys.onVolumeKey
        if (h != null && isVolume(keyCode)) {
            if (event.repeatCount == 0) h() // a held button counts once
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (TasbeehKeys.onVolumeKey != null && isVolume(keyCode)) true else super.onKeyUp(keyCode, event)

    // Texts follow the app language (Settings > Language), not only the phone language.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLang.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After a language change the new Activity opens on the page where the person changed it (only on a fresh start).
        val startRoute = if (savedInstanceState == null) intent?.getStringExtra(AppLang.EXTRA_ROUTE) else null
        // The header is always green, so the status bar icons must always be light (not follow the device theme).
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val prefs by settingsVm.prefs.collectAsStateWithLifecycle()
            // HTML applyTheme(): light | dark | auto (follow the device)
            val dark = when (prefs.theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            // The bottom bar follows the APP theme, not the device theme, so the system buttons must too.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
                onDispose { }
            }
            IslamicSangiTheme(darkTheme = dark) { AppNav(settingsVm = settingsVm, startRoute = startRoute) }
        }
    }
}
