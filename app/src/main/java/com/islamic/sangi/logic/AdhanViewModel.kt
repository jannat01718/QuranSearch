package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One "Alert for each prayer" row. */
data class AdhanPrayerRow(val key: String, val name: String, val on: Boolean)

/** Everything the Adhan page shows. Texts are already in the app language. */
data class AdhanUiState(
    val info: String = "",
    val sunrise: String = "—",
    val notify: Boolean = false,
    val remind: Boolean = false,
    val leadText: String = "",
    val vibrate: Boolean = true,
    val soundText: String = "",
    val sound: String = "adhan", // adhan | default | bell | custom | silent
    val playing: Boolean = false, // a file is playing -> show "Stop Adhan"
    val prayers: List<AdhanPrayerRow> = emptyList(),
)

object AdhanUi {
    /** Name of a sound choice in the app language (a function, so it always follows the current language). */
    private fun soundName(key: String): String = AppLang.s(
        when (key) {
            "default" -> R.string.snd_default
            "bell" -> R.string.snd_bell
            "custom" -> R.string.snd_custom
            "silent" -> R.string.snd_silent
            else -> R.string.snd_adhan
        },
    )

    fun build(s: PrayerSettings, a: AlertPrefs, now: Long, playing: Boolean): AdhanUiState {
        val loc = s.location
        val today = PrayerCalc.calc(s, now, 0)
        val d = PrayerCalc.localDate(loc, now)
        return AdhanUiState(
            // "<short date> · <location> · <method short>" (all digits turned Bengali by the translator)
            info = PrayerUi.shortDate(d) + " · " + Bn.digits(PrayerUi.locationLabel(loc)) + " · " + PrayerUi.methodShort(s.method),
            sunrise = PrayerUi.prayerTime(loc, today.sunrise, "sunrise"),
            notify = s.notify,
            remind = a.remind,
            leadText = AppLang.s(R.string.ad_lead_fmt, Bn.digits(a.lead)),
            vibrate = a.vibrate,
            soundText = soundName(a.sound),
            sound = a.sound,
            playing = playing,
            prayers = PRAYER_KEYS.map { AdhanPrayerRow(it, Bn.PRAYER_NAME.getValue(it), a.pray[it] != false) },
        )
    }
}

/**
 * Adhan page logic. Each function is the action of one row. The notification permission and the
 * toasts are handled by the screen (they need an Activity/Context); this class only stores the choices.
 */
class AdhanViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    private val prayer: StateFlow<PrayerSettings> =
        repo.prayer.stateIn(viewModelScope, SharingStarted.Eagerly, repo.prayerNow())
    private val alerts: StateFlow<AlertPrefs> =
        repo.alerts.stateIn(viewModelScope, SharingStarted.Eagerly, repo.alertsNow())

    /** Changes once a day (checked every minute): the date and sunrise on the page refresh after midnight. */
    private val day: Flow<Long> = flow {
        while (true) {
            emit(PrayerCalc.localDate(prayer.value.location, System.currentTimeMillis()).toEpochDay())
            delay(60_000)
        }
    }.distinctUntilChanged()

    val state: StateFlow<AdhanUiState> = combine(prayer, alerts, AdhanPlayer.playing, day) { s, a, playing, _ ->
        AdhanUi.build(s, a, System.currentTimeMillis(), playing)
    }.stateIn(
        viewModelScope, SharingStarted.Eagerly,
        AdhanUi.build(prayer.value, alerts.value, System.currentTimeMillis(), AdhanPlayer.playing.value),
    )

    /** "Stop Adhan" button. */
    fun stopSound() { AdhanPlayer.stop() }

    fun setNotify(on: Boolean) { viewModelScope.launch { repo.setNotify(on) } }

    fun toggleRemind() { viewModelScope.launch { repo.updateAlerts { it.copy(remind = !it.remind) } } }

    /** Lead action: 5, 10, 15, 20, 30 minutes, wrapping around. */
    fun cycleLead() {
        viewModelScope.launch { repo.updateAlerts { it.copy(lead = LEADS[(LEADS.indexOf(it.lead) + 1) % LEADS.size]) } }
    }

    fun toggleVibrate() { viewModelScope.launch { repo.updateAlerts { it.copy(vibrate = !it.vibrate) } } }

    fun togglePray(key: String) {
        viewModelScope.launch { repo.updateAlerts { it.copy(pray = it.pray + (key to (it.pray[key] == false))) } }
    }
}
