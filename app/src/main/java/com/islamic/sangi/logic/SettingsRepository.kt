package com.islamic.sangi.logic

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

/** HTML `cfg.size` / `cfg.theme` (the display part of cfg). size: small|medium|large, theme: light|dark|auto. */
data class AppPrefs(val size: String = "medium", val theme: String = "light")

/** HTML cfg.remind / lead / vibrate / sound / pray (the Adhan page). `notify` itself lives in [PrayerSettings]. */
data class AlertPrefs(
    val remind: Boolean = false,
    val lead: Int = 10,
    val vibrate: Boolean = true,
    val sound: String = "adhan", // adhan | default | bell | custom | silent
    val pray: Map<String, Boolean> = PRAYER_KEYS.associateWith { true },
    val fileName: String = "", // HTML cfg.fileName: name of the person's own adhan file (empty = unknown)
)

val LEADS = listOf(5, 10, 15, 20, 30)
val SOUND_KEYS = listOf("adhan", "default", "bell", "custom", "silent")

val SIZE_KEYS = listOf("small", "medium", "large")
val THEME_KEYS = listOf("light", "dark", "auto")
val ASR_KEYS = listOf("auto", "hanafi", "shafi") // order of the HTML asr() action

/** HTML `html[data-size=...] main { zoom }`. */
fun sizeZoom(size: String) = when (size) { "small" -> 0.92f; "large" -> 1.1f; else -> 1f }

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * The HTML keeps cfg in localStorage ("ic:cfg") and the location in "ic:loc"; this is the same data in a
 * Preferences DataStore. One file for everything, so Home, Prayer and Settings read a single source.
 */
class SettingsRepository private constructor(private val ds: DataStore<Preferences>) {

    private object K {
        val method = stringPreferencesKey("method")
        val asr = stringPreferencesKey("asr")
        val notify = booleanPreferencesKey("notify")
        val iqama = stringPreferencesKey("iqama") // "fajr=20,dhuhr=15,..."
        val lat = doublePreferencesKey("loc_lat")
        val lon = doublePreferencesKey("loc_lon")
        val label = stringPreferencesKey("loc_label")
        val tz = doublePreferencesKey("loc_tz") // absent = use the device offset
        val remind = booleanPreferencesKey("remind")
        val lead = intPreferencesKey("lead")
        val vibrate = booleanPreferencesKey("vibrate")
        val sound = stringPreferencesKey("sound")
        val fileName = stringPreferencesKey("sound_file_name")
        val pray = stringPreferencesKey("pray") // "fajr=1,dhuhr=0,..."
        val size = stringPreferencesKey("size")
        val theme = stringPreferencesKey("theme")
    }

    private val data: Flow<Preferences> = ds.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    /**
     * Latest settings as a plain value, for the first frame of a ViewModel (no blocking read on the main thread).
     * [keepSnapshot] fills it from [IslamicSangiApp]; until the first read finishes these return the defaults and the
     * ViewModel's own flow corrects them a moment later.
     */
    fun prayerNow(): PrayerSettings = (snapshot ?: emptyPreferences()).toPrayer()
    fun alertsNow(): AlertPrefs = (snapshot ?: emptyPreferences()).toAlerts()
    fun appNow(): AppPrefs = (snapshot ?: emptyPreferences()).toApp()

    /** Never returns: keeps [snapshot] equal to the saved settings. Run it once, in an application-wide scope. */
    suspend fun keepSnapshot() { data.collect { snapshot = it } }

    val prayer: Flow<PrayerSettings> = data.map { it.toPrayer() }.distinctUntilChanged()
    val app: Flow<AppPrefs> = data.map { it.toApp() }.distinctUntilChanged()
    val alerts: Flow<AlertPrefs> = data.map { it.toAlerts() }.distinctUntilChanged()

    /**
     * Prayer + alert settings for the alarm logic. Unlike [prayer] / [alerts], a failed read is NOT turned into default
     * settings (default = "Adhan off" would cancel the alarm); the read is retried every 5 seconds instead.
     */
    val alarmState: Flow<Pair<PrayerSettings, AlertPrefs>> = ds.data
        .map { it.toPrayer() to it.toAlerts() }
        .distinctUntilChanged()
        .retryWhen { cause, _ -> if (cause is IOException) { delay(5_000); true } else false }

