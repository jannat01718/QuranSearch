package com.islamic.sangi.logic

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * HTML `navigator.geolocation.getCurrentPosition(..., { timeout: 15000, maximumAge: 60000 })`:
 * a fix no older than [maxAgeMs] is reused, otherwise one fresh fix is requested from every enabled provider, giving up after [timeoutMs].
 * Uses the platform LocationManager only, so no Google Play services dependency is needed.
 */
object LocationFinder {
    val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPermission(c: Context) = PERMISSIONS.any {
        ContextCompat.checkSelfPermission(c, it) == PackageManager.PERMISSION_GRANTED
    }

    /** True when the app may use the precise (GPS) location, not only the approximate one. */
    fun hasFine(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The providers this app may use that are switched on in the phone's location settings. GPS needs the fine permission. */
    private fun enabledProviders(c: Context, lm: LocationManager): List<String> = buildList {
        add(LocationManager.NETWORK_PROVIDER)
        if (hasFine(c)) add(LocationManager.GPS_PROVIDER)
    }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

    /** True when the phone's location is switched off (or has no provider this app may use): no fix can come until it is turned on. */
    fun noProviderEnabled(c: Context): Boolean {
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return true
        return enabledProviders(c, lm).isEmpty()
    }

    @SuppressLint("MissingPermission")
    suspend fun find(context: Context, timeoutMs: Long = 15_000, maxAgeMs: Long = 60_000): Location? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = enabledProviders(context, lm)
        if (providers.isEmpty()) return null

        try {
            val now = System.currentTimeMillis()
            providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .filter { now - it.time <= maxAgeMs }
                .maxByOrNull { it.time }
                ?.let { return it }

            // Ask every enabled provider at once and take the first fix: with only the first provider (network) a
            // phone that has no data connection would never fall back to GPS.
            return withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine<Location?> { cont ->
                    var pending = providers.size
                    val cleanups = mutableListOf<() -> Unit>()
                    fun finish(loc: Location?) {
                        if (!cont.isActive) return
                        if (loc != null) {
                            cleanups.forEach { runCatching(it) }
                            cont.resume(loc)
                        } else if (--pending == 0) {
                            cont.resume(null)
                        }
                    }
                    for (provider in providers) {
                        if (Build.VERSION.SDK_INT >= 30) {
                            val cs = CancellationSignal()
                            cleanups += { cs.cancel() }
                            lm.getCurrentLocation(provider, cs, context.mainExecutor) { loc -> finish(loc) }
                        } else {
                            val listener = object : LocationListener {
                                override fun onLocationChanged(location: Location) = finish(location)
                                @Deprecated("Required below API 29")
                                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                                override fun onProviderEnabled(provider: String) {}
                                override fun onProviderDisabled(provider: String) {}
                            }
                            cleanups += { lm.removeUpdates(listener) }
                            @Suppress("DEPRECATION")
                            lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                        }
                    }
                    cont.invokeOnCancellation { cleanups.forEach { runCatching(it) } }
                }
            }
        } catch (e: SecurityException) {
            return null
        }
    }
}
