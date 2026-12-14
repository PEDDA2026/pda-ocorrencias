package ocorrencias.grupo2.pda.estga.incidents

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class LocationTracker(private val context: Context) {
    fun hasPermission(): Boolean =
        isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    @SuppressLint("MissingPermission") // Verificação imediatamente antes da chamada e proteção contra revogação.
    suspend fun currentLocation(): UserLocation? {
        if (!hasPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        if (!manager.isLocationEnabled) return null
        val candidates = buildSet {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        val providers = manager.getProviders(true).filter { it in candidates }
        if (providers.isEmpty()) return null

        return withContext(Dispatchers.Main.immediate) {
            withTimeoutOrNull(12_000) {
                suspendCancellableCoroutine { continuation ->
                    val signals = providers.associateWith { CancellationSignal() }
                    continuation.invokeOnCancellation { signals.values.forEach { it.cancel() } }
                    var pending = signals.size

                    fun receive(location: Location?) {
                        if (!continuation.isActive) return
                        pending--
                        if (location != null || pending == 0) {
                            continuation.resume(location?.let { UserLocation(it.latitude, it.longitude, it.accuracy) })
                            signals.values.forEach { it.cancel() }
                        }
                    }

                    // Usa a primeira posição disponível. O Android aplica a precisão concedida.
                    for ((provider, signal) in signals) {
                        if (!continuation.isActive) break
                        try {
                            manager.getCurrentLocation(provider, signal, context.mainExecutor, ::receive)
                        } catch (_: SecurityException) {
                            receive(null)
                        } catch (_: IllegalArgumentException) {
                            receive(null)
                        }
                    }
                }
            }
        }
    }

    private fun isGranted(permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}
