package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the Settings rows show. Values that are a fixed choice are kept as KEYS (asr / appearance / size) and the screen
 * turns them into text with the current language; location and method are texts built by [PrayerUi] in the app language.
 */
data class SettingsUiState(
    val location: String = "",
    val method: String = "",
    val asrKey: String = "auto",
    val adhanOn: Boolean = false,
    val themeKey: String = "light",
    val sizeKey: String = "medium",
)

object SettingsUi {
    fun build(s: PrayerSettings, p: AppPrefs) = SettingsUiState(
        location = PrayerUi.locationLabel(s.location),
        method = PrayerUi.methodShort(s.method),
        asrKey = s.asr,
        adhanOn = s.notify,
        themeKey = p.theme,
        sizeKey = p.size,
    )
}

/**
 * Settings screen logic. Each `cycle*` is the HTML `actions.*` of that row: a tap steps to the next value
 * and wraps around. Values are saved to the DataStore, and Home/Prayer/theme all follow from it.
 */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    val prayer: StateFlow<PrayerSettings> =
        repo.prayer.stateIn(viewModelScope, SharingStarted.Eagerly, repo.prayerNow())

    /** Read synchronously once so a dark-theme user does not see a light flash at launch. */
    val prefs: StateFlow<AppPrefs> =
        repo.app.stateIn(viewModelScope, SharingStarted.Eagerly, repo.appNow())

    val state: StateFlow<SettingsUiState> = combine(prayer, prefs, SettingsUi::build)
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUi.build(prayer.value, prefs.value))

    private fun <T> List<T>.after(cur: T) = this[(indexOf(cur) + 1) % size]

    /**
     * HTML method action; returns the full method name the HTML shows in its toast. The step itself is applied
     * inside the DataStore edit, so two quick taps always move two steps.
     */
    fun cycleMethod(): String {
        val keys = PT.METHODS.keys.toList()
        viewModelScope.launch { repo.updatePrayer { it.copy(method = keys.after(it.method)) } }
        return PrayerUi.methodFull(keys.after(prayer.value.method))
    }

    fun cycleAsr() {
        viewModelScope.launch { repo.updatePrayer { it.copy(asr = ASR_KEYS.after(it.asr)) } }
    }

    fun cycleSize() {
        viewModelScope.launch { repo.updateApp { it.copy(size = SIZE_KEYS.after(it.size)) } }
    }

    fun cycleTheme() {
        viewModelScope.launch { repo.updateApp { it.copy(theme = THEME_KEYS.after(it.theme)) } }
    }

    /** HTML setLocation(): a GPS fix has no fixed timezone (tz = null -> the device offset is used). */
    fun setLocation(lat: Double, lon: Double, label: String) {
        viewModelScope.launch { repo.updatePrayer { it.copy(location = PrayerLocation(lat, lon, label, null)) } }
    }
}
