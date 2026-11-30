package com.islamic.sangi.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R
import com.islamic.sangi.logic.HttpFailure
import com.islamic.sangi.logic.Mosque
import com.islamic.sangi.logic.formatDistance
import com.islamic.sangi.logic.describeNetError
import com.islamic.sangi.ui.theme.AppTheme
import com.islamic.sangi.ui.theme.LightInk
import com.islamic.sangi.ui.theme.Palette
import com.islamic.sangi.ui.theme.cssText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * Opens a link outside the app. Only http(s) and geo: links are passed on: anything else (a stray `intent:` or `file:` URL)
 * is ignored. Returns false when nothing was opened.
 */
fun openWebLink(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    if (uri.scheme?.lowercase() !in setOf("https", "http", "geo")) return false
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

/**
 * Loads OpenStreetMap raster tiles itself (no WebView, no CDN script): memory cache, disk cache (a tile younger than 7 days is
 * not downloaded again and an older one is still used when the server cannot be reached) and an identifying User-Agent as the
 * OSM tile usage policy asks. Only [MAX_PARALLEL] tiles download at once. A 403 or 429 means the server asks us to stop:
 * [blocked] turns true and nothing more is downloaded until [resume] is called. [error] holds the reason of the latest failure
 * until a tile arrives.
 */
class TileLoader private constructor(context: Context) {
    data class Key(val z: Int, val x: Int, val y: Int)

    private val appContext = context.applicationContext
    private val dir = File(appContext.cacheDir, "osm_tiles").apply { mkdirs() }
    private val mem = object : LruCache<Key, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: ImageBitmap) = value.width * value.height * 4
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(MAX_PARALLEL)
    private val inflight = ConcurrentHashMap.newKeySet<Key>()
    private val counter = AtomicInteger()

    @Volatile private var wanted: Set<Key> = emptySet()
    @Volatile private var blockCode = 0

    /** Bumped whenever a tile arrives, so the map repaints. */
    var version by mutableIntStateOf(0)
        private set

    /** Bengali reason of the latest failed tile; null after the next tile arrives. */
    var error by mutableStateOf<String?>(null)
        private set

    /** True after the server answered 403 or 429, until [resume]: the map does not retry on its own meanwhile. */
    var blocked by mutableStateOf(false)
        private set

    init {
        scope.launch { prune() }
    }

    fun peek(k: Key): ImageBitmap? = mem.get(k)

    /** The person asked to try again after a block. */
    fun resume() {
        blocked = false
    }

    /** Starts loading what is not there yet. Tiles that were queued for an earlier view and are no longer on screen are skipped. */
    fun request(keys: Set<Key>) {
        wanted = keys
        keys.forEach { k ->
            if (mem.get(k) == null && inflight.add(k)) {
                scope.launch {
                    try {
                        load(k)
                    } finally {
                        inflight.remove(k)
                    }
                }
            }
        }
    }

    private suspend fun load(k: Key) {
        gate.withPermit {
            if (k !in wanted) return
            val f = File(dir, "${k.z}_${k.x}_${k.y}.png")
            try {
                var bytes: ByteArray? = null
                val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < MAX_AGE_MS
                if (fresh) bytes = runCatching { f.readBytes() }.getOrNull()
                var image = bytes?.let { decode(it) }
                if (image == null) {
                    image = try {
                        val got = download(k)
                        val img = decode(got) ?: throw java.io.IOException("bad tile")
                        runCatching {
                            val tmp = File(dir, "${f.name}.tmp")
                            tmp.writeBytes(got)
                            tmp.renameTo(f)
                        }
                        img
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // the server failed: an old copy is better than a blank square
                        val old = if (f.exists()) runCatching { f.readBytes() }.getOrNull()?.let { decode(it) } else null
                        old ?: throw e
                    }
                }
                val ready: ImageBitmap = image ?: throw java.io.IOException("tile")
                mem.put(k, ready)
                error = null
                version = counter.incrementAndGet()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = describeNetError(appContext, e)
                version = counter.incrementAndGet()
            }
        }
    }

    private fun decode(b: ByteArray): ImageBitmap? =
        BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()

    private fun download(k: Key): ByteArray {
        if (blocked) throw HttpFailure(blockCode)
        val c = URL("https://$HOST/${k.z}/${k.x}/${k.y}.png").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 6_000
            c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", UA)
            val code = c.responseCode
            if (code !in 200..299) {
                if (code == 403 || code == 429) {
                    blockCode = code
                    blocked = true
                }
                throw HttpFailure(code)
            }
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }

    /** Keeps the tile folder under about 60 MB: the oldest files go first. */
    private fun prune() {
        val files = dir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= 60L * 1024 * 1024) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= 40L * 1024 * 1024) break
            total -= f.length()
            f.delete()
        }
    }

    companion object {
        private const val MAX_AGE_MS = 7L * 24 * 3600 * 1000
        private const val UA = "QuranSearch/1.0 (Android; com.islamic.sangi)"
        private const val HOST = "tile.openstreetmap.org"
        private const val MAX_PARALLEL = 2

        @Volatile private var inst: TileLoader? = null
        fun get(context: Context): TileLoader =
            inst ?: synchronized(this) { inst ?: TileLoader(context).also { inst = it } }
    }
}

