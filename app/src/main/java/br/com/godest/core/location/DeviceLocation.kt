package br.com.godest.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import br.com.godest.core.geo.GeoPoint
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class DeviceLocation(
    val point: GeoPoint,
    val bearingDegrees: Float,
)

class AndroidLocationSource(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun lastKnownLocation(): DeviceLocation? {
        if (!hasLocationPermission()) return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        val location = providers.firstNotNullOfOrNull { provider ->
            try {
                locationManager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        return location?.toDeviceLocation()
    }

    @SuppressLint("MissingPermission")
    fun locationUpdates(): Flow<DeviceLocation> = callbackFlow {
        if (!hasLocationPermission()) {
            close()
            return@callbackFlow
        }
        val listener = LocationListener { location ->
            trySend(location.toDeviceLocation())
        }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { provider ->
                try {
                    locationManager.isProviderEnabled(provider)
                } catch (_: IllegalArgumentException) {
                    false
                }
            }
        providers.forEach { provider ->
            try {
                locationManager.requestLocationUpdates(
                    provider,
                    UPDATE_INTERVAL_MS,
                    0f,
                    listener,
                    Looper.getMainLooper(),
                )
            } catch (_: SecurityException) {
                // Permissão revogada durante o registro; fluxo apenas encerra.
            } catch (_: IllegalArgumentException) {
                // Provedor indisponível no aparelho.
            }
        }
        awaitClose { locationManager.removeUpdates(listener) }
    }

    private fun Location.toDeviceLocation(): DeviceLocation =
        DeviceLocation(
            point = GeoPoint(latitude, longitude),
            bearingDegrees = bearing,
        )

    private companion object {
        const val UPDATE_INTERVAL_MS = 1_000L
    }
}