    /** One strict read for the alarm receiver: throws IOException when the file cannot be read. */
    suspend fun readStrict(): Pair<PrayerSettings, AlertPrefs> {
        val p = ds.data.first()
        return p.toPrayer() to p.toAlerts()
    }

    /** HTML notify action: turning Adhan off also turns the reminders off (cfg.remind = false). One atomic edit. */
    suspend fun setNotify(on: Boolean) {
        ds.edit { p ->
            p[K.notify] = on
            if (!on) p[K.remind] = false
        }
    }

    suspend fun updateAlerts(change: (AlertPrefs) -> AlertPrefs) {
        ds.edit { p ->
            val n = change(p.toAlerts())
            p[K.remind] = n.remind
            p[K.lead] = n.lead
            p[K.vibrate] = n.vibrate
            p[K.sound] = n.sound
            if (n.fileName.isBlank()) p.remove(K.fileName) else p[K.fileName] = n.fileName
            p[K.pray] = PRAYER_KEYS.joinToString(",") { "$it=${if (n.pray[it] != false) 1 else 0}" }
        }
    }

    /** Reads the current value, applies [change] and writes it back in one atomic edit. */
    suspend fun updatePrayer(change: (PrayerSettings) -> PrayerSettings) {
        ds.edit { p -> p.putPrayer(change(p.toPrayer())) }
    }

    suspend fun updateApp(change: (AppPrefs) -> AppPrefs) {
        ds.edit { p ->
            val n = change(p.toApp())
            p[K.size] = n.size
            p[K.theme] = n.theme
        }
    }

    private fun Preferences.toPrayer(): PrayerSettings {
        val lat = this[K.lat]
        val lon = this[K.lon]
        val loc = if (lat != null && lon != null) {
            PrayerLocation(lat, lon, this[K.label] ?: DEFAULT_LOC.label, this[K.tz])
        } else DEFAULT_LOC
        return PrayerSettings(
            method = this[K.method]?.takeIf { it in PT.METHODS } ?: "karachi",
            asr = this[K.asr]?.takeIf { it in ASR_KEYS } ?: "auto",
            notify = this[K.notify] ?: false,
            iqama = decodeIqama(this[K.iqama]),
            location = loc,
        )
    }

    private fun Preferences.toAlerts(): AlertPrefs {
        val off = (this[K.pray] ?: "").split(",").mapNotNull { part ->
            val kv = part.split("=", limit = 2)
            if (kv.size == 2 && kv[0] in PRAYER_KEYS && kv[1] == "0") kv[0] else null
        }.toSet()
        return AlertPrefs(
            // HTML load: `if (!cfg.notify) cfg.remind = false`
            remind = (this[K.remind] ?: false) && (this[K.notify] ?: false),
            lead = this[K.lead]?.takeIf { it in LEADS } ?: 10,
            vibrate = this[K.vibrate] ?: true,
            sound = this[K.sound]?.takeIf { it in SOUND_KEYS } ?: "adhan",
            pray = PRAYER_KEYS.associateWith { it !in off },
            fileName = this[K.fileName] ?: "",
        )
    }

    private fun Preferences.toApp() = AppPrefs(
        size = this[K.size]?.takeIf { it in SIZE_KEYS } ?: "medium",
        theme = this[K.theme]?.takeIf { it in THEME_KEYS } ?: "light",
    )

    private fun androidx.datastore.preferences.core.MutablePreferences.putPrayer(s: PrayerSettings) {
        this[K.method] = s.method
        this[K.asr] = s.asr
        this[K.notify] = s.notify
        this[K.iqama] = PRAYER_KEYS.joinToString(",") { "$it=${s.iqama[it] ?: IQAMA_DEFAULT.getValue(it)}" }
        this[K.lat] = s.location.lat
        this[K.lon] = s.location.lon
        this[K.label] = s.location.label
        val tz = s.location.tz
        if (tz != null) this[K.tz] = tz else remove(K.tz)
    }

    private fun decodeIqama(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return IQAMA_DEFAULT
        val read = raw.split(",").mapNotNull { part ->
            val (k, v) = part.split("=", limit = 2).let { it.getOrNull(0) to it.getOrNull(1)?.toIntOrNull() }
            if (k != null && v != null && k in IQAMA_DEFAULT) k to v else null
        }.toMap()
        return IQAMA_DEFAULT + read
    }

    companion object {
        @Volatile private var snapshot: Preferences? = null

        fun get(context: Context) = SettingsRepository(context.applicationContext.settingsStore)
    }
}
