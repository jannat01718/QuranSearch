package com.islamic.sangi.logic

import android.app.Application
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.islamic.sangi.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/** State of the guide pill above the dial. */
enum class GuideState { Idle, Live, Aligned }

/** What the Qibla page shows. Numbers are raw so the screen can draw the dial. */
data class QiblaUiState(
    val guide: GuideState = GuideState.Idle,
    val guideText: String = "",
    /** Smoothed compass heading in degrees (0..360), null until the sensor delivers one. */
    val heading: Float? = null,
    /** Qibla bearing from true north, null until a location is known. */
    val bearing: Float? = null,
    val headingDeg: String = "—°",
    val headingDir: String = "",
    val qiblaValue: String = "—°",
    val lat: String = "—",
    val lon: String = "—",
    val status: String = "",
    val note: String? = null,
    val accuracyMetric: String = "—",
    val accuracy: String = "",
    val sensor: String = "",
    val button: String = "",
    val busy: Boolean = false,
    val aligned: Boolean = false,
)

/** Qibla bearing maths: great-circle bearing from a position to the Kaaba. */
object QiblaMath {
    private const val KAABA_LAT = 21.4225
    private const val KAABA_LON = 39.8262

    fun bearing(latDeg: Double, lonDeg: Double): Double {
        val la = Math.toRadians(latDeg)
        val lo = Math.toRadians(lonDeg)
        val dLon = Math.toRadians(KAABA_LON) - lo
        val y = sin(dLon)
        val x = cos(la) * tan(Math.toRadians(KAABA_LAT)) - sin(la) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /** Degrees, minutes, seconds: 23°48'37" N. */
    fun dms(v: Double, pos: String, neg: String): String {
        val a = abs(v)
        var d = floor(a).toInt()
        var m = floor((a - d) * 60).toInt()
        var sec = (((a - d) * 60 - m) * 60).roundToInt()
        if (sec == 60) { sec = 0; m++ }
        if (m == 60) { m = 0; d++ }
        return "$d°$m'$sec\" ${if (v < 0) neg else pos}"
    }
}

/**
 * Logic of #qibla: great-circle bearing to the Kaaba plus the live compass. The sensor only runs while the page is on
 * screen ([attach] / [detach] are called from the screen's lifecycle) and starts by itself: it needs no permission.
 */
class QiblaViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)
    private val sm = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    // Every heading source needs the magnetometer (rotation vector without one is gyro-only and has no north reference).
    private val useRotationVector = rotationSensor != null && magSensor != null
    private val hasSensor get() = useRotationVector || (accelSensor != null && magSensor != null)

    private var bearing: Double? = null
    private var declination = 0f
    private var heading: Float? = null
    private var wantSensor = false
    private var attached = false
    private var absoluteSeen = false
    private var noReading = false
    private var noSensor = false
    private var note: String? = null
    private var latText = "—"
    private var lonText = "—"
    private var busy = false
    private var buttonKey = 0 // 0 use my location, 1 refresh location
    private var located = false // a live fix was obtained (auto start does not ask again)
    private var permissionAsked = false // the permission dialog was shown automatically once
    private var aligned = false
    private var lastEmit = 0L
    private var timeoutJob: Job? = null
    private var savedJob: Job? = null
    private var lowAccuracy = false
    private var displayId = Display.DEFAULT_DISPLAY
    private val strCache = HashMap<Int, String>()
    private var pointsCache: Array<String>? = null
    private val displayManager by lazy { app.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager }

    private val rot = FloatArray(9)
    private val rotVec = FloatArray(4)
    private val grav = FloatArray(3)
    private val geo = FloatArray(3)
    private var haveGrav = false
    private var haveGeo = false

    private val _state = MutableStateFlow(build())
    val state: StateFlow<QiblaUiState> = _state.asStateFlow()

    /** Plain strings are cached (build() runs ~30x per second); the cache is dropped every time the page comes back on screen. */
    private fun str(id: Int, vararg args: Any): String =
        if (args.isEmpty()) strCache.getOrPut(id) { AppLang.s(id) } else AppLang.s(id, *args)

    private fun build(): QiblaUiState {
        val b = bearing
        val h = heading
        val relative = if (b != null && h != null) (((b - h + 540.0) % 360.0) - 180.0) else null
        // 3 degrees to become aligned, 6 to lose it again: no flicker / repeated vibration at the edge
        val now = relative != null && abs(relative) <= (if (aligned) 6.0 else 3.0)
        val guide: GuideState
        val guideText: String
        val status: String
        when {
            b == null -> {
                guide = GuideState.Idle
                guideText = str(R.string.qb_guide_idle)
                status = str(R.string.qb_status_idle)
            }
            h == null -> {
                guide = GuideState.Idle
                guideText = str(R.string.qb_guide_bearing, Bn.digits(b.roundToInt() % 360))
                status = if (noReading || noSensor) str(R.string.qb_status_noreading) else str(R.string.qb_status_nohead)
            }
            else -> {
                guide = if (now) GuideState.Aligned else GuideState.Live
                guideText = if (now) str(R.string.qb_guide_aligned) else {
                    val rel = relative ?: 0.0 // never null here (h != null above, bearing exists), but no crash if it were
                    val n = Bn.digits(abs(rel).roundToInt())
                    if (rel > 0) str(R.string.qb_guide_right, n) else str(R.string.qb_guide_left, n)
                }
                status = if (now) str(R.string.qb_status_aligned) else str(R.string.qb_status_live)
            }
        }
        val sensor = when {
            noSensor -> str(R.string.qb_sensor_unavailable)
            noReading -> str(R.string.qb_sensor_noreading)
            h != null -> str(R.string.qb_sensor_active)
            wantSensor -> str(R.string.qb_sensor_waiting)
            else -> str(R.string.qb_sensor_off)
        }
        val accuracy = when {
            noSensor -> str(R.string.qb_acc_nosensor)
            noReading -> str(R.string.qb_acc_check)
            absoluteSeen && lowAccuracy -> str(R.string.qb_acc_low)
            absoluteSeen -> str(R.string.qb_acc_absolute)
            wantSensor -> str(R.string.qb_acc_waiting)
            else -> str(R.string.qb_acc_none)
        }
        val metric = if (wantSensor && h == null && !noSensor && !noReading) "…" else "—"
        return QiblaUiState(
            guide = guide,
            guideText = guideText,
            heading = h,
            bearing = b?.toFloat(),
            headingDeg = if (h != null) Bn.digits((h.roundToInt() % 360)) + "°" else "—°",
            headingDir = if (h != null) pointName((h / 45f).roundToInt() % 8) else str(R.string.qb_dir_current),
            qiblaValue = if (b != null) Bn.digits(b.roundToInt() % 360) + "°" else "—°",
            lat = latText,
            lon = lonText,
            status = status,
            note = note,
            accuracyMetric = metric,
            accuracy = accuracy,
            sensor = sensor,
            button = str(
                when {
                    busy -> R.string.qb_btn_requesting
                    buttonKey == 1 -> R.string.qb_btn_refresh
                    else -> R.string.qb_btn_enable
                },
            ),
            busy = busy,
            aligned = now,
        )
    }

    private fun pointName(i: Int): String =
        (pointsCache ?: AppLang.arr(R.array.qb_points).toTypedArray().also { pointsCache = it })[i]

    private fun publish() {
        val s = build()
        aligned = s.aligned
        _state.value = s
    }

    // ---- actions ----

    /** Bearing, declination and the two coordinate lines for one position. */
    private fun applyPosition(lat: Double, lon: Double, alt: Float) {
        bearing = QiblaMath.bearing(lat, lon)
        declination = runCatching {
            GeomagneticField(lat.toFloat(), lon.toFloat(), alt, System.currentTimeMillis()).declination
        }.getOrDefault(0f)
        latText = Bn.digits(QiblaMath.dms(lat, str(R.string.qb_card_n), str(R.string.qb_card_s)))
        lonText = Bn.digits(QiblaMath.dms(lon, str(R.string.qb_card_e), str(R.string.qb_card_w)))
    }

    /** The saved prayer location is Dhaka until the person sets another one: the notes must say so, not call it "saved". */
    private fun isDefaultPlace(l: PrayerLocation) = l.lat == DEFAULT_LOC.lat && l.lon == DEFAULT_LOC.lon
    private fun placeName(l: PrayerLocation) = if (isDefaultPlace(l)) str(R.string.qb_place_default) else l.label

    /**
     * Called by the page every time it opens. The compass itself needs no permission and already runs from [attach].
     * Location: with the permission, a live fix is taken at once; without it, the dialog is shown once (returns true:
     * the screen launches it). Never asks again on its own, so a person who said no is not nagged on every visit.
     */
    fun autoStart(hasPermission: Boolean): Boolean {
        if (located || busy) return false
        if (hasPermission) { enable(); return false }
        if (permissionAsked) return false
        permissionAsked = true
        return true
    }

    /** The button (and the answer to the permission dialog): take a live fix, else show the saved / default location with the reason. */
    fun enable() {
        if (busy) return
        busy = true
        note = null
        startSensor()
        publish()
        viewModelScope.launch {
            try {
                val fix = LocationFinder.find(app, 18_000, 60_000)
                if (fix != null && fix.latitude.isFinite() && fix.longitude.isFinite()) {
                    applyPosition(fix.latitude, fix.longitude, if (fix.hasAltitude()) fix.altitude.toFloat() else 0f)
                    located = true
                } else {
                    val saved = repo.prayer.first().location.takeIf { it.lat.isFinite() && it.lon.isFinite() } ?: DEFAULT_LOC
                    applyPosition(saved.lat, saved.lon, 0f)
                    val place = placeName(saved)
                    note = when {
                        !LocationFinder.hasPermission(app) -> str(R.string.qb_note_noperm, place)
                        LocationFinder.noProviderEnabled(app) -> str(R.string.qb_note_gpsoff, place)
                        isDefaultPlace(saved) -> str(R.string.qb_note_default, place)
                        else -> str(R.string.qb_note_saved, place)
                    }
                }
                buttonKey = 1
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Reading the saved location failed: still show the Qibla for the default place, never an empty page.
                applyPosition(DEFAULT_LOC.lat, DEFAULT_LOC.lon, 0f)
                note = str(R.string.qb_note_default, str(R.string.qb_place_default))
                buttonKey = 1
            } finally {
                busy = false
                publish()
            }
        }
    }

    /** Entering the page with no position yet shows the Qibla for the saved (or default) location until a live fix arrives. */
    private fun showSavedIfEmpty() {
        if (bearing != null || busy || savedJob?.isActive == true) return
        savedJob = viewModelScope.launch {
            val saved = repo.prayer.first().location
            if (bearing != null || busy) return@launch
            if (!saved.lat.isFinite() || !saved.lon.isFinite()) return@launch
            applyPosition(saved.lat, saved.lon, 0f)
            note = if (isDefaultPlace(saved)) str(R.string.qb_note_default, placeName(saved)) else str(R.string.qb_note_saved_entry, placeName(saved))
            publish()
        }
    }

    /** The calibrate button: shows the figure-8 tip. */
    fun showCalibrateTip() {
        note = str(R.string.qb_note_calibrate)
        publish()
    }

    // ---- sensor (only while the page is on screen) ----

    /** The display the Qibla page is shown on (set by the screen before [attach]); decides the rotation correction. */
    fun setDisplay(id: Int) { displayId = id }

    fun attach() {
        strCache.clear()
        pointsCache = null
        showSavedIfEmpty()
        // The compass sensor needs no permission: it starts by itself when the page opens.
        if (!wantSensor) {
            if (!hasSensor) {
                if (!noSensor) { noSensor = true; publish() }
                return
            }
            wantSensor = true
        }
        if (attached) return
        registerSensors()
        armTimeout()
    }

    fun detach() {
        if (attached) sm?.unregisterListener(listener)
        attached = false
        haveGrav = false
        haveGeo = false
        timeoutJob?.cancel()
        // A heading kept from before the pause is stale: drop it so the 5 s "no reading" check works again after resume.
        if (heading != null || lowAccuracy) {
            heading = null
            lowAccuracy = false
            publish()
        }
    }

    private fun startSensor() {
        if (wantSensor) { attach(); return }
        if (!hasSensor) {
            noSensor = true
            return
        }
        wantSensor = true
        registerSensors()
        armTimeout()
    }

    /** 5 s without a heading means "no reading". Re-armed every time the page comes back on screen. */
    private fun armTimeout() {
        timeoutJob?.cancel()
        if (heading != null || !attached) return
        timeoutJob = viewModelScope.launch {
            delay(5000)
            if (heading == null && attached) {
                noReading = true
                publish()
            }
        }
    }

    private fun registerSensors() {
        val m = sm ?: return
        val ok = if (useRotationVector) {
            m.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        } else {
            val a = m.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_GAME)
            val g = m.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_GAME)
            a && g
        }
        attached = ok
        if (ok) {
            noSensor = false // a retry after an earlier failure must clear the old "unavailable" flag
        } else {
            m.unregisterListener(listener)
            noSensor = true
            publish()
        }
    }

    private val listener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
            val t = sensor?.type
            if (t != Sensor.TYPE_ROTATION_VECTOR && t != Sensor.TYPE_MAGNETIC_FIELD) return
            val low = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW // also NO_CONTACT (-1) and UNRELIABLE (0)
            if (low != lowAccuracy) {
                lowAccuracy = low
                publish()
            }
        }

        override fun onSensorChanged(e: SensorEvent) {
            when (e.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> {
                    // Some devices (seen on Samsung) deliver 5 values and getRotationMatrixFromVector throws on length > 4.
                    val vals = if (e.values.size > 4) { System.arraycopy(e.values, 0, rotVec, 0, 4); rotVec } else e.values
                    SensorManager.getRotationMatrixFromVector(rot, vals)
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    lowPass(e.values, grav, haveGrav); haveGrav = true
                    return
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    lowPass(e.values, geo, haveGeo); haveGeo = true
                    if (!haveGrav || !SensorManager.getRotationMatrix(rot, null, grav, geo)) return
                }
                else -> return
            }
            onRotation()
        }
    }

    /** Raw accelerometer / magnetometer values jitter badly; smooth them before building the rotation matrix. */
    private fun lowPass(src: FloatArray, dst: FloatArray, seeded: Boolean) {
        if (!seeded) { System.arraycopy(src, 0, dst, 0, 3); return }
        for (i in 0..2) dst[i] += 0.15f * (src[i] - dst[i])
    }

    /**
     * Heading from the rotation matrix: phone flat (tilt under ~50 degrees) = where the top edge points; phone upright = where the back
     * faces. `rot` maps device axes to world (x east, y north, z up): top edge = column Y, back = minus column Z.
     */
    // Checked on paper for all four display rotations: flat -> top edge (+ rotation); upright portrait -> back of the phone;
    // upright landscape has the top edge horizontal (rot[7] ~ 0), so it takes the flat branch, and "top edge + screenAngle"
    // equals the back-facing direction there (ROTATION_90: top edge points left, +90 = ahead; ROTATION_270: right, +270 = ahead).
    private fun onRotation() {
        val flat = abs(rot[7]) < 0.766f // sin(50 degrees)
        val east = if (flat) rot[1] else -rot[2]
        val north = if (flat) rot[4] else -rot[5]
        var h = Math.toDegrees(atan2(east.toDouble(), north.toDouble())).toFloat()
        h += declination // magnetic -> true north, the Qibla bearing is from true north
        if (flat) h += screenAngle() // the back-facing vector (upright) does not depend on the display rotation
        if (!h.isFinite()) return // a NaN sample would crash roundToInt() in build()
        val next = ((h % 360f) + 360f) % 360f
        val cur = heading
        heading = if (cur == null) next else ((cur + (((next - cur + 540f) % 360f) - 180f) * 0.35f) + 360f) % 360f
        absoluteSeen = true
        noReading = false
        val t = SystemClock.elapsedRealtime() // monotonic: a wall-clock jump back must not freeze the compass
        if (t - lastEmit < 30) return // at most one repaint per frame
        lastEmit = t
        val was = aligned
        val s = build()
        if (s.aligned && !was) vibrate()
        aligned = s.aligned
        _state.value = s
    }

    private fun screenAngle(): Int {
        val d = displayManager?.getDisplay(displayId)
        return when (d?.rotation) {
            android.view.Surface.ROTATION_90 -> 90
            android.view.Surface.ROTATION_180 -> 180
            android.view.Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    /** A short buzz when the phone becomes aligned. */
    private fun vibrate() {
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            v?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    override fun onCleared() {
        detach()
        super.onCleared()
    }
}
