package com.islamic.sangi.logic

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One mosque from OpenStreetMap (HTML `items[]`). */
data class Mosque(
    val id: String,
    val lat: Double,
    val lng: Double,
    val name: String,
    val street: String,
    /** name + name:bn + name:en + mosque:type, used by the Jame / Eidgah filter. */
    val hay: String,
    val meters: Double,
)

/** One row of the list (HTML `.mq-item`). */
data class MosqueRow(val id: String, val name: String, val street: String, val distance: String)

/** A link shown after the status text ("গুগল ম্যাপে খুলুন"), or [opensLocationSettings]: "লোকেশন সেটিংস খুলুন". */
data class MosqueStatus(val text: String = "", val link: String? = null, val opensLocationSettings: Boolean = false)

/** What the map has to show. [version] changes on every repaint so the map knows to fit the new data. */
data class MosqueMap(
    val version: Int = 0,
    val centerLat: Double = 0.0,
    val centerLng: Double = 0.0,
    val pins: List<Mosque> = emptyList(),
    /** true: the centre is the person's own position (blue dot); false: the centre of a typed-in area. */
    val centerIsUser: Boolean = true,
)

data class MosqueUiState(
    val status: MosqueStatus = MosqueStatus(),
    val busy: Boolean = false,
    /** The "near me" button text changes while the location is looked up. */
    val locating: Boolean = false,
    /** Active chip: [FILTER_JAME], [FILTER_EIDGAH] or "". */
    val filter: String = "",
    /** null until the first search (list hidden, like `hidden`). */
    val rows: List<MosqueRow>? = null,
    val emptyText: String = "",
    val map: MosqueMap = MosqueMap(),
    /** Set when a list row was tapped: (id, nonce). */
    val focus: Pair<String, Int>? = null,
    val hasMap: Boolean = false,
)

const val FILTER_JAME = "jame"
const val FILTER_EIDGAH = "eidgah"

/** One-shot messages shown as a toast. */
sealed interface MosqueEvent {
    data class Toast(val text: String) : MosqueEvent
    object NeedLocation : MosqueEvent
}

