package ocorrencias.grupo2.pda.estga.geo

import kotlinx.serialization.Serializable

/**
 * Geographic coordinate in WGS84 decimal degrees.
 *
 * Validates on construction that [lat] is within [-90, 90] and [lon] is within [-180, 180].
 */
@Serializable
data class Coordinate(
    val lat: Double,
    val lon: Double,
) {
    init {
        require(lat.isFinite() && lat in MIN_LATITUDE..MAX_LATITUDE) {
            "Latitude must be between $MIN_LATITUDE and $MAX_LATITUDE, got $lat."
        }
        require(lon.isFinite() && lon in MIN_LONGITUDE..MAX_LONGITUDE) {
            "Longitude must be between $MIN_LONGITUDE and $MAX_LONGITUDE, got $lon."
        }
    }

    companion object {
        const val MIN_LATITUDE = -90.0
        const val MAX_LATITUDE = 90.0
        const val MIN_LONGITUDE = -180.0
        const val MAX_LONGITUDE = 180.0
    }
}
