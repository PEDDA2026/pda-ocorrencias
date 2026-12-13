package ocorrencias.grupo2.pda.estga.incidents

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager

class LocationTracker(private val context: Context) {

    @SuppressLint("MissingPermission")
    fun getLastKnownLocation(onLocationReceived: (UserLocation) -> Unit) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: run {
            onLocationReceived(UserLocation(40.6303, -8.6575))
            return
        }

        val providers = locationManager.getProviders(true)
        var bestLocation: Location? = null

        for (provider in providers) {
            val location = locationManager.getLastKnownLocation(provider) ?: continue
            if (bestLocation == null || location.accuracy < bestLocation.accuracy) {
                bestLocation = location
            }
        }

        if (bestLocation != null) {
            onLocationReceived(UserLocation(bestLocation.latitude, bestLocation.longitude, bestLocation.accuracy))
        } else {
            // Localização padrão de Aveiro se GPS não estiver disponível
            onLocationReceived(UserLocation(40.6303, -8.6575))
        }
    }
}
