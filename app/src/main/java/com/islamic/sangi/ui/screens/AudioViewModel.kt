package com.islamic.sangi.ui.screens

import com.islamic.sangi.logic.AppLang
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.islamic.sangi.R
import com.islamic.sangi.logic.Notifications
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// ======================================================================
// AudioViewModel
// ======================================================================
/**
 * Logic of #audio. The player itself is the app-wide [QuranAudio]; this class only keeps what belongs to the page.
 * Created once in AppNav (activity scope), so "See All" stays open when the person leaves and comes back, like the
 * HTML page that is never destroyed.
 */
class AudioViewModel(app: Application) : AndroidViewModel(app) {
    init {
        QuranAudio.attach(app)
    }

    val state: StateFlow<AudioState> = QuranAudio.state

    /** Position and length of the open file, 4 times a second while playing. Collect it only where it is shown (the bar). */
    val progress: StateFlow<AudioProgress> = QuranAudio.progress

    /** Lengths of the surahs for the rows (see [AudioDurations]). */
    val durations: StateFlow<Map<String, String>> = AudioDurations.map

    private val _expanded = MutableStateFlow(false)

    /** HTML `#aqRows.aq-long`: the surah list shows 5.5 rows and scrolls instead of 4 rows. */
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    fun toggleExpanded() {
        _expanded.value = !_expanded.value
    }

    /** Hero button and player button (HTML `tog`). */
    fun toggle() = QuranAudio.toggle()

    /** HTML rows click: the open surah toggles play / pause, any other surah starts. */
    fun onRow(n: Int) {
        val s = state.value
        if (n == s.surah && s.hasSource) QuranAudio.toggle() else QuranAudio.go(n)
    }

    fun onReciter(i: Int) = QuranAudio.selectReciter(i)

    /** Player bar buttons (HTML `nav(-1)`, `nav(1)`, repeat button). */
    fun onPrev() = QuranAudio.nav(-1)

    fun onNext() = QuranAudio.nav(1)

    fun onRepeat() = QuranAudio.toggleRepeat()

    /** Seek bar of the player bar and the Home wave bar: [f] = 0..1 of the open file. The length is read now, never from an old screen state. */
    fun onSeekFraction(f: Float) {
        val d = QuranAudio.progress.value.durationMs
        if (d > 0) QuranAudio.seekTo((f.coerceIn(0f, 1f) * d).toInt())
    }

    /** Key of the length of surah [n] with the reciter that is selected now (never asks the API, safe while drawing). */
    fun durationKey(n: Int): String = AudioDurations.key(QuranAudio.peekUrls(n).firstOrNull())

    /** A row came into view / left the view (HTML IntersectionObserver). */
    fun needDuration(n: Int) {
        QuranAudio.urlsFor(n).firstOrNull()?.let { AudioDurations.request(it) }
    }

    fun dropDuration(key: String) = AudioDurations.cancel(key)

    /** The address behind the "⋮" button of a row (HTML `window.open(urls(n)[0])`). */
    fun fileUrl(n: Int): String? = QuranAudio.urlsFor(n).firstOrNull()

    /**
     * Android 13+: the recitation notification (lock-screen buttons) needs the notifications permission. True once, the
     * first time it is missing; the screen then shows the system question. Playing never waits for the answer.
     */
    fun shouldAskNotifications(): Boolean {
        val a = getApplication<Application>()
        if (!Notifications.needsRuntimePermission || Notifications.isEnabled(a)) return false
        val sp = a.getSharedPreferences("quran_audio", android.content.Context.MODE_PRIVATE)
        if (sp.getBoolean("notif_asked", false)) return false
        sp.edit().putBoolean("notif_asked", true).apply()
        return true
    }

    // ---------------------------------------------------------------- Home player

    fun onShuffle() = QuranAudio.toggleShuffle()

    fun onSpeed() = QuranAudio.cycleSpeed()

    /** HTML `hpFav` click. Returns the toast text, in Bengali like the rest of the app. */
    fun onFavorite(): String = AppLang.s(
        if (QuranAudio.toggleFavorite()) R.string.toast_fav_added else R.string.toast_fav_removed,
    )

    /** HTML `hpMark` click. Returns the toast text, in Bengali like the rest of the app. */
    fun onMark(): String = AppLang.s(
        if (QuranAudio.toggleMark()) R.string.toast_bm_saved else R.string.toast_bm_removed,
    )
}