/** Logic of #mosque (HTML js/12-mosque.js): Nominatim (area name) + Overpass (mosques) + the list; the map itself is drawn by TileMap. */
class MosqueViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(MosqueUiState())
    val state: StateFlow<MosqueUiState> = _state.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    private val _event = MutableStateFlow<MosqueEvent?>(null)
    val event: StateFlow<MosqueEvent?> = _event.asStateFlow()

    private var items: List<Mosque> = emptyList()
    private var center: Pair<Double, Double>? = null
    private var centerIsUser = true
    /** Set while the list on screen is a saved one from an earlier search: the warning must survive a chip tap. */
    private var cachedStatus: MosqueStatus? = null
    private var mapVersion = 0
    private var focusNonce = 0
    private var job: Job? = null
    private var searchJob: Job? = null

    /** Own scope for the blocking socket calls: [http] hands the work to it and can abort it from outside (see there). */
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCleared() {
        ioScope.cancel()
        super.onCleared()
    }

    private fun str(id: Int, vararg a: Any): String = AppLang.s(id, *a)

    fun setInput(s: String) { _input.value = s }
    fun eventShown() { _event.value = null }

    private fun say(text: String, link: String? = null, opensLocationSettings: Boolean = false) =
        _state.update { it.copy(status = MosqueStatus(text, link, opensLocationSettings)) }

    /** The "near me" button: the screen asks for the permission and then calls [locate]. */
    fun nearTapped(hasPermission: Boolean) {
        if (_state.value.busy || _state.value.locating) return
        if (!hasPermission) _event.value = MosqueEvent.NeedLocation else locate()
    }

    /** Permission answer from the screen when it was denied (HTML geolocation error code 1). [blocked]: Android will not ask again. */
    fun permissionDenied(blocked: Boolean) {
        say(str(if (blocked) R.string.mq_perm_blocked else R.string.mq_perm_denied), MAPS_NEAR_ME)
    }

    fun locate() {
        if (_state.value.busy || _state.value.locating) return
        _state.update { it.copy(locating = true) }
        viewModelScope.launch {
            val fix = LocationFinder.find(getApplication(), 15_000, 60_000)
            _state.update { it.copy(locating = false) }
            if (fix == null) sayLocationFailed() else runAt(fix.latitude, fix.longitude, atUser = true)
        }
    }

    /** Why there is no fix: the phone's location is off, only the approximate permission was given, or just no signal. */
    private fun sayLocationFailed() {
        val context = getApplication<Application>()
        when {
            LocationFinder.noProviderEnabled(context) -> say(str(R.string.mq_loc_off), opensLocationSettings = true)
            !LocationFinder.hasFine(context) -> say(str(R.string.mq_loc_coarse), MAPS_NEAR_ME)
            else -> say(str(R.string.mq_loc_failed), MAPS_NEAR_ME)
        }
    }

    /** HTML `search()`: geocode the text (Bangladesh first), then run the mosque search around the first hit. */
    fun search() {
        val q = _input.value.trim()
        if (q.isEmpty()) { _event.value = MosqueEvent.Toast(str(R.string.mq_enter_query)); return }
        if (_state.value.busy || _state.value.locating) { _event.value = MosqueEvent.Toast(str(R.string.mq_busy)); return }
        _state.update { it.copy(busy = true) }
        say(str(R.string.mq_geocoding))
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val link = "https://www.google.com/maps/search/" + URLEncoder.encode("$q mosque", "UTF-8")
            try {
                val hit = try {
                    // the request itself is cancellable (see [http]), so this limit really ends a stuck connection
                    withTimeout(25_000) { geocode(q, true) ?: geocode(q, false) }
                } catch (e: TimeoutCancellationException) {
                    throw SocketTimeoutException()
                }
                if (hit == null) {
                    say(str(R.string.mq_geo_none), link)
                    _state.update { it.copy(busy = false) }
                } else {
                    runAt(hit.first, hit.second, atUser = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say(str(R.string.mq_geo_fail, describeNetError(getApplication(), e)), link)
                _state.update { it.copy(busy = false) }
            }
        }
    }

    /** HTML chip click: tap again to clear; with no search yet, a chip uses the typed-in area, or else starts the "near me" search. */
    fun toggleFilter(q: String, hasPermission: Boolean) {
        val next = if (_state.value.filter == q) "" else q
        _state.update { it.copy(filter = next) }
        when {
            center != null -> if (_state.value.rows != null) render()
            next.isEmpty() -> {} // switching a chip off must not start a search
            _input.value.isNotBlank() -> search() // a place is typed in the box: use it instead of asking for the location
            else -> nearTapped(hasPermission)
        }
    }

    fun rowTapped(id: String) {
        _state.update { it.copy(focus = id to ++focusNonce) }
    }

    /** The map has centred on the tapped row; forget it so coming back to the page does not replay it. */
    fun focusConsumed() {
        _state.update { it.copy(focus = null) }
    }

    private fun runAt(lat: Double, lng: Double, atUser: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            // a new search starts from nothing: the old list and pins belong to another place
            items = emptyList()
            center = lat to lng
            centerIsUser = atUser
            cachedStatus = null
            mapVersion++
            _state.update {
                it.copy(
                    busy = true, rows = null, emptyText = "", focus = null, hasMap = true,
                    map = MosqueMap(mapVersion, lat, lng, emptyList(), atUser),
                )
            }
            say(str(R.string.mq_searching))
            try {
                var partial = emptyList<Mosque>()
                val r = try {
                    // overall limit: without it a slow server leaves "মসজিদ খোঁজা হচ্ছে…" on screen with no error
                    withTimeout(45_000) { findMosques(lat, lng) { partial = it } }
                } catch (e: TimeoutCancellationException) {
                    // time ran out while a wider ring was loading: what the smaller rings found is still good
                    partial.ifEmpty { throw SocketTimeoutException() }
                }
                items = r
                saveCache(lat, lng, r)
                render()
            } catch (e: CancellationException) {
                throw e // a newer search cancelled this one: do not show an error or clear its busy flag
            } catch (e: Exception) {
                fallback(lat, lng, e)
            }
            _state.update { it.copy(busy = false) }
        }
    }

    /** Overpass in growing rings; when every Overpass server fails, a Nominatim "mosque" search of the same area. */
    private suspend fun findMosques(lat: Double, lng: Double, onRing: (List<Mosque>) -> Unit): List<Mosque> = try {
        searchRings(lat, lng, onRing)
    } catch (e: CancellationException) {
        throw e
    } catch (overpassError: Exception) {
        val alt = try {
            nominatimMosques(lat, lng)
        } catch (c: CancellationException) {
            throw c
        } catch (e2: Exception) {
            emptyList()
        }
        if (alt.isEmpty()) throw overpassError
        alt
    }

    /**
     * Overpass cuts its answer at 150 elements in id order, not by distance. A big radius in a dense city can therefore miss the
     * nearest mosque, so the search starts small and widens ([RADII_M]) only while fewer than [ENOUGH] mosques were found.
     * If a wider ring fails, the mosques of the ring before it are kept. [onRing] gets the result of every finished ring.
     */
    private suspend fun searchRings(lat: Double, lng: Double, onRing: (List<Mosque>) -> Unit): List<Mosque> {
        var found = overpass(lat, lng, RADII_M.first())
        onRing(found)
        for (radius in RADII_M.drop(1)) {
            if (found.size >= ENOUGH) break
            found = try {
                overpass(lat, lng, radius)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                break
            }
            onRing(found)
        }
        return found
    }

    /** The servers failed: show the list saved from an earlier search near this place, if there is one; else the real reason. */
    private fun fallback(lat: Double, lng: Double, e: Throwable) {
        val reason = describeNetError(getApplication(), e)
        val link = "https://www.google.com/maps/search/mosque/@$lat,$lng,15z"
        val saved = loadCache(lat, lng)
        if (saved.isNotEmpty()) {
            items = saved
            // kept until the next search, so tapping a chip does not replace the warning while the list is still the old one
            cachedStatus = MosqueStatus(str(R.string.mq_cached, reason, Bn.digits(saved.size)), link)
            render()
        } else {
            say(str(R.string.mq_search_fail, reason), link)
        }
    }

    // ---------- the last successful result, kept for when the servers do not answer ----------

    private fun cachePrefs() = getApplication<Application>().getSharedPreferences("mosque_cache", 0)

    private fun saveCache(lat: Double, lng: Double, list: List<Mosque>) {
        if (list.isEmpty()) return
        try {
            val arr = JSONArray()
            list.forEach {
                arr.put(JSONObject().put("id", it.id).put("lat", it.lat).put("lng", it.lng)
                    .put("name", it.name).put("street", it.street).put("hay", it.hay))
            }
            // the place is kept to 2 decimals (about 1 km): enough to recognise the same area, not a precise position
            val place = JSONObject().put("lat", Math.round(lat * 100) / 100.0).put("lng", Math.round(lng * 100) / 100.0)
            cachePrefs().edit().putString("json", place.put("items", arr).toString()).apply()
        } catch (e: Exception) {
        }
    }

    /** Only a list saved within 2 km of this place counts; the distances are worked out again from here. */
    private fun loadCache(lat: Double, lng: Double): List<Mosque> = try {
        val o = JSONObject(cachePrefs().getString("json", null) ?: "")
        if (distance(lat, lng, o.getDouble("lat"), o.getDouble("lng")) > 2000) {
            emptyList()
        } else {
            val arr = o.getJSONArray("items")
            (0 until arr.length()).map {
                val m = arr.getJSONObject(it)
                Mosque(
                    id = m.getString("id"), lat = m.getDouble("lat"), lng = m.getDouble("lng"),
                    name = m.getString("name"), street = m.getString("street"), hay = m.getString("hay"),
                    meters = distance(lat, lng, m.getDouble("lat"), m.getDouble("lng")),
                )
            }.sortedBy { it.meters }
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun render() {
        val (lat, lng) = center ?: return
        val f = _state.value.filter
        val re = FILT[f]
        val list = if (re != null) items.filter { re.containsMatchIn(it.hay) } else items
        val context = getApplication<Application>()
        mapVersion++
        val rows = list.map { MosqueRow(it.id, it.name, it.street, formatDistance(context, it.meters)) }
        _state.update {
            it.copy(
                rows = rows,
                emptyText = str(if (f.isNotEmpty()) R.string.mq_empty_filter else R.string.mq_empty),
                map = MosqueMap(mapVersion, lat, lng, list, centerIsUser),
                status = cachedStatus ?: MosqueStatus(if (list.isNotEmpty()) AppLang.p(R.plurals.mq_found, list.size, Bn.digits(list.size)) else ""),
                focus = null,
            )
        }
    }

    // ---------- network (HTML geocode / overpass) ----------

    /**
     * One HTTP request that can really be cancelled. HttpURLConnection blocks the thread and ignores coroutine cancellation, so the
     * call runs on [ioScope] and this function only waits for it; when the caller is cancelled (timeout, a newer search, another
     * server already answered) the connection is closed from here, which ends the blocked read at once.
     */
    private suspend fun http(url: String, post: String? = null): String = suspendCancellableCoroutine { cont ->
        val c = URL(url).openConnection() as HttpURLConnection
        val worker = ioScope.launch {
            try {
                c.connectTimeout = 6_000
                c.readTimeout = 20_000 // longer than the server's own [timeout:12], so its "timed out" answer can still arrive
                // Nominatim / Overpass ask for an identifying User-Agent
                c.setRequestProperty("User-Agent", UA)
                c.setRequestProperty("Accept", "*/*")
                if (post != null) {
                    c.requestMethod = "POST"
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    c.outputStream.use { it.write(post.toByteArray()) }
                }
                val code = c.responseCode
                if (code !in 200..299) throw HttpFailure(code)
                val text = c.inputStream.bufferedReader().use { it.readText() }
                if (cont.isActive) cont.resume(text)
            } catch (e: Throwable) {
                if (cont.isActive) cont.resumeWithException(e)
            } finally {
                c.disconnect()
            }
        }
        cont.invokeOnCancellation {
            worker.cancel()
            runCatching { c.disconnect() }
        }
    }

    private suspend fun geocode(q: String, bd: Boolean): Pair<Double, Double>? {
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&accept-language=bn" +
            (if (bd) "&countrycodes=bd" else "") + "&q=" + URLEncoder.encode(q, "UTF-8")
        val arr = JSONArray(http(url))
        if (arr.length() == 0) return null
        val o = arr.getJSONObject(0)
        return o.getString("lat").toDouble() to o.getString("lon").toDouble()
    }

    /**
     * The first server is asked alone; the next one only when it has not answered within [HEDGE_MS] (or has failed), and so on.
     * The first good answer wins and the others are cancelled (their connections closed). Most searches therefore reach one
     * server only, instead of sending the position to all of them. When all fail, the most telling error is thrown (a DNS
     * error alone says little when another server said "busy").
     */
    private suspend fun overpass(lat: Double, lng: Double, r: Int): List<Mosque> = coroutineScope {
        val results = Channel<Result<List<Mosque>>>(OVP.size)
        val jobs = ArrayList<Job>()
        val errors = ArrayList<Throwable>()
        var win: List<Mosque>? = null
        var pending = 0

        fun take(res: Result<List<Mosque>>) {
            pending--
            if (res.isSuccess) win = res.getOrNull() else res.exceptionOrNull()?.let { errors += it }
        }

        for (server in OVP) {
            jobs += launch(Dispatchers.Default) {
                val res = try {
                    Result.success(overpassFrom(server, lat, lng, r))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Result.failure(e)
                }
                results.send(res)
            }
            pending++
            val early = withTimeoutOrNull(HEDGE_MS) { results.receive() } ?: continue
            take(early)
            if (win != null) break
        }
        while (win == null && pending > 0) take(results.receive())
        jobs.forEach { it.cancel() }
        win ?: throw (errors.firstOrNull { it !is UnknownHostException } ?: errors.firstOrNull() ?: IllegalStateException("overpass"))
    }

    private suspend fun overpassFrom(server: String, lat: Double, lng: Double, r: Int): List<Mosque> {
        val a = "(around:$r,$lat,$lng)"
        val q = "[out:json][timeout:12];(" +
            "nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"]$a;" +
            "nwr[\"building\"=\"mosque\"]$a;" +
            // many mosques have no religion tag: take them by name
            "nwr[\"amenity\"=\"place_of_worship\"][!\"religion\"][\"name\"~\"মসজিদ|[Mm]asjid|[Mm]osque|ঈদগাহ|[Ee]idgah\"]$a;" +
            ");out center tags 150;"
        val json = JSONObject(http(server, "data=" + URLEncoder.encode(q, "UTF-8")))
        // a busy or timed-out server still answers 200, with a "remark" and an empty or partial list: that is a failure,
        // not "no mosques here", so the other servers' answers still count
        if (json.has("remark")) throw OverpassRemark(json.optString("remark"))
        val els = json.optJSONArray("elements") ?: return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<Mosque>()
        val unnamed = str(R.string.mq_unnamed)
        for (i in 0 until els.length()) {
            val e = els.getJSONObject(i)
            val c = e.optJSONObject("center")
            val la = if (e.has("lat")) e.getDouble("lat") else c?.optDouble("lat") ?: continue
            val lo = if (e.has("lon")) e.getDouble("lon") else c?.optDouble("lon") ?: continue
            val t = e.optJSONObject("tags") ?: JSONObject()
            fun tag(k: String) = t.optString(k, "")
            val id = e.optString("type") + e.optLong("id")
            if (!seen.add(id)) continue
            out += Mosque(
                id = id, lat = la, lng = lo,
                name = tag("name:bn").ifEmpty { tag("name") }.ifEmpty { tag("name:en") }.ifEmpty { unnamed },
                street = tag("addr:street").ifEmpty { tag("addr:suburb") },
                hay = listOf(tag("name"), tag("name:bn"), tag("name:en"), tag("mosque:type")).joinToString(" "),
                meters = distance(lat, lng, la, lo),
            )
        }
        return withoutDuplicates(out.sortedBy { it.meters })
    }

    /** Last resort when every Overpass server is down: Nominatim's "mosque" search inside a box of about 5 km around the point. */
    private suspend fun nominatimMosques(lat: Double, lng: Double): List<Mosque> {
        val d = 0.045
        val dl = d / cos(lat * PI / 180).coerceAtLeast(0.2)
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=40&bounded=1&accept-language=bn&q=mosque" +
            "&viewbox=${lng - dl},${lat + d},${lng + dl},${lat - d}"
        val arr = JSONArray(http(url))
        val unnamed = str(R.string.mq_unnamed)
        val seen = HashSet<String>()
        val out = ArrayList<Mosque>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val la = o.optString("lat").toDoubleOrNull() ?: continue
            val lo = o.optString("lon").toDoubleOrNull() ?: continue
            val id = o.optString("osm_type") + o.optLong("osm_id")
            if (!seen.add(id)) continue
            val name = o.optString("name").ifEmpty { o.optString("display_name").substringBefore(",").trim() }.ifEmpty { unnamed }
            out += Mosque(id = id, lat = la, lng = lo, name = name, street = "", hay = name, meters = distance(lat, lng, la, lo))
        }
        return withoutDuplicates(out.sortedBy { it.meters })
    }

    /**
     * One mosque is often mapped twice, as a point and as a building outline. Of two entries with the same name closer than
     * [SAME_PLACE_M] (unnamed ones: [SAME_UNNAMED_M]) only the nearer is kept. [sorted] is ordered by distance.
     */
    private fun withoutDuplicates(sorted: List<Mosque>): List<Mosque> {
        val unnamed = str(R.string.mq_unnamed)
        val kept = ArrayList<Mosque>()
        for (m in sorted) {
            val limit = if (m.name == unnamed) SAME_UNNAMED_M else SAME_PLACE_M
            val twin = kept.any { it.name.equals(m.name, ignoreCase = true) && distance(it.lat, it.lng, m.lat, m.lng) <= limit }
            if (!twin) kept += m
        }
        return kept
    }

    companion object {
        private const val UA = "QuranSearch/1.0 (Android; com.islamic.sangi)"
        private const val MAPS_NEAR_ME = "https://www.google.com/maps/search/mosque+near+me"

        /** Search radii in metres, smallest first (see [searchRings]). */
        private val RADII_M = listOf(1000, 2000, 3000, 6000)

        /** The search stops widening once this many mosques are found. */
        private const val ENOUGH = 3

        /** How long a server may stay silent before the next one is asked as well (see [overpass]). */
        private const val HEDGE_MS = 1_000L

        /** Two entries this close with the same name are one mosque (see [withoutDuplicates]). */
        private const val SAME_PLACE_M = 30.0
        private const val SAME_UNNAMED_M = 8.0

        private val OVP = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://overpass.openstreetmap.fr/api/interpreter",
        )
        // Latin spellings must be whole words (so "Jamia" does not count as "jame"); "জামিয়া" is a different word from "জামি"
        private val FILT = mapOf(
            FILTER_JAME to Regex("জামে|জামি(?![\\u09AF\\u09DF])|\\b(?:jame|jami|jamae|jamea)\\b", RegexOption.IGNORE_CASE),
            FILTER_EIDGAH to Regex("ঈদগাহ|ঈদগা|eidgah|idgah|eid ?gah", RegexOption.IGNORE_CASE),
        )

        /** HTML `dm`: haversine, metres. */
        fun distance(a: Double, b: Double, c: Double, d: Double): Double {
            val r = PI / 180
            val x = (c - a) * r
            val y = (d - b) * r
            val h = sin(x / 2) * sin(x / 2) + cos(a * r) * cos(c * r) * sin(y / 2) * sin(y / 2)
            return 12742000 * asin(sqrt(h))
        }
    }
}

/** "৩৫০ মি" under 1 km, else "১.২ কিমি". The metres are rounded first, so 999.6 m reads "১.০ কিমি", not "১০০০ মি". */
fun formatDistance(context: Context, meters: Double): String {
    val m = meters.roundToInt()
    return if (m < 1000) {
        AppLang.s(R.string.mq_dist_m, Bn.digits(m))
    } else {
        AppLang.s(R.string.mq_dist_km, Bn.digits(String.format(Locale.US, "%.1f", m / 1000.0)))
    }
}
