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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import kotlin.coroutines.resume

internal data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val timeMillis: Long,
)

internal interface LocationBackend {
    fun hasAnyPermission(): Boolean
    fun hasPrecisePermission(): Boolean
    fun isLocationEnabled(): Boolean
    fun enabledProviders(): Set<String>
    fun lastKnownCandidateProviders(): List<String>
    fun lastKnownFix(provider: String): LocationFix?
    suspend fun requestSingleFix(provider: String, timeoutMs: Long): LocationFix?
}

class LocationTracker internal constructor(
    private val backend: LocationBackend,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    constructor(context: Context) : this(backend = AndroidLocationBackend(context))

    fun hasPermission(): Boolean = backend.hasAnyPermission()

    fun hasPrecisePermission(): Boolean = backend.hasPrecisePermission()

    /**
     * Reads a fresh location fix (may turn on GPS).
     * Tries [LocationManager.GPS_PROVIDER] first and falls back to [LocationManager.NETWORK_PROVIDER].
     */
    suspend fun currentLocation(requirePrecise: Boolean = false): LocationResult {
        if (!backend.hasAnyPermission()) return LocationResult.PermissionDenied
        if (requirePrecise && !backend.hasPrecisePermission()) return LocationResult.PrecisePermissionRequired
        if (!backend.isLocationEnabled()) return LocationResult.LocationDisabled

        val enabledProviders = backend.enabledProviders()
        val hasGps = LocationManager.GPS_PROVIDER in enabledProviders
        val hasNetwork = LocationManager.NETWORK_PROVIDER in enabledProviders
        if (!hasGps && !hasNetwork) return LocationResult.NoSignal

        val fix = withContext(dispatcher) {
            withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
                if (hasGps && hasNetwork) {
                    backend.requestSingleFix(LocationManager.GPS_PROVIDER, GPS_FIRST_TIMEOUT_MS)
                        ?: backend.requestSingleFix(LocationManager.NETWORK_PROVIDER, NETWORK_FALLBACK_TIMEOUT_MS)
                } else if (hasGps) {
                    backend.requestSingleFix(LocationManager.GPS_PROVIDER, TOTAL_TIMEOUT_MS)
                } else {
                    backend.requestSingleFix(LocationManager.NETWORK_PROVIDER, TOTAL_TIMEOUT_MS)
                }
            }
        }

        return fix?.toResult() ?: LocationResult.NoSignal
    }

    /**
     * Reads a recent cached location without turning on the GPS radio.
     * If no cached fix exists or all cached fixes are older than [maxAgeMs], falls back to a
     * single [LocationManager.NETWORK_PROVIDER] fix (still without turning on GPS).
     */
    suspend fun lastKnownLocation(maxAgeMs: Long = LAST_KNOWN_MAX_AGE_MS): LocationResult {
        if (!backend.hasAnyPermission()) return LocationResult.PermissionDenied
        if (!backend.isLocationEnabled()) return LocationResult.LocationDisabled

        val now = nowMillis()
        val bestCached = backend.lastKnownCandidateProviders()
            .asSequence()
            .mapNotNull { provider -> backend.lastKnownFix(provider) }
            .filter { fix -> isFresh(fix.timeMillis, now, maxAgeMs) }
            .maxWithOrNull(
                compareBy<LocationFix> { it.timeMillis }
                    .thenByDescending { it.accuracyMeters ?: Float.MAX_VALUE },
            )

        if (bestCached != null) {
            return bestCached.toResult()
        }

        if (LocationManager.NETWORK_PROVIDER !in backend.enabledProviders()) {
            return LocationResult.NoSignal
        }

        val networkFix = withContext(dispatcher) {
            backend.requestSingleFix(LocationManager.NETWORK_PROVIDER, NETWORK_ONLY_TIMEOUT_MS)
        }

        return networkFix?.toResult() ?: LocationResult.NoSignal
    }

    private fun isFresh(fixTimeMillis: Long, nowMillis: Long, maxAgeMs: Long): Boolean {
        if (fixTimeMillis <= 0L) return false
        val age = nowMillis - fixTimeMillis
        return age <= maxAgeMs
    }

    private fun LocationFix.toResult(): LocationResult.Success = LocationResult.Success(
        coordinate = Coordinate(lat = latitude, lon = longitude),
        accuracyMeters = accuracyMeters,
    )

    companion object {
        const val LAST_KNOWN_MAX_AGE_MS = 5 * 60_000L
        private const val TOTAL_TIMEOUT_MS = 10_000L
        private const val GPS_FIRST_TIMEOUT_MS = 7_000L
        private const val NETWORK_FALLBACK_TIMEOUT_MS = 3_000L
        private const val NETWORK_ONLY_TIMEOUT_MS = 5_000L
    }
}

private class AndroidLocationBackend(private val context: Context) : LocationBackend {
    override fun hasAnyPermission(): Boolean =
        hasPrecisePermission() || isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    override fun hasPrecisePermission(): Boolean =
        isGranted(Manifest.permission.ACCESS_FINE_LOCATION)

    override fun isLocationEnabled(): Boolean {
        val manager = locationManager() ?: return false
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    override fun enabledProviders(): Set<String> =
        locationManager()?.getProviders(true)?.toSet().orEmpty()

    override fun lastKnownCandidateProviders(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }

    @SuppressLint("MissingPermission")
    override fun lastKnownFix(provider: String): LocationFix? {
        val manager = locationManager() ?: return null
        return try {
            manager.getLastKnownLocation(provider)?.toFix()
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun requestSingleFix(provider: String, timeoutMs: Long): LocationFix? {
        val manager = locationManager() ?: return null
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                val consumer = Consumer<Location?> { location ->
                    if (continuation.isActive) {
                        continuation.resume(location?.toFix())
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
    }

    private fun locationManager(): LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun Location.toFix(): LocationFix = LocationFix(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        timeMillis = time,
    )
}
