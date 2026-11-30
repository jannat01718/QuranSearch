package com.islamic.sangi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.islamic.sangi.logic.VoiceQuery
import com.islamic.sangi.ui.components.VoiceFab
import com.islamic.sangi.ui.components.VoiceSearchSheet
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.res.stringResource
import com.islamic.sangi.R
import com.islamic.sangi.logic.AdhanSoundViewModel
import com.islamic.sangi.logic.AdhanViewModel
import com.islamic.sangi.ui.screens.AudioDurations
import com.islamic.sangi.ui.screens.AudioReciters
import com.islamic.sangi.ui.screens.AudioViewModel
import com.islamic.sangi.logic.BookmarksViewModel
import com.islamic.sangi.logic.NamesViewModel
import com.islamic.sangi.logic.Notifications
import com.islamic.sangi.logic.NotificationsViewModel
import com.islamic.sangi.ui.screens.QuranAudio
import com.islamic.sangi.logic.QuranIndex
import com.islamic.sangi.ui.screens.QuranViewModel
import com.islamic.sangi.logic.PrayerViewModel
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.logic.SettingsViewModel
import com.islamic.sangi.logic.TasbeehViewModel
import com.islamic.sangi.logic.ZakatViewModel
import com.islamic.sangi.logic.sizeZoom
import com.islamic.sangi.ui.components.LocalSizeZoom
import com.islamic.sangi.ui.screens.AdhanActions
import com.islamic.sangi.ui.screens.AdhanScreen
import com.islamic.sangi.ui.screens.AdhanSoundActions
import com.islamic.sangi.ui.screens.AdhanSoundScreen
import com.islamic.sangi.ui.screens.AudioActions
import com.islamic.sangi.ui.screens.AudioScreen
import com.islamic.sangi.ui.screens.BookmarksActions
import com.islamic.sangi.ui.screens.BookmarksScreen
import com.islamic.sangi.ui.screens.HomeActions
import com.islamic.sangi.ui.screens.HomeScreen
import com.islamic.sangi.ui.screens.HomeUiState
import com.islamic.sangi.ui.screens.NamesActions
import com.islamic.sangi.ui.screens.NamesScreen
import com.islamic.sangi.ui.screens.NotificationsActions
import com.islamic.sangi.ui.screens.NotificationsScreen
import com.islamic.sangi.logic.DuaViewModel
import com.islamic.sangi.logic.MosqueViewModel
import com.islamic.sangi.logic.QiblaViewModel
import com.islamic.sangi.ui.screens.ProfileActions
import com.islamic.sangi.ui.screens.ProfileScreen
import com.islamic.sangi.ui.screens.QiblaActions
import com.islamic.sangi.ui.screens.QiblaScreen
import com.islamic.sangi.ui.screens.PrayerActions
import com.islamic.sangi.ui.screens.PrayerScreen
import com.islamic.sangi.ui.screens.QuranActions
import com.islamic.sangi.ui.screens.QuranScreen
import com.islamic.sangi.ui.screens.ReaderActions
import com.islamic.sangi.ui.screens.ReaderScreen
import com.islamic.sangi.ui.screens.DuaActions
import com.islamic.sangi.ui.screens.DuaReadActions
import com.islamic.sangi.ui.screens.DuaReadScreen
import com.islamic.sangi.ui.screens.DuaScreen
import com.islamic.sangi.ui.screens.MosqueActions
import com.islamic.sangi.ui.screens.MosqueScreen
import com.islamic.sangi.ui.screens.SettingsActions
import com.islamic.sangi.ui.screens.SettingsScreen
import com.islamic.sangi.ui.screens.TasbeehActions
import com.islamic.sangi.ui.screens.TasbeehScreen
import com.islamic.sangi.ui.screens.AboutActions
import com.islamic.sangi.ui.screens.AboutScreen
import com.islamic.sangi.ui.screens.ZakatActions
import com.islamic.sangi.ui.screens.ZakatHistoryActions
import com.islamic.sangi.ui.screens.ZakatHistoryScreen
import com.islamic.sangi.ui.screens.ZakatResultActions
import com.islamic.sangi.ui.screens.ZakatResultScreen
import com.islamic.sangi.ui.screens.ZakatScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The floating mic shows on every page except the readers, where it would cover the text (and where the Quran reader has its own tools). */
private val VoiceFabHiddenRoutes = setOf("quranread", "duaread", "zakatresult")

