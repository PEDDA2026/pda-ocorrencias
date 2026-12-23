package ocorrencias.grupo2.pda.estga.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebMercatorProjectionTest {

    private val cities = listOf(
        "Aveiro" to (40.6303 to -8.6575),
        "Porto" to (41.1579 to -8.6291),
        "Lisbon" to (38.7223 to -9.1393),
    )

    private val densities = listOf(1.0, 1.5, 2.0, 2.75, 3.0, 3.5)

    @Test
    fun zeroDriftBetweenMarkersAndTilesAcrossAllZoomsAndDensities() {
        for (density in densities) {
            val tileSizePx = (256.0 * density).roundToInt().toDouble()
            val viewportWidthPx = 412.0 * density
            val viewportHeightPx = 700.0 * density

            for (zoom in WebMercator.MIN_ZOOM..WebMercator.MAX_ZOOM) {
                val n = (1 shl zoom).toDouble()

                for ((cityName, coords) in cities) {
                    val (lat, lon) = coords
                    val viewport = MapViewport(
                        centerLat = lat + 0.0015,
                        centerLon = lon - 0.0015,
                        zoom = zoom,
                        tileSizePx = tileSizePx,
                        viewportWidthPx = viewportWidthPx,
                        viewportHeightPx = viewportHeightPx,
                        panOffsetXPx = 37.5 * density,
                        panOffsetYPx = -21.25 * density,
                    )

                    val latRad = lat * PI / 180.0
                    val fracTx = (lon + 180.0) / 360.0 * n
                    val fracTy = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
                    val (tx, ty) = WebMercator.latLonToTileCoords(lat, lon, zoom)

                    assertEquals(floor(fracTx).toInt(), tx, "$cityName tx mismatch at zoom $zoom")
                    assertEquals(floor(fracTy).toInt(), ty, "$cityName ty mismatch at zoom $zoom")

                    val tileOrigin = viewport.tileTopLeft(tx, ty)
                    val expectedX = (tileOrigin.x + (fracTx - tx) * tileSizePx).toFloat()
                    val expectedY = (tileOrigin.y + (fracTy - ty) * tileSizePx).toFloat()
                    val actual = viewport.latLonToScreen(lat, lon)

                    assertTrue(
                        abs(actual.x - expectedX) <= 0.01f,
                        "$cityName X drift at zoom=$zoom density=$density: actual=${actual.x} expected=$expectedX",
                    )
                    assertTrue(
                        abs(actual.y - expectedY) <= 0.01f,
                        "$cityName Y drift at zoom=$zoom density=$density: actual=${actual.y} expected=$expectedY",
                    )
                }
            }

            for (zoom in WebMercator.MIN_ZOOM..12) {
                val viewport = MapViewport(
                    centerLat = 40.6303,
                    centerLon = -8.6575,
                    zoom = zoom,
                    tileSizePx = tileSizePx,
                    viewportWidthPx = viewportWidthPx,
                    viewportHeightPx = viewportHeightPx,
                )
                val n = (1 shl zoom).toDouble()

                for ((cityName, coords) in cities) {
                    val (lat, lon) = coords
                    val latRad = lat * PI / 180.0
                    val fracTx = (lon + 180.0) / 360.0 * n
                    val fracTy = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
                    val (tx, ty) = WebMercator.latLonToTileCoords(lat, lon, zoom)

                    val tileOrigin = viewport.tileTopLeft(tx, ty)
                    val expectedX = (tileOrigin.x + (fracTx - tx) * tileSizePx).toFloat()
                    val expectedY = (tileOrigin.y + (fracTy - ty) * tileSizePx).toFloat()
                    val actual = viewport.latLonToScreen(lat, lon)

                    assertTrue(
                        abs(actual.x - expectedX) <= 0.01f,
                        "$cityName shared-viewport X drift at zoom=$zoom density=$density: actual=${actual.x} expected=$expectedX",
                    )
                    assertTrue(
                        abs(actual.y - expectedY) <= 0.01f,
                        "$cityName shared-viewport Y drift at zoom=$zoom density=$density: actual=${actual.y} expected=$expectedY",
                    )
                }
            }
        }
    }

    @Test
    fun centerCoordinateMapsToViewportCenterPlusPanOffset() {
        val centerLat = 40.6303
        val centerLon = -8.6575

        for (density in densities) {
            val tileSizePx = (256.0 * density).roundToInt().toDouble()
            val width = 400.0 * density
            val height = 800.0 * density
            val panX = 48.0 * density
            val panY = -32.0 * density

            for (zoom in listOf(0, 5, 10, 13, 18)) {
                val viewport = MapViewport(
                    centerLat = centerLat,
                    centerLon = centerLon,
                    zoom = zoom,
                    tileSizePx = tileSizePx,
                    viewportWidthPx = width,
                    viewportHeightPx = height,
                    panOffsetXPx = panX,
                    panOffsetYPx = panY,
                )

                val centerPoint = viewport.latLonToScreen(centerLat, centerLon)
                assertEquals((width / 2.0 + panX).toFloat(), centerPoint.x, 0.01f)
                assertEquals((height / 2.0 + panY).toFloat(), centerPoint.y, 0.01f)
            }
        }
    }

    @Test
    fun adjacentTilesStitchWithExactTileSizeSpacing() {
        for (density in densities) {
            val tileSizePx = (256.0 * density).roundToInt().toDouble()
            val viewport = MapViewport(
                centerLat = 40.6303,
                centerLon = -8.6575,
                zoom = 13,
                tileSizePx = tileSizePx,
                viewportWidthPx = 1080.0,
                viewportHeightPx = 1920.0,
            )
            val (cx, cy) = WebMercator.latLonToTileCoords(40.6303, -8.6575, 13)
            val origin = viewport.tileTopLeft(cx, cy)
            val east = viewport.tileTopLeft(cx + 1, cy)
            val south = viewport.tileTopLeft(cx, cy + 1)

            assertEquals(tileSizePx.toFloat(), east.x - origin.x, 0.01f)
            assertEquals(origin.y, east.y, 0.01f)
            assertEquals(origin.x, south.x, 0.01f)
            assertEquals(tileSizePx.toFloat(), south.y - origin.y, 0.01f)
        }
    }

    @Test
    fun markerTopLeftCentersMarkerExactlyOnLatLonAcrossDensities() {
        val lat = 41.1579
        val lon = -8.6291

        for (density in densities) {
            val tileSizePx = (256.0 * density).roundToInt().toDouble()
            val pinPx = 36.0 * density
            val viewport = MapViewport(
                centerLat = 40.6303,
                centerLon = -8.6575,
                zoom = 11,
                tileSizePx = tileSizePx,
                viewportWidthPx = 412.0 * density,
                viewportHeightPx = 700.0 * density,
            )

            val center = viewport.latLonToScreen(lat, lon)
            val topLeft = viewport.markerTopLeft(lat, lon, pinPx, pinPx)

            assertEquals(center.x, topLeft.x + (pinPx / 2.0).toFloat(), 0.01f)
            assertEquals(center.y, topLeft.y + (pinPx / 2.0).toFloat(), 0.01f)
        }
    }

    @Test
    fun screenToLatLonRoundTripsAcrossZooms() {
        for (density in listOf(1.0, 2.0, 3.0)) {
            val tileSizePx = (256.0 * density).roundToInt().toDouble()
            val viewportWidthPx = 1080.0
            val viewportHeightPx = 1920.0

            for (zoom in 2..18) {
                val viewport = MapViewport(
                    centerLat = 40.6303,
                    centerLon = -8.6575,
                    zoom = zoom,
                    tileSizePx = tileSizePx,
                    viewportWidthPx = viewportWidthPx,
                    viewportHeightPx = viewportHeightPx,
                    panOffsetXPx = 15.0,
                    panOffsetYPx = -25.0,
                )

                for ((cityName, coords) in cities) {
                    val (lat, lon) = coords
                    val screen = viewport.latLonToScreen(lat, lon)
                    val recovered = viewport.screenToLatLon(screen.x.toDouble(), screen.y.toDouble())

                    assertTrue(
                        abs(recovered.lat - lat) <= 1e-4,
                        "$cityName lat round-trip failed at zoom=$zoom density=$density: ${recovered.lat} vs $lat",
                    )
                    assertTrue(
                        abs(recovered.lon - lon) <= 1e-4,
                        "$cityName lon round-trip failed at zoom=$zoom density=$density: ${recovered.lon} vs $lon",
                    )
                }
            }
        }
    }

    @Test
    fun centerAfterPanMatchesPointPreviouslyAtOppositeOffset() {
        val width = 1080.0
        val height = 1920.0
        val dragX = 145.0
        val dragY = -230.0

        for (density in listOf(1.0, 2.75, 3.5)) {
            val tileSizePx = (256.0 * density).roundToInt().toDouble()
            val viewport = MapViewport(
                centerLat = 40.6303,
                centerLon = -8.6575,
                zoom = 13,
                tileSizePx = tileSizePx,
                viewportWidthPx = width,
                viewportHeightPx = height,
            )

            val expectedCenter = viewport.screenToLatLon(width / 2.0 - dragX, height / 2.0 - dragY)
            val actualCenter = viewport.centerAfterPan(dragX, dragY)

            assertEquals(expectedCenter.lat, actualCenter.lat, 1e-7)
            assertEquals(expectedCenter.lon, actualCenter.lon, 1e-7)
        }
    }

    @Test
    fun extremeLatitudesAreClampedWithoutNaNOrInfinity() {
        val extremeLats = listOf(-90.0, -89.9999, 89.9999, 90.0, -120.0, 120.0)
        val viewport = MapViewport(
            centerLat = 40.6303,
            centerLon = -8.6575,
            zoom = 5,
            tileSizePx = 512.0,
            viewportWidthPx = 1080.0,
            viewportHeightPx = 1920.0,
        )

        for (lat in extremeLats) {
            val point = viewport.latLonToScreen(lat, -8.6575)
            assertTrue(point.x.isFinite(), "x must be finite for lat=$lat")
            assertTrue(point.y.isFinite(), "y must be finite for lat=$lat")

            val (tx, ty) = WebMercator.latLonToTileCoords(lat, -8.6575, 5)
            assertTrue(tx in 0 until 32, "tx out of bounds for lat=$lat: $tx")
            assertTrue(ty in 0 until 32, "ty out of bounds for lat=$lat: $ty")
        }

        val clampedNorth = WebMercator.worldYToLat(-10000.0, 512.0)
        val clampedSouth = WebMercator.worldYToLat(10000.0, 512.0)
        assertTrue(clampedNorth.isFinite() && clampedNorth in WebMercator.MIN_LAT..WebMercator.MAX_LAT)
        assertTrue(clampedSouth.isFinite() && clampedSouth in WebMercator.MIN_LAT..WebMercator.MAX_LAT)
    }
}
