package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One row of the inbox: HTML `.item` with title (b), body (small) and the time (.val). */
data class NoticeRow(val title: String, val body: String, val time: String)

/** What the Notifications page shows. An empty list = the "No new notifications" state and no Clear button. */
data class NotificationsUiState(val rows: List<NoticeRow> = emptyList())

/** Logic of #notifications (HTML `paintNotices`, `noticeClear`). */
class NotificationsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)
    private val notices = NoticeStore.flow(app)

    private val location: StateFlow<PrayerLocation> =
        repo.prayer.map { it.location }
            .stateIn(viewModelScope, SharingStarted.Eagerly, repo.prayerNow().location)

    /** Bumped each time the page opens: HTML `hooks.notifications = paintNotices` repaints on every show ("today" may have changed). */
    private val shown = MutableStateFlow(0)

    val state: StateFlow<NotificationsUiState> = combine(notices, location, shown) { list, loc, _ -> build(list, loc) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, build(notices.value, location.value))

    fun refresh() { shown.value += 1 }

    fun clear() = NoticeStore.clear(app)

    companion object {
        /**
         * HTML paintNotices(): today -> the time of day (fmt12, in the selected location's clock), any other day ->
         * "d/m" (device date, no year). Digits are Bengali, as everywhere in the Kotlin app.
         */
        fun build(list: List<Notice>, loc: PrayerLocation): NotificationsUiState {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            return NotificationsUiState(
                list.map {
                    val d = Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate()
                    val time = if (d == today) PrayerUi.clock(loc, it.at) else Bn.digits("${d.dayOfMonth}/${d.monthValue}")
                    NoticeRow(it.title, it.body, time)
                },
            )
        }
    }
}
