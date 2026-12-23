package ocorrencias.grupo2.pda.estga.map

import ocorrencias.grupo2.pda.estga.geo.Coordinate
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

data class MapScreenPoint(
    val x: Float,
    val y: Float,
)

object WebMercator {
    const val MIN_LAT = -85.05112878
    const val MAX_LAT = 85.05112878
    const val MIN_LON = -180.0
    const val MAX_LON = 180.0
    const val MIN_ZOOM = 0
    const val MAX_ZOOM = 18

    fun clampLat(lat: Double): Double = lat.coerceIn(MIN_LAT, MAX_LAT)

    fun clampLon(lon: Double): Double = lon.coerceIn(MIN_LON, MAX_LON)

    fun worldSizePx(zoom: Int, tileSizePx: Double): Double =
        (1 shl zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)) * tileSizePx

    fun lonToWorldX(lon: Double, worldSizePx: Double): Double =
        (clampLon(lon) + 180.0) / 360.0 * worldSizePx

    fun latToWorldY(lat: Double, worldSizePx: Double): Double {
        val latRad = clampLat(lat) * PI / 180.0
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldSizePx
    }

    fun worldXToLon(worldX: Double, worldSizePx: Double): Double =
        clampLon((worldX / worldSizePx) * 360.0 - 180.0)

    fun worldYToLat(worldY: Double, worldSizePx: Double): Double {
        val yNorm = 0.5 - (worldY / worldSizePx)
        val latRad = atan(sinh(yNorm * 2.0 * PI))
        return clampLat(latRad * 180.0 / PI)
    }

    fun latLonToTileCoords(lat: Double, lon: Double, zoom: Int): Pair<Int, Int> {
        val clampedZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val tileCount = 1 shl clampedZoom
        val n = tileCount.toDouble()
        val tx = floor(lonToWorldX(lon, n)).toInt().coerceIn(0, tileCount - 1)
        val ty = floor(latToWorldY(lat, n)).toInt().coerceIn(0, tileCount - 1)
        return Pair(tx, ty)
    }
}

data class MapViewport(
    val centerLat: Double,
    val centerLon: Double,
    val zoom: Int,
    val tileSizePx: Double,
    val viewportWidthPx: Double,
    val viewportHeightPx: Double,
    val panOffsetXPx: Double = 0.0,
    val panOffsetYPx: Double = 0.0,
) {
    private val worldSizePx: Double = WebMercator.worldSizePx(zoom, tileSizePx)
    private val centerWorldX: Double = WebMercator.lonToWorldX(centerLon, worldSizePx)
    private val centerWorldY: Double = WebMercator.latToWorldY(centerLat, worldSizePx)

    fun tileTopLeft(tx: Int, ty: Int): MapScreenPoint {
        val tileWorldX = tx * tileSizePx
        val tileWorldY = ty * tileSizePx
        val screenX = (tileWorldX - centerWorldX) + (viewportWidthPx / 2.0) + panOffsetXPx
        val screenY = (tileWorldY - centerWorldY) + (viewportHeightPx / 2.0) + panOffsetYPx
        return MapScreenPoint(screenX.toFloat(), screenY.toFloat())
    }

    fun latLonToScreen(lat: Double, lon: Double): MapScreenPoint {
        val worldX = WebMercator.lonToWorldX(lon, worldSizePx)
        val worldY = WebMercator.latToWorldY(lat, worldSizePx)
        val screenX = (worldX - centerWorldX) + (viewportWidthPx / 2.0) + panOffsetXPx
        val screenY = (worldY - centerWorldY) + (viewportHeightPx / 2.0) + panOffsetYPx
        return MapScreenPoint(screenX.toFloat(), screenY.toFloat())
    }

    fun markerTopLeft(
        lat: Double,
        lon: Double,
        markerWidthPx: Double,
        markerHeightPx: Double = markerWidthPx,
    ): MapScreenPoint {
        val worldX = WebMercator.lonToWorldX(lon, worldSizePx)
        val worldY = WebMercator.latToWorldY(lat, worldSizePx)
        val screenX = (worldX - centerWorldX) + (viewportWidthPx / 2.0) + panOffsetXPx - (markerWidthPx / 2.0)
        val screenY = (worldY - centerWorldY) + (viewportHeightPx / 2.0) + panOffsetYPx - (markerHeightPx / 2.0)
        return MapScreenPoint(screenX.toFloat(), screenY.toFloat())
    }

    fun screenToLatLon(screenX: Double, screenY: Double): Coordinate {
        val worldX = centerWorldX + (screenX - (viewportWidthPx / 2.0) - panOffsetXPx)
        val worldY = centerWorldY + (screenY - (viewportHeightPx / 2.0) - panOffsetYPx)
        return Coordinate(
            lat = WebMercator.worldYToLat(worldY, worldSizePx),
            lon = WebMercator.worldXToLon(worldX, worldSizePx),
        )
    }

    fun centerAfterPan(dragOffsetXPx: Double, dragOffsetYPx: Double): Coordinate {
        val newWorldX = centerWorldX - dragOffsetXPx
        val newWorldY = centerWorldY - dragOffsetYPx
        return Coordinate(
            lat = WebMercator.worldYToLat(newWorldY, worldSizePx),
            lon = WebMercator.worldXToLon(newWorldX, worldSizePx),
        )
    }
}
