package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Owns prayer settings and ticks once a second like the HTML tick(). One instance is shared by Home
 * (next-prayer row) and the Prayer screen. Settings live in the DataStore (SettingsRepository), so they
 * survive an app restart and are shared with the Settings screen.
 */
class PrayerViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    // The first value is read synchronously (small file) so the first frame already uses the saved
    // location/method instead of flashing the Dhaka default.
    private val settings: StateFlow<PrayerSettings> =
        repo.prayer.stateIn(viewModelScope, SharingStarted.Eagerly, repo.prayerNow())

    private val ticker = flow {
        while (true) {
            val n = System.currentTimeMillis()
            emit(n)
            delay(1000 - n % 1000)
        }
    }

    // HTML ensure(): recompute the two day schedules only when the local day or the settings change.
    private var cacheKey: Pair<LocalDate, PrayerSettings>? = null
    private var cacheToday = DaySchedule(emptyList())
    private var cacheTomorrow = DaySchedule(emptyList())

    val state: StateFlow<PrayerUiState> = combine(settings, ticker) { s, now ->
        val key = PrayerCalc.localDate(s.location, now) to s
        if (key != cacheKey) {
            cacheKey = key
            cacheToday = PrayerCalc.calc(s, now, 0)
            cacheTomorrow = PrayerCalc.calc(s, now, 1)
        }
        PrayerUi.build(s, now, cacheToday, cacheTomorrow)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrayerUiState())

    /** HTML iqama click: step to the next delay in IQ = [0,5,10,15,20,25,30,45], wrapping around. */
    fun cycleIqama(key: String) = update { s ->
        val cur = s.iqama[key] ?: IQAMA_DEFAULT.getValue(key)
        val i = IQAMA_STEPS.indexOf(cur)
        s.copy(iqama = s.iqama + (key to IQAMA_STEPS[(i + 1) % IQAMA_STEPS.size]))
    }

    fun update(change: (PrayerSettings) -> PrayerSettings) {
        viewModelScope.launch { repo.updatePrayer(change) }
    }
}
