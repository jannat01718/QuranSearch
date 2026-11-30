package com.islamic.sangi.logic

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the Notification Sound page shows: which radio is on, and the subtitle data of "My adhan file". */
data class SoundUiState(
    val selected: String = "adhan", // adhan | default | bell | custom | silent
    val hasCustom: Boolean = false,
    val fileName: String = "",
)

/** The toasts of the file handler. The screen turns them into Bengali text. */
enum class SoundMessage { TooBig, NotAudio, SaveFailed }

/**
 * Logic of the Adhan Sound page.
 * Created once in AppNav, so the check at the start (below) runs when the app opens.
 */
class AdhanSoundViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    private val alerts: StateFlow<AlertPrefs> =
        repo.alerts.stateIn(viewModelScope, SharingStarted.Eagerly, repo.alertsNow())
    private val hasCustom = MutableStateFlow(AdhanPlayer.hasCustom(app))

    val state: StateFlow<SoundUiState> = combine(alerts, hasCustom) { a, h -> SoundUiState(a.sound, h, a.fileName) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SoundUiState(alerts.value.sound, hasCustom.value, alerts.value.fileName))

    private val _messages = MutableSharedFlow<SoundMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SoundMessage> = _messages.asSharedFlow()

    private var saving: Job? = null

    init {
        // render the two built-in tones once in the background, so the first tap plays without a hiccup
        viewModelScope.launch(Dispatchers.Default) {
            ToneSynth.pcm("chime")
            ToneSynth.pcm("bell")
        }
        // "custom" is selected but no file is saved any more -> back to the built-in adhan
        viewModelScope.launch {
            if (alerts.value.sound == "custom" && !hasCustom.value) repo.updateAlerts { it.copy(sound = "adhan") }
        }
    }

    /**
     * Tap on a row. [id] is the row: default | bell | custom | silent | pick.
     * [openPicker] opens the system file chooser.
     */
    fun select(id: String, openPicker: () -> Unit) {
        // "Choose audio file…", or "My adhan file" while no file is saved yet: choose a file
        if (id == "pick" || (id == "custom" && !hasCustom.value)) {
            openPicker()
            return
        }
        // tapping the adhan / "My adhan file" row while it is playing only stops it
        if ((id == "custom" || id == "adhan") && state.value.selected == id && AdhanPlayer.playing.value) {
            AdhanPlayer.stop()
            return
        }
        viewModelScope.launch { repo.updateAlerts { it.copy(sound = id) } }
        AdhanPlayer.stop()
        if (id != "silent") AdhanPlayer.play(app, id)
    }

    /** Result of the system file chooser; null = the person cancelled. */
    fun onFileChosen(uri: Uri?) {
        if (uri == null) return
        if (saving?.isActive == true) return
        saving = viewModelScope.launch {
            when (val r = withContext(Dispatchers.IO) { AdhanFiles.importCustom(app, uri) }) {
                ImportResult.TooBig -> _messages.tryEmit(SoundMessage.TooBig)
                ImportResult.NotAudio -> _messages.tryEmit(SoundMessage.NotAudio)
                ImportResult.Failed -> _messages.tryEmit(SoundMessage.SaveFailed)
                is ImportResult.Saved -> {
                    // remember the file name, select "custom", save, then play it
                    AdhanPlayer.stop()
                    hasCustom.value = AdhanPlayer.hasCustom(app)
                    repo.updateAlerts { it.copy(sound = "custom", fileName = r.name) }
                    AdhanPlayer.play(app, "custom")
                }
            }
        }
    }
}
