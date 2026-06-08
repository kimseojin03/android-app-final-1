package com.barodaepi.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * GPS 위치 조회 헬퍼 (강화 버전 v4).
 *
 * 폴백 체인:
 *  1) FusedLocationProvider → lastLocation (즉시)
 *  2) FusedLocationProvider → getCurrentLocation (15초)
 *  3) FusedLocationProvider → requestLocationUpdates (10초, 단발)
 *  4) Android LocationManager → GPS_PROVIDER (10초)
 *  5) Android LocationManager → NETWORK_PROVIDER (8초)
 *  6) 모든 provider의 getLastKnownLocation
 *  7) 모두 실패 → null
 */
object LocationService {

    private const val TAG = "LocationService"

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        )
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        )
        return fine == PackageManager.PERMISSION_GRANTED ||
                coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) {
            Log.w(TAG, "⚠ 위치 권한 없음")
            return null
        }

        Log.d(TAG, "▶ 위치 조회 시작...")

        // ── 1) Fused: lastLocation ──
        val fusedLast = getFusedLastLocation(context)
        if (fusedLast != null && isReasonablyFresh(fusedLast)) {
            Log.d(TAG, "✅ Fused.lastLocation 성공 (${fusedLast.latitude}, ${fusedLast.longitude})")
            return fusedLast
        }

        // ── 2) Fused: getCurrentLocation ──
        val fusedCurrent = getFusedCurrentLocation(context)
        if (fusedCurrent != null) {
            Log.d(TAG, "✅ Fused.getCurrentLocation 성공 (${fusedCurrent.latitude}, ${fusedCurrent.longitude})")
            return fusedCurrent
        }

        // ── 3) Fused: requestLocationUpdates (단발) ──
        val fusedOneShot = getFusedOneShotUpdate(context)
        if (fusedOneShot != null) {
            Log.d(TAG, "✅ Fused.oneShot 성공 (${fusedOneShot.latitude}, ${fusedOneShot.longitude})")
            return fusedOneShot
        }

        Log.w(TAG, "⚠ Fused 전부 실패 → LocationManager 시도")

        // ── 4) LocationManager: GPS ──
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm != null) {
            val gps = getLocationFromProvider(lm, LocationManager.GPS_PROVIDER, 10_000L)
            if (gps != null) {
                Log.d(TAG, "✅ GPS_PROVIDER 성공 (${gps.latitude}, ${gps.longitude})")
                return gps
            }

            // ── 5) LocationManager: NETWORK ──
            val net = getLocationFromProvider(lm, LocationManager.NETWORK_PROVIDER, 8_000L)
            if (net != null) {
                Log.d(TAG, "✅ NETWORK_PROVIDER 성공 (${net.latitude}, ${net.longitude})")
                return net
            }

            // ── 6) getLastKnownLocation ──
            val lastKnown = getLastKnownFromAnyProvider(lm)
            if (lastKnown != null) {
                Log.d(TAG, "✅ LastKnown 성공 (${lastKnown.latitude}, ${lastKnown.longitude}) [${lastKnown.provider}]")
                return lastKnown
            }
        }

        // ── 7) 모두 실패 — Fused lastLocation (오래된 것이라도) ──
        if (fusedLast != null) {
            Log.d(TAG, "⚠ 오래된 Fused.lastLocation 반환 (${fusedLast.latitude}, ${fusedLast.longitude})")
            return fusedLast
        }

        Log.e(TAG, "❌ 모든 위치 소스 실패")
        return null
    }

    /** 위치가 5분 이내인지 */
    private fun isReasonablyFresh(loc: Location): Boolean {
        return System.currentTimeMillis() - loc.time < 5 * 60 * 1000
    }

    // -----------------------------------------------------------------
    // Fused Location Provider
    // -----------------------------------------------------------------

    @SuppressLint("MissingPermission")
    private suspend fun getFusedLastLocation(context: Context): Location? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            withTimeoutOrNull(5_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.lastLocation
                        .addOnSuccessListener { loc -> cont.resume(loc) }
                        .addOnFailureListener { cont.resume(null) }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fused.lastLocation 예외: ${e.message}")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFusedCurrentLocation(context: Context): Location? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            withTimeoutOrNull(15_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { loc -> cont.resume(loc) }
                        .addOnFailureListener { cont.resume(null) }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fused.getCurrentLocation 예외: ${e.message}")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFusedOneShotUpdate(context: Context): Location? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            withTimeoutOrNull(10_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    var resumed = false
                    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                        .setMaxUpdates(1)
                        .build()
                    val callback = object : LocationCallback() {
                        override fun onLocationResult(result: LocationResult) {
                            if (!resumed) {
                                resumed = true
                                client.removeLocationUpdates(this)
                                cont.resume(result.lastLocation)
                            }
                        }
                    }
                    client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                    cont.invokeOnCancellation {
                        try { client.removeLocationUpdates(callback) } catch (_: Exception) {}
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fused.oneShot 예외: ${e.message}")
            null
        }
    }

    // -----------------------------------------------------------------
    // Android LocationManager
    // -----------------------------------------------------------------

    @SuppressLint("MissingPermission")
    private suspend fun getLocationFromProvider(
        lm: LocationManager, provider: String, timeoutMs: Long
    ): Location? {
        if (!lm.isProviderEnabled(provider)) {
            Log.w(TAG, "  $provider 비활성화")
            return null
        }

        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                var resumed = false
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (!resumed) {
                            resumed = true
                            try { lm.removeUpdates(this) } catch (_: Exception) {}
                            cont.resume(location)
                        }
                    }
                    @Deprecated("Deprecated")
                    override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) {
                        if (!resumed) { resumed = true; cont.resume(null) }
                    }
                }

                try {
                    lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                    cont.invokeOnCancellation {
                        try { lm.removeUpdates(listener) } catch (_: Exception) {}
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "  $provider 요청 실패: ${e.message}")
                    if (!resumed) { resumed = true; cont.resume(null) }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownFromAnyProvider(lm: LocationManager): Location? {
        val providers = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            try {
                val loc = lm.getLastKnownLocation(p) ?: continue
                if (best == null || loc.time > best.time) best = loc
            } catch (_: Exception) {}
        }
        return best
    }
}
