package ocorrencias.grupo2.pda.estga.incidents

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.util.Consumer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import kotlin.coroutines.resume

class LocationTracker(private val context: Context) {
    fun hasPermission(): Boolean =
        hasPrecisePermission() || isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPrecisePermission(): Boolean =
        isGranted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun isLocationEnabled(): Boolean {
        val manager = locationManager() ?: return false
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    /**
     * Reads a fresh location fix (may turn on GPS).
     * Tries [LocationManager.GPS_PROVIDER] first and falls back to [LocationManager.NETWORK_PROVIDER].
     */
    @SuppressLint("MissingPermission") // Checked right before the call and guarded against revocation.
    suspend fun currentLocation(requirePrecise: Boolean = false): LocationResult {
        if (!hasPermission()) return LocationResult.PermissionDenied
        if (requirePrecise && !hasPrecisePermission()) return LocationResult.PrecisePermissionRequired
        val manager = locationManager() ?: return LocationResult.LocationDisabled
        if (!LocationManagerCompat.isLocationEnabled(manager)) return LocationResult.LocationDisabled

        val enabledProviders = manager.getProviders(true).toSet()
        val hasGps = LocationManager.GPS_PROVIDER in enabledProviders
        val hasNetwork = LocationManager.NETWORK_PROVIDER in enabledProviders
        if (!hasGps && !hasNetwork) return LocationResult.NoSignal

        val location = withContext(Dispatchers.Main.immediate) {
            withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
                if (hasGps && hasNetwork) {
                    requestSingleFix(manager, LocationManager.GPS_PROVIDER, GPS_FIRST_TIMEOUT_MS)
                        ?: requestSingleFix(manager, LocationManager.NETWORK_PROVIDER, NETWORK_FALLBACK_TIMEOUT_MS)
                } else if (hasGps) {
                    requestSingleFix(manager, LocationManager.GPS_PROVIDER, TOTAL_TIMEOUT_MS)
                } else {
                    requestSingleFix(manager, LocationManager.NETWORK_PROVIDER, TOTAL_TIMEOUT_MS)
                }
            }
        }

        return location?.toResult() ?: LocationResult.NoSignal
    }

    /**
     * Reads the device's last known cached location without turning on the GPS radio.
     */
    @SuppressLint("MissingPermission") // Checked right before the call and guarded against revocation.
    fun lastKnownLocation(): LocationResult {
        if (!hasPermission()) return LocationResult.PermissionDenied
        val manager = locationManager() ?: return LocationResult.LocationDisabled
        if (!LocationManagerCompat.isLocationEnabled(manager)) return LocationResult.LocationDisabled

        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }

        val best = candidates.mapNotNull { provider ->
            try {
                manager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }.maxWithOrNull(compareBy<Location> { it.time }.thenByDescending { it.accuracy })

        return best?.toResult() ?: LocationResult.NoSignal
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(
        manager: LocationManager,
        provider: String,
        timeoutMs: Long,
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            val consumer = Consumer<Location?> { location ->
                if (continuation.isActive) {
                    continuation.resume(location)
                }
            }
            try {
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                    consumer,
                )
            } catch (_: SecurityException) {
                if (continuation.isActive) continuation.resume(null)
            } catch (_: IllegalArgumentException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun locationManager(): LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun Location.toResult(): LocationResult.Success = LocationResult.Success(
        coordinate = Coordinate(lat = latitude, lon = longitude),
        accuracyMeters = if (hasAccuracy()) accuracy else null,
    )

    companion object {
        private const val TOTAL_TIMEOUT_MS = 10_000L
        private const val GPS_FIRST_TIMEOUT_MS = 7_000L
        private const val NETWORK_FALLBACK_TIMEOUT_MS = 3_000L
    }
}