private const val TILE_DP = 256.0

/** Waits between automatic tile retries: 8 s, 16 s, 30 s, then 60 s for every later try. */
private val RETRY_DELAYS_MS = longArrayOf(8_000, 16_000, 30_000, 60_000)
private const val MIN_ZOOM = 3f
private const val MAX_ZOOM = 19f

/** The zoom level of the tiles to load. One level sharper on dense screens, so a 256 px tile is not stretched to 3x its size. */
private fun tileZoom(zoom: Float, density: Float): Int =
    floor(zoom + log2(density.coerceIn(1f, 2f))).toInt().coerceIn(MIN_ZOOM.toInt(), MAX_ZOOM.toInt())

private fun lngToX(lng: Double) = (lng + 180.0) / 360.0

private fun latToY(lat: Double): Double {
    val r = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
    return (1 - ln(tan(r) + 1 / cos(r)) / PI) / 2
}

private fun worldPx(zoom: Float, density: Float): Double = TILE_DP * density * 2.0.pow(zoom.toDouble())

/** The tiles that cover a [w] x [h] px view centred on ([cx], [cy]) (0..1 world coordinates) at [zoom]. */
private fun visibleTiles(cx: Double, cy: Double, zoom: Float, w: Int, h: Int, density: Float): Set<TileLoader.Key> {
    if (w <= 0 || h <= 0) return emptySet()
    val z0 = tileZoom(zoom, density)
    val n = 1 shl z0
    val world = worldPx(zoom, density)
    val ts = world / n
    val ox = w / 2.0 - cx * world
    val oy = h / 2.0 - cy * world
    val x0 = floor(-ox / ts).toInt().coerceAtLeast(0)
    val x1 = floor((w - ox) / ts).toInt().coerceAtMost(n - 1)
    val y0 = floor(-oy / ts).toInt().coerceAtLeast(0)
    val y1 = floor((h - oy) / ts).toInt().coerceAtMost(n - 1)
    val out = LinkedHashSet<TileLoader.Key>()
    for (ty in y0..y1) for (tx in x0..x1) {
        out += TileLoader.Key(z0, tx, ty)
        if (out.size >= 80) return out
    }
    return out
}

/**
 * The mosque map: OpenStreetMap tiles drawn by Compose, so it works inside the app with no WebView. One finger pans, two fingers
 * zoom, double tap zooms in, the +/− buttons zoom, a tap on a pin opens its card (name, distance, directions).
 * [fitVersion] changes whenever new data arrives: the view then fits the centre and the nearest pins. The centre is drawn as
 * the blue "you are here" dot when [centerIsUser], else as a gold ring (the middle of the typed-in area).
 */
