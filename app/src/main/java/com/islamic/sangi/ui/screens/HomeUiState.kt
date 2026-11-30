package com.islamic.sangi.ui.screens

import androidx.compose.runtime.Immutable

/** Everything the Home screen shows. Real values come from the Prayer/Audio logic in later steps. */
data class HomeUiState(
    // Placeholders only: AppNav always fills these from the Prayer / Quran / Audio logic (texts live in strings.xml).
    val nextName: String = "",
    val nextTime: String = "",
    val nextLeft: String = "--:--:--",
    val lastRead: String = "",
    val playerSurah: String = "",
    val playerReciter: String = "",
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Float = 0f,          // 0..1
    val currentTime: String = "00:00",
    val durationTime: String = "--:--",
    val bookmarked: Boolean = false,
    val favorite: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
    val speed: String = "1.0x",
)

/** Build once with `remember` (a new instance every time would stop Compose from skipping the Home sections). */
@Immutable
class HomeActions(
    val onNavigate: (route: String) -> Unit = {},
    val onSearch: (query: String) -> Unit = {},
    val onVoiceSearch: () -> Unit = {},
    val onSearchTab: (tab: String) -> Unit = {},     // surah | ayah | juz | word
    val onLastRead: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onPrev: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onShuffle: () -> Unit = {},
    val onRepeat: () -> Unit = {},
    val onSpeed: () -> Unit = {},
    /** Returns the toast text (HTML hpMark click: saved / removed, in the app language). */
    val onBookmark: () -> String = { "" },
    /** Returns the toast text (HTML hpFav click: added / removed, in the app language). */
    val onFavorite: () -> String = { "" },
    val onSeek: (fraction: Float) -> Unit = {},
)
