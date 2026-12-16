package ocorrencias.grupo2.pda.estga.geo

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

const val EARTH_RADIUS_METERS = 6_371_000.0

/**
 * Great-circle distance in meters between [a] and [b] using the Haversine formula
 * with a spherical Earth radius of [EARTH_RADIUS_METERS] (6 371 000 m).
 */
fun distanceMeters(a: Coordinate, b: Coordinate): Double {
    val lat1 = a.lat.toRadians()
    val lat2 = b.lat.toRadians()
    val deltaLat = (b.lat - a.lat).toRadians()
    val deltaLon = (b.lon - a.lon).toRadians()

    val sinHalfLat = sin(deltaLat / 2.0)
    val sinHalfLon = sin(deltaLon / 2.0)

    val haversine = (
        sinHalfLat * sinHalfLat +
            cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon
        ).coerceIn(0.0, 1.0)

    return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(haversine), sqrt(1.0 - haversine))
}

private fun Double.toRadians(): Double = this * PI / 180.0