@Composable
fun TileMap(
    centerLat: Double,
    centerLng: Double,
    centerIsUser: Boolean,
    pins: List<Mosque>,
    fitVersion: Int,
    focus: Pair<String, Int>?,
    onOpenLink: (String) -> Unit,
    onFocusConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val loader = remember { TileLoader.get(context) }

    var size by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(15f) }
    var cx by remember { mutableDoubleStateOf(lngToX(centerLng)) }
    var cy by remember { mutableDoubleStateOf(latToY(centerLat)) }
    var selected by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    // locked: one finger no longer moves the map, so the page around it can be scrolled with a finger on the map
    var locked by remember { mutableStateOf(false) }

    val pinsNow by rememberUpdatedState(pins)
    val pinXY = remember(pins) { pins.map { lngToX(it.lng) to latToY(it.lat) } }
    val pinXYNow by rememberUpdatedState(pinXY)

    // fit the user and the nearest pins (HTML fitBounds with padding 30, max zoom 17)
    LaunchedEffect(fitVersion, size) {
        if (size.width <= 0) return@LaunchedEffect
        val xs = ArrayList<Double>().apply { add(lngToX(centerLng)); pinXY.take(11).forEach { add(it.first) } }
        val ys = ArrayList<Double>().apply { add(latToY(centerLat)); pinXY.take(11).forEach { add(it.second) } }
        val spanX = xs.max() - xs.min()
        val spanY = ys.max() - ys.min()
        cx = (xs.max() + xs.min()) / 2
        cy = (ys.max() + ys.min()) / 2
        if (selected != null && pins.none { it.id == selected }) selected = null
        if (pins.isEmpty() || (spanX <= 0.0 && spanY <= 0.0)) {
            zoom = 15f
        } else {
            val pad = 60f * density
            val zx = if (spanX > 0) ln((size.width - pad).coerceAtLeast(40f) / (spanX * TILE_DP * density)) / ln(2.0) else 99.0
            val zy = if (spanY > 0) ln((size.height - pad).coerceAtLeast(40f) / (spanY * TILE_DP * density)) / ln(2.0) else 99.0
            zoom = min(zx, zy).toFloat().coerceIn(MIN_ZOOM, 17f)
        }
    }

    // a list row was tapped: centre on that pin and open its card, then tell the page the tap has been used
    LaunchedEffect(focus) {
        val f = focus ?: return@LaunchedEffect
        val i = pins.indexOfFirst { it.id == f.first }
        if (i >= 0) {
            cx = pinXY[i].first
            cy = pinXY[i].second
            zoom = max(zoom, 17f)
            selected = f.first
        }
        onFocusConsumed()
    }

    val needed by remember { derivedStateOf { visibleTiles(cx, cy, zoom, size.width, size.height, density) } }
    LaunchedEffect(needed, retryTick) { loader.request(needed) }
    val ver = loader.version
    val err = loader.error
    val missing = ver >= 0 && needed.any { loader.peek(it) == null }
    val showError = err != null && missing
    // Keep trying while tiles are missing, waiting longer each time. After a 403 / 429 the server asked us to stop,
    // so then only a tap on the message tries again.
    var failedRounds by remember { mutableIntStateOf(0) }
    LaunchedEffect(showError) { if (!showError) failedRounds = 0 }
    LaunchedEffect(showError, failedRounds, loader.blocked) {
        if (!showError || loader.blocked) return@LaunchedEffect
        delay(RETRY_DELAYS_MS[min(failedRounds, RETRY_DELAYS_MS.lastIndex)])
        failedRounds++
        retryTick++
    }

    fun zoomBy(delta: Float) {
        zoom = (zoom + delta).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    /** Zooms to [newZoom] keeping the map point under the screen position [focal] where it is, and moves the map by [pan]. */
    fun zoomAround(focal: Offset, pan: Offset, newZoom: Float) {
        val w0 = worldPx(zoom, density)
        val nz = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val w1 = worldPx(nz, density)
        val hx = size.width / 2.0
        val hy = size.height / 2.0
        val px = cx + (focal.x - hx) / w0
        val py = cy + (focal.y - hy) / w0
        cx = (px - (focal.x + pan.x - hx) / w1).coerceIn(0.0, 1.0)
        cy = (py - (focal.y + pan.y - hy) / w1).coerceIn(0.0, 1.0)
        zoom = nz
    }

    val goldRing = c.gold
    val green = c.g
    val white = Color.White
    val userBlue = Palette.MapBlue
    val bg = Palette.MapBg
    val emoji = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val mapCd = stringResource(R.string.mq_map_cd)
    // TalkBack cannot focus single pins on a canvas, so the nearest ones are offered as actions of the map
    val pinActions = remember(pins) { pins.take(20).map { m -> CustomAccessibilityAction(m.name) { selected = m.id; true } } }

    Box(modifier.background(bg)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { size = it }
                .semantics {
                    contentDescription = mapCd
                    customActions = pinActions
                }
                .pointerInput(locked) {
                    if (!locked) {
                        detectTransformGestures { centroid, pan, gestureZoom, _ ->
                            zoomAround(centroid, pan, zoom + (ln(gestureZoom.toDouble()) / ln(2.0)).toFloat())
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tap -> zoomAround(tap, Offset.Zero, zoom + 1f) },
                        onTap = { tap ->
                            val world = worldPx(zoom, density)
                            val ox = size.width / 2.0 - cx * world
                            val oy = size.height / 2.0 - cy * world
                            val reach = 28f * density
                            var best = -1
                            var bestD = reach * reach
                            pinXYNow.forEachIndexed { i, p ->
                                val dx = (ox + p.first * world - tap.x).toFloat()
                                val dy = (oy + p.second * world - tap.y).toFloat()
                                val d = dx * dx + dy * dy
                                if (d <= bestD) { bestD = d; best = i }
                            }
                            selected = if (best >= 0) pinsNow.getOrNull(best)?.id else null
                        },
                    )
                },
        ) {
            if (ver < 0) return@Canvas // reads [ver] so the canvas is redrawn when a tile arrives
            val w = size.width.toInt()
            val h = size.height.toInt()
            val world = worldPx(zoom, density)
            val ox = w / 2.0 - cx * world
            val oy = h / 2.0 - cy * world
            val z0 = tileZoom(zoom, density)
            val n = 1 shl z0
            val ts = world / n
            for (k in needed) {
                val left = (ox + k.x * ts).roundToInt()
                val top = (oy + k.y * ts).roundToInt()
                val right = (ox + (k.x + 1) * ts).roundToInt()
                val bottom = (oy + (k.y + 1) * ts).roundToInt()
                val dst = IntSize(right - left, bottom - top)
                val img = loader.peek(k)
                if (img != null) {
                    drawImage(img, dstOffset = IntOffset(left, top), dstSize = dst)
                } else {
                    // not here yet: stretch the zoomed-out tile (if it is cached) so the square is not blank
                    val parent = if (k.z > MIN_ZOOM.toInt()) loader.peek(TileLoader.Key(k.z - 1, k.x / 2, k.y / 2)) else null
                    if (parent != null) {
                        val half = parent.width / 2
                        drawImage(
                            parent,
                            srcOffset = IntOffset((k.x % 2) * half, (k.y % 2) * half), srcSize = IntSize(half, half),
                            dstOffset = IntOffset(left, top), dstSize = dst,
                        )
                    }
                }
            }
            // the centre: "you are here" when it is the person's own position, a ring for the middle of a typed-in area
            val ux = (ox + lngToX(centerLng) * world).toFloat()
            val uy = (oy + latToY(centerLat) * world).toFloat()
            if (centerIsUser) {
                drawCircle(userBlue.copy(alpha = 0.18f), radius = 20.dp.toPx(), center = Offset(ux, uy))
                drawCircle(white, radius = 9.dp.toPx(), center = Offset(ux, uy))
                drawCircle(userBlue, radius = 6.dp.toPx(), center = Offset(ux, uy))
            } else {
                drawCircle(white, radius = 9.dp.toPx(), center = Offset(ux, uy), style = Stroke(5.dp.toPx()))
                drawCircle(goldRing, radius = 9.dp.toPx(), center = Offset(ux, uy), style = Stroke(3.dp.toPx()))
                drawCircle(goldRing, radius = 3.dp.toPx(), center = Offset(ux, uy))
            }
            // mosques
            emoji.textSize = 17.dp.toPx()
            val margin = 40.dp.toPx()
            pinXY.forEachIndexed { i, p ->
                val x = (ox + p.first * world).toFloat()
                val y = (oy + p.second * world).toFloat()
                if (x < -margin || y < -margin || x > w + margin || y > h + margin) return@forEachIndexed
                val on = pins[i].id == selected
                val r = (if (on) 19.dp else 15.dp).toPx()
                drawCircle(if (on) goldRing else white, radius = r + 2.dp.toPx(), center = Offset(x, y))
                drawCircle(green, radius = r, center = Offset(x, y))
                drawCircle(white.copy(alpha = 0.25f), radius = r, center = Offset(x, y), style = Stroke(1.dp.toPx()))
                drawIntoCanvas { cv -> cv.nativeCanvas.drawText("🕌", x, y + emoji.textSize * 0.35f, emoji) }
            }
        }

        // zoom buttons
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MapButton("+", stringResource(R.string.mq_zoom_in)) { zoomBy(1f) }
            MapButton("−", stringResource(R.string.mq_zoom_out)) { zoomBy(-1f) }
            MapButton(
                if (locked) "🔒" else "🔓",
                stringResource(if (locked) R.string.mq_unlock_map else R.string.mq_lock_map),
            ) { locked = !locked }
        }

        // OpenStreetMap credit (required by the OSM licence). The chip is white in both themes, so the text is always dark.
        Text(
            stringResource(R.string.mq_attr),
            style = cssText(11.sp, 400, 1.3f), color = LightInk,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(white.copy(alpha = 0.8f))
                .clickable(role = Role.Button) { onOpenLink("https://www.openstreetmap.org/copyright") }
                .padding(horizontal = 5.dp, vertical = 2.dp),
        )

        // why the tiles are missing (instead of a silent grey box)
        if (showError) {
            Text(
                stringResource(R.string.mq_tiles_error, err ?: "") + " " + stringResource(R.string.mq_retry),
                style = cssText(14.sp, 400, 1.5f), color = c.goldText, textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 56.dp, end = 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.cream2)
                    .border(1.dp, c.creamLine, RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) {
                        loader.resume()
                        failedRounds = 0
                        retryTick++
                    }
                    .padding(8.dp),
            )
        }

        // the card of the tapped pin
        val sel = pins.firstOrNull { it.id == selected }
        if (sel != null) {
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 8.dp, end = 8.dp, bottom = 26.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(c.surface)
                    .border(1.dp, c.line, shape)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(sel.name, style = cssText(16.sp, 700, 1.5f), color = c.ink, maxLines = 2)
                    val sub = listOf(sel.street, formatDistance(context, sel.meters)).filter { it.isNotEmpty() }.joinToString(" · ")
                    Text(sub, style = cssText(14.sp, 400, 1.5f), color = c.muted, maxLines = 1)
                }
                Text(
                    stringResource(R.string.mq_directions),
                    style = cssText(14.sp, 600, 1.4f), color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.g)
                        .clickable(role = Role.Button) {
                            onOpenLink("https://www.google.com/maps/dir/?api=1&destination=${sel.lat},${sel.lng}")
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** A round-cornered 48 dp button on the map (the smallest comfortable touch target). */
@Composable
private fun MapButton(label: String, description: String, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(48.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = cssText(22.sp, 600, 1.2f), color = c.ink)
    }
}