/** Like the HTML hash router: opening the page you are already on does nothing; "home" returns to the start. */
private fun NavHostController.go(route: String) {
    if (route == currentBackStackEntry?.destination?.route) return
    if (route == "home") popBackStack("home", false) else navigate(route) { launchSingleTop = true }
}

@Composable
fun AppNav(
    nav: NavHostController = rememberNavController(),
    prayerVm: PrayerViewModel = viewModel(),
    settingsVm: SettingsViewModel = viewModel(),
    adhanVm: AdhanViewModel = viewModel(),
    soundVm: AdhanSoundViewModel = viewModel(), // created here so it can repair a missing custom file at app start
    noticesVm: NotificationsViewModel = viewModel(),
    quranVm: QuranViewModel = viewModel(),
    audioVm: AudioViewModel = viewModel(),
    bookmarksVm: BookmarksViewModel = viewModel(),
    namesVm: NamesViewModel = viewModel(),
    qiblaVm: QiblaViewModel = viewModel(),
    mosqueVm: MosqueViewModel = viewModel(),
    duaVm: DuaViewModel = viewModel(),
    tasbeehVm: TasbeehViewModel = viewModel(),
    zakatVm: ZakatViewModel = viewModel(),
    startRoute: String? = null, // set after a language change: the page to open first
) {
    val prayer by prayerVm.state.collectAsStateWithLifecycle()
    val settings by settingsVm.state.collectAsStateWithLifecycle()
    val prefs by settingsVm.prefs.collectAsStateWithLifecycle()
    val adhan by adhanVm.state.collectAsStateWithLifecycle()
    val sound by soundVm.state.collectAsStateWithLifecycle()
    val notices by noticesVm.state.collectAsStateWithLifecycle()
    val quran by quranVm.state.collectAsStateWithLifecycle()
    val quranScroll by quranVm.listScroll.collectAsStateWithLifecycle()
    val quranInput by quranVm.input.collectAsStateWithLifecycle()
    val quranHistory by quranVm.history.collectAsStateWithLifecycle()
    val lastRead by quranVm.lastReadLabel.collectAsStateWithLifecycle()
    val audio by audioVm.state.collectAsStateWithLifecycle()
    // Android 13+: ask once for the notification permission when a recitation starts (lock-screen buttons need it)
    val askNotif = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    val afterPlay: () -> Unit = { if (audioVm.shouldAskNotifications()) askNotif.launch(Notifications.PERMISSION) }
    val audioExpanded by audioVm.expanded.collectAsStateWithLifecycle()
    // HTML #vsSheet: the voice search sheet (opened by the floating mic or the Home mic)
    var showVoice by rememberSaveable { mutableStateOf(false) } // survives a screen rotation
    // Built once: a new HomeActions every recomposition would force the whole Home page to redraw on every tick.
    val homeActions = remember(nav, audioVm, quranVm) {
        HomeActions(
            onNavigate = nav::go,
            onVoiceSearch = { showVoice = true },
            onLastRead = { quranVm.openLast(); nav.go("quranread") },
            // HTML homeQ(tab, q): the Home search opens the Quran page with that tab and text
            onSearch = { q -> quranVm.startFromHome("surah", q, focus = false); nav.go("quran") },
            onSearchTab = { t ->
                // the "ayah" chip is the Surah pill with the cursor in the box
                quranVm.startFromHome(if (t == "ayah") "surah" else t, "", focus = t == "ayah")
                nav.go("quran")
            },
            onPlayPause = { audioVm.toggle(); afterPlay() },
            onPrev = audioVm::onPrev,
            onNext = audioVm::onNext,
            onShuffle = audioVm::onShuffle,
            onRepeat = audioVm::onRepeat,
            onSpeed = audioVm::onSpeed,
            onBookmark = audioVm::onMark,
            onFavorite = audioVm::onFavorite,
            onSeek = audioVm::onSeekFraction,
        )
    }
    // HTML page hooks of the Quran pages (see QuranViewModel.onRoute)
    val routeNow = nav.currentBackStackEntryAsState().value?.destination?.route
    // routeNow is null for the very first frame: keep the last known route so the mic does not blink at app start
    var route by remember { mutableStateOf(routeNow ?: "home") }
    if (routeNow != null && routeNow != route) route = routeNow
    LaunchedEffect(route) { quranVm.onRoute(route); duaVm.onRoute(route) }
    // After a language change the app restarts; open the page where the person was (Settings)
    LaunchedEffect(startRoute) { if (startRoute != null) nav.go(startRoute) }
    // HTML html[data-size] main { zoom }: screens opt in with MainZoom { } around their scrolling body.
    CompositionLocalProvider(LocalSizeZoom provides sizeZoom(prefs.size)) {
        Box(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = "home") {
            composable("home") {
                // The Home mini player (collected here, so only the Home screen redraws while it plays)
                val audioProgress by audioVm.progress.collectAsStateWithLifecycle()
                val audioDurations by audioVm.durations.collectAsStateWithLifecycle()
                val d = audioProgress.durationMs
                val t = audioProgress.positionMs
                val cantPlay = stringResource(R.string.aq_cant_play)
                val surahTitle = stringResource(R.string.player_surah_fmt, QuranIndex.names.getOrNull(audio.surah - 1).orEmpty())
                HomeScreen(
                    state = HomeUiState(
                        nextName = prayer.nextName, nextTime = prayer.nextTime, nextLeft = prayer.nextLeft, lastRead = lastRead,
                        playerSurah = surahTitle,
                        playerReciter = if (audio.bad) cantPlay else AudioReciters.all.getOrNull(audio.reciter)?.name.orEmpty(),
                        isPlaying = audio.playing,
                        isLoading = audio.loading,
                        progress = if (d > 0) (t.toFloat() / d).coerceIn(0f, 1f) else 0f,
                        currentTime = AudioDurations.fmt(t),
                        durationTime = if (d > 0) AudioDurations.fmt(d) else (audioDurations[audioVm.durationKey(audio.surah)] ?: "--:--"),
                        bookmarked = audio.mark?.let { it.n == audio.surah && it.r == audio.reciter } ?: false,
                        favorite = audio.surah in audio.favorites,
                        shuffle = audio.shuffle,
                        repeat = audio.repeat,
                        speed = QuranAudio.speedLabel(audio.speed),
                    ),
                    actions = homeActions,
                )
            }
            composable("prayer") {
                PrayerScreen(prayer, PrayerActions(onNavigate = nav::go, onIqama = prayerVm::cycleIqama))
            }
            composable("settings") {
                SettingsScreen(
                    settings,
                    SettingsActions(
                        onNavigate = nav::go,
                        onCycleMethod = settingsVm::cycleMethod,
                        onCycleAsr = settingsVm::cycleAsr,
                        onCycleAppearance = settingsVm::cycleTheme,
                        onCycleSize = settingsVm::cycleSize,
                        onSetLanguage = { activity, code -> AppLang.change(activity, code, "settings") },
                        onSetLocation = settingsVm::setLocation,
                    ),
                )
            }
            composable("adhan") {
                AdhanScreen(
                    adhan,
                    AdhanActions(
                        onNavigate = nav::go,
                        onSetNotify = adhanVm::setNotify,
                        onToggleRemind = adhanVm::toggleRemind,
                        onCycleLead = adhanVm::cycleLead,
                        onToggleVibrate = adhanVm::toggleVibrate,
                        onTogglePray = adhanVm::togglePray,
                        onStopSound = adhanVm::stopSound,
                    ),
                )
            }
            composable("adhansound") {
                AdhanSoundScreen(
                    sound,
                    soundVm.messages,
                    AdhanSoundActions(
                        onNavigate = nav::go,
                        onSelect = soundVm::select,
                        onFile = soundVm::onFileChosen,
                    ),
                )
            }
            composable("quran") {
                QuranScreen(
                    quran,
                    QuranActions(
                        onNavigate = nav::go,
                        onTab = quranVm::setTab,
                        onQuery = quranVm::setQuery,
                        onOpen = { s, a -> quranVm.open(s, a); nav.go("quranread") },
                        consumeFocus = quranVm::consumeFocus,
                        onMore = quranVm::more,
                        onSuggest = quranVm::suggest,
                        onHistoryClear = quranVm::clearHistory,
                        onTopicMore = quranVm::topicMore,
                        onWordType = quranVm::setWordType,
                        onWordSort = quranVm::setWordSort,
                        onWordsMore = quranVm::wordsMore,
                        onWord = quranVm::pickWord,
                        onScrolled = quranVm::onListScrolled,
                        onScrollRestored = quranVm::listScrollDone,
                    ),
                    restorePos = quranScroll,
                    input = quranInput,
                    history = quranHistory,
                )
            }
            composable("quranread") {
                // collected here so that only the reader redraws when its state changes
                val reader by quranVm.reader.collectAsStateWithLifecycle()
                ReaderScreen(
                    reader,
                    ReaderActions(
                        onNavigate = nav::go,
                        // HTML back button: show("quran"); the Quran page is usually right under the reader
                        onBack = {
                            if (reader.fromBookmarks) {
                                // HTML bmBack: show("bookmarks")
                                if (!nav.popBackStack("bookmarks", false)) {
                                    nav.navigate("bookmarks") { popUpTo("quranread") { inclusive = true } }
                                }
                            } else if (!nav.popBackStack("quran", false)) {
                                nav.navigate("quran") { popUpTo("quranread") { inclusive = true } }
                            }
                        },
                        onStep = quranVm::step,
                        consumeScroll = quranVm::consumeReaderScroll,
                        onMark = quranVm::markLast,
                        onTafsir = quranVm::toggleTafsir,
                        onBookmark = quranVm::toggleBookmark,
                    ),
                )
            }
            composable("audio") {
                // progress / durations are collected inside the screen, so only the bar and the rows redraw while playing
                AudioScreen(
                    audio,
                    audioExpanded,
                    audioVm.progress,
                    audioVm.durations,
                    AudioActions(
                        onNavigate = nav::go,
                        onToggle = { audioVm.toggle(); afterPlay() },
                        onReciter = audioVm::onReciter,
                        onRow = { n -> audioVm.onRow(n); afterPlay() },
                        onToggleAll = audioVm::toggleExpanded,
                        fileUrl = audioVm::fileUrl,
                        onPrev = audioVm::onPrev,
                        onNext = audioVm::onNext,
                        onRepeat = audioVm::onRepeat,
                        onSeekFraction = audioVm::onSeekFraction,
                        durationKey = audioVm::durationKey,
                        onNeedDuration = audioVm::needDuration,
                        onDropDuration = audioVm::dropDuration,
                    ),
                )
            }
            composable("bookmarks") {
                val bm by bookmarksVm.state.collectAsStateWithLifecycle()
                BookmarksScreen(
                    bm,
                    BookmarksActions(
                        onNavigate = nav::go,
                        onSort = bookmarksVm::toggleOrder,
                        onClear = bookmarksVm::clearAll,
                        onRemove = bookmarksVm::remove,
                        onUndo = bookmarksVm::undo,
                        onOpen = { s, a -> quranVm.openFromBookmark(s, a); nav.go("quranread") },
                        onOpenDua = { id -> duaVm.openFromBookmarks(id); nav.go("duaread") },
                    ),
                )
            }
            composable("names") {
                val names by namesVm.state.collectAsStateWithLifecycle()
                val namesInput by namesVm.input.collectAsStateWithLifecycle()
                NamesScreen(
                    names,
                    namesInput,
                    namesVm.message,
                    NamesActions(
                        onNavigate = nav::go,
                        onQuery = namesVm::setQuery,
                        onFilter = namesVm::setFilter,
                        onToggle = namesVm::toggle,
                        onReset = namesVm::reset,
                        onMessageShown = namesVm::messageShown,
                    ),
                )
            }
            composable("qibla") {
                val qibla by qiblaVm.state.collectAsStateWithLifecycle()
                // Built once: the state ticks ~30x per second while the compass is live.
                val qiblaActions = remember(nav, qiblaVm) {
                    QiblaActions(
                        onNavigate = nav::go,
                        onEnable = qiblaVm::enable,
                        onAuto = qiblaVm::autoStart,
                        onCalibrate = qiblaVm::showCalibrateTip,
                        onDisplay = qiblaVm::setDisplay,
                        onAttach = qiblaVm::attach,
                        onDetach = qiblaVm::detach,
                    )
                }
                QiblaScreen(qibla, qiblaActions)
            }
            composable("profile") {
                ProfileScreen(
                    lastRead,
                    ProfileActions(
                        onNavigate = nav::go,
                        onOpenLast = { quranVm.openLast(); nav.go("quranread") },
                    ),
                )
            }
            composable("mosque") {
                val mosque by mosqueVm.state.collectAsStateWithLifecycle()
                val mosqueInput by mosqueVm.input.collectAsStateWithLifecycle()
                // built once: a new MosqueActions on every key stroke would make every list row recompose
                val mosqueActions = remember(nav, mosqueVm) {
                    MosqueActions(
                        onNavigate = nav::go,
                        onInput = mosqueVm::setInput,
                        onSearch = mosqueVm::search,
                        onChip = mosqueVm::toggleFilter,
                        onNear = mosqueVm::nearTapped,
                        onLocate = mosqueVm::locate,
                        onPermissionDenied = mosqueVm::permissionDenied,
                        onRow = mosqueVm::rowTapped,
                        onEventShown = mosqueVm::eventShown,
                        onFocusConsumed = mosqueVm::focusConsumed,
                    )
                }
                MosqueScreen(mosque, mosqueInput, mosqueVm.event, mosqueActions)
            }
            composable("dua") {
                val dua by duaVm.state.collectAsStateWithLifecycle()
                DuaScreen(
                    dua,
                    duaVm.tabs,
                    DuaActions(
                        onNavigate = nav::go,
                        onTab = duaVm::setCat,
                        onOpen = { id -> duaVm.open(id); nav.go("duaread") },
                    ),
                )
            }
            composable("duaread") {
                val reader by duaVm.reader.collectAsStateWithLifecycle()
                val r = reader
                if (r == null) {
                    // HTML hooks.duaread: no dua chosen yet -> show the list
                    LaunchedEffect(Unit) { nav.go("dua") }
                } else {
                    DuaReadScreen(
                        r,
                        DuaReadActions(
                            onNavigate = nav::go,
                            onBack = {
                                // HTML show(duaBack ? "bookmarks" : "dua")
                                val target = if (r.fromBookmarks) "bookmarks" else "dua"
                                if (!nav.popBackStack(target, false)) nav.navigate(target) { popUpTo("duaread") { inclusive = true } }
                            },
                            onStep = duaVm::step,
                            onBookmark = duaVm::toggleBookmark,
                        ),
                    )
                }
            }
            composable("tasbeeh") {
                val ts by tasbeehVm.state.collectAsStateWithLifecycle()
                TasbeehScreen(
                    ts,
                    TasbeehActions(
                        onNavigate = nav::go,
                        onCount = tasbeehVm::count,
                        onDhikr = tasbeehVm::setDhikr,
                        onGoal = tasbeehVm::setGoal,
                        onReset = tasbeehVm::reset,
                        onUndo = tasbeehVm::undo,
                        onShow = tasbeehVm::onShow,
                        onVibrate = tasbeehVm::setVibrate,
                        onVolume = tasbeehVm::setVolume,
                    ),
                )
            }
            composable("notifications") {
                NotificationsScreen(
                    notices,
                    NotificationsActions(onNavigate = nav::go, onClear = noticesVm::clear, onShow = noticesVm::refresh),
                )
            }
            composable("zakat") {
                val zs by zakatVm.state.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { zakatVm.onShow() }
                ZakatScreen(
                    zs,
                    ZakatActions(
                        onNavigate = nav::go,
                        onToggleRow = zakatVm::toggleRow,
                        onMoney = zakatVm::setMoney,
                        onGoldPrice = zakatVm::setGoldPrice,
                        onSilverPrice = zakatVm::setSilverPrice,
                        onPriceUnit = zakatVm::setPriceUnit,
                        onStandard = zakatVm::setStandard,
                        onGold = zakatVm::setGold,
                        onSilver = zakatVm::setSilver,
                        onAddGold = zakatVm::addGold,
                        onAddSilver = zakatVm::addSilver,
                        onDeleteGold = zakatVm::deleteGold,
                        onDeleteSilver = zakatVm::deleteSilver,
                        onClear = zakatVm::clearAll,
                        onGo = zakatVm::go,
                    ),
                )
            }
            composable("zakatresult") {
                val rep by zakatVm.report.collectAsStateWithLifecycle()
                // HTML hooks.zakatresult: no calculation yet -> back to #zakat
                LaunchedEffect(Unit) { if (zakatVm.resultMissing()) nav.go("zakat") }
                ZakatResultScreen(
                    rep,
                    ZakatResultActions(
                        onNavigate = nav::go,
                        onBack = { if (!nav.popBackStack("zakat", false)) nav.go("zakat") },
                        onSave = zakatVm::saveReport,
                    ),
                )
            }
            composable("zakathistory") {
                val hs by zakatVm.history.collectAsStateWithLifecycle()
                ZakatHistoryScreen(
                    hs,
                    ZakatHistoryActions(
                        onNavigate = nav::go,
                        onBack = { if (!nav.popBackStack("zakat", false)) nav.go("zakat") },
                        onDelete = zakatVm::deleteHist,
                        onClear = zakatVm::clearHist,
                    ),
                )
            }
            composable("about") {
                AboutScreen(AboutActions(onNavigate = nav::go))
            }
        }
        // The floating mic: on every main page, faded in/out with the page transition, hidden while the sheet or the keyboard is open
        val imeUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        AnimatedVisibility(
            visible = route !in VoiceFabHiddenRoutes && !showVoice && !imeUp,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 86.dp),
            enter = fadeIn(tween(220, delayMillis = 120)),
            exit = fadeOut(tween(120)),
        ) {
            VoiceFab(onClick = { showVoice = true })
        }
        if (showVoice) {
            VoiceSearchSheet(
                onDismiss = { showVoice = false },
                // HTML submit(): close the sheet, then runSearch(q) opens the Quran page with the best candidate
                // the engine's other guesses are tried after the spoken text; then the Quran page opens at once
                onSubmit = { q, alts ->
                    showVoice = false
                    quranVm.voiceSearch((VoiceQuery.candidates(q) + alts.flatMap { VoiceQuery.candidates(it).take(2) }).distinct())
                    nav.go("quran")
                },
            )
        }
        }
    }
}
