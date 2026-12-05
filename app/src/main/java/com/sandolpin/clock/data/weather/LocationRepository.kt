package com.sandolpin.clock.data.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * 端末の現在地を取得する。
 * Google Play 開発者サービスは使わず、Android 標準の LocationManager を使う(minSdk 31 なので使える)。
 *
 * 権限は「おおよその位置」(COARSE)だけで十分。天気は数km単位の精度で足りるため、
 * 「今回のみ許可」「おおよその位置のみ許可」でも動く。
 */
@Singleton
class LocationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val locationManager = context.getSystemService(LocationManager::class.java)

    private val _permissionVersion = MutableStateFlow(0)

    /** 権限の許可結果が出るたびに増える数。これが変わったら、天気の取得をやり直す。 */
    val permissionVersion: StateFlow<Int> = _permissionVersion

    fun notifyPermissionChanged() {
        _permissionVersion.update { it + 1 }
    }

    fun hasPermission(): Boolean =
        isGranted(Manifest.permission.ACCESS_COARSE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_FINE_LOCATION)

    /** 現在地。権限がない、または取得できないときは null。 */
    suspend fun currentLocation(): GeoPoint? {
        if (!hasPermission()) return null

        // 使える位置情報の提供元。FUSED は Google のサービスがある端末で、省電力で素早い
        val providers = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).filter { provider ->
            runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
        }

        // 1. 今の位置を新しく測る(10秒で諦める)
        for (provider in providers) {
            freshLocation(provider)?.let { return it.toPoint() }
        }
        // 2. だめなら、端末が覚えている最後の位置を使う
        for (provider in providers) {
            val last = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            if (last != null) return last.toPoint()
        }
        return null
    }

    private suspend fun freshLocation(provider: String): Location? = withTimeoutOrNull(10_000L) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                locationManager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            } catch (e: SecurityException) {
                // 権限が途中で取り消された場合など
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun Location.toPoint() = GeoPoint(latitude, longitude)

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
