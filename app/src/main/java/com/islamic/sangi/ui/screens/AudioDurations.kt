package com.islamic.sangi.ui.screens

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

// ======================================================================
// AudioDurations
// ======================================================================
/**
 * The length ("12:34") shown in every surah row. Android side of the HTML `D` object, `dk()`, `dur()`, `dload()`, `dnext()`
 * and `dsave()` in js/14-quran-audio.js.
 *
 *  - [map]: key = address without "https://" and ".mp3" (HTML `dk`), value = text. Saved in SharedPreferences "quran_audio"
 *    (key "dur"), at most 1.5 s after the last change (HTML `dsave`).
 *  - A row that is on the screen calls [request]; a row that leaves the screen calls [cancel]. The newest request is served
 *    first (HTML `dq.pop()`).
 *  - Reading a length opens the remote file, and that native call cannot be interrupted. So the reads run on a pool of
 *    exactly [PARALLEL] threads: a slow server can block at most those two threads, never pile up more of them, and it can
 *    never take the bandwidth away from the recitation that is playing.
 *  - Lengths are read only on an unmetered connection (Wi-Fi). On mobile data a row shows "--:--" until its surah has been
 *    opened once (the player stores the length then, see [put]).
 *  - A file that could not be read is not asked again for [RETRY_MS].
 *
 * Main thread only (UI and [QuranAudio] call it from there); the file is read on the pool and the answer comes back to main.
 */
object AudioDurations {
    private const val PREFS = "quran_audio"
    private const val KEY = "dur"
    private const val PARALLEL = 2
    private const val RETRY_MS = 5 * 60_000L

    private val scheme = Regex("^https?://")
    private val ext = Regex("\\.mp3$")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val pool = Executors.newFixedThreadPool(PARALLEL) { r ->
        Thread(r, "aq-duration").apply { isDaemon = true }
    }

    private val _map = MutableStateFlow<Map<String, String>>(emptyMap())
    val map: StateFlow<Map<String, String>> = _map.asStateFlow()

    private var app: Context? = null
    private val queue = ArrayList<String>()
    private val failedAt = HashMap<String, Long>()
    private var active = 0
    private var saveJob: Job? = null

    /** Reads the saved lengths. Safe to call more than once. */
    fun attach(c: Context) {
        if (app != null) return
        val a = c.applicationContext
        app = a
        try {
            val o = JSONObject(a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}")
            val m = HashMap<String, String>()
            for (k in o.keys()) {
                val v = o.optString(k, "")
                if (v.isNotEmpty() && v.length <= 9) m[k] = v
            }
            _map.value = m
        } catch (e: Exception) {
            // a damaged value is ignored, like the HTML store.get fallback
            Log.w("QuranAudio", "saved lengths are damaged and ignored", e)
        }
    }

    /** HTML `dk(u)`. An empty text means "this reciter has no address for the surah". */
    fun key(url: String?): String = if (url.isNullOrEmpty()) "" else url.replace(scheme, "").replace(ext, "")

    /** HTML `fmt(s)` for a length in milliseconds: "mm:ss", or "h:mm:ss" from one hour. Never String.format (other digits). */
    fun fmt(ms: Int): String {
        if (ms < 0) return "--:--"
        val s = ms / 1000
        val h = s / 3600
        val m = s % 3600 / 60
        val c = s % 60
        return (if (h > 0) "$h:" else "") + m.toString().padStart(2, '0') + ":" + c.toString().padStart(2, '0')
    }

    /** A row wants the length of [url]. Nothing happens when it is known, was tried a moment ago, or the network is metered. */
    fun request(url: String) {
        val k = key(url)
        if (k.isEmpty() || _map.value.containsKey(k) || recentlyFailed(k) || isMetered()) return
        if (!queue.contains(url)) queue.add(url)
        pump()
    }

    /** The row left the screen: a file that is still waiting is dropped (one that is being read is finished). */
    fun cancel(key: String) {
        queue.removeAll { key(it) == key }
    }

    /** Stores a length found by the player itself (the file that was opened), which costs no extra download. */
    fun put(key: String, text: String) {
        if (key.isEmpty() || _map.value[key] == text) return
        _map.update { it + (key to text) }
        failedAt.remove(key)
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(1500L)
            persist()
        }
    }

    private fun persist() {
        val o = JSONObject()
        for ((k, v) in _map.value) o.put(k, v)
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString(KEY, o.toString())?.apply()
    }

    private fun recentlyFailed(key: String): Boolean {
        val t = failedAt[key] ?: return false
        return SystemClock.elapsedRealtime() - t < RETRY_MS
    }

    private fun isMetered(): Boolean {
        val a = app ?: return true
        return try {
            (a.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).isActiveNetworkMetered
        } catch (e: Exception) {
            true // unknown network: do not spend the person's data
        }
    }

    private fun pump() {
        while (active < PARALLEL && queue.isNotEmpty()) {
            val u = queue.removeAt(queue.size - 1) // newest first, like dq.pop()
            if (_map.value.containsKey(key(u))) continue
            load(u)
        }
    }

    private fun load(url: String) {
        active++
        pool.execute {
            val ms = probe(url)
            scope.launch {
                active--
                if (ms > 0) put(key(url), fmt(ms)) else failedAt[key(url)] = SystemClock.elapsedRealtime()
                pump()
            }
        }
    }

    /** Reads only the header of the file (HTML `preload = "metadata"`). Returns 0 when it cannot be read. Runs on the pool. */
    private fun probe(url: String): Int {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(url, HashMap<String, String>())
            val v = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            v.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        } catch (e: Exception) {
            0
        } finally {
            try {
                r.release()
            } catch (e: Exception) {
                Log.w("QuranAudio", "retriever release failed", e)
            }
        }
    }
}
