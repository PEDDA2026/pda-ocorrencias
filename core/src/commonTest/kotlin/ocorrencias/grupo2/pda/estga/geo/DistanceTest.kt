package ocorrencias.grupo2.pda.estga.geo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DistanceTest {

    @Test
    fun `same point gives 0 m`() {
        val ua = Coordinate(40.6303, -8.6575)

        assertEquals(0.0, distanceMeters(ua, ua), absoluteTolerance = 1e-9)
    }

    @Test
    fun `short distance from University of Aveiro to Aveiro train station is accurate within 1 percent`() {
        val universityOfAveiro = Coordinate(40.6303, -8.6575)
        val aveiroStation = Coordinate(40.6435, -8.6408)

        val distance = distanceMeters(universityOfAveiro, aveiroStation)

        assertWithinPercent(expected = 2_035.0, actual = distance, tolerancePercent = 1.0)
    }

    @Test
    fun `medium distance from Aveiro to Porto is accurate within 1 percent`() {
        val aveiro = Coordinate(40.6405, -8.6538)
        val porto = Coordinate(41.1579, -8.6291)

        val distance = distanceMeters(aveiro, porto)

        assertWithinPercent(expected = 57_570.0, actual = distance, tolerancePercent = 1.0)
    }

    @Test
    fun `long distance from Lisbon to Faro is accurate within 1 percent`() {
        val lisbon = Coordinate(38.7223, -9.1393)
        val faro = Coordinate(37.0194, -7.9304)

        val distance = distanceMeters(lisbon, faro)

        assertWithinPercent(expected = 217_060.0, actual = distance, tolerancePercent = 1.0)
    }

    @Test
    fun `distance is symmetric`() {
        val aveiro = Coordinate(40.6405, -8.6538)
        val porto = Coordinate(41.1579, -8.6291)

        assertEquals(
            distanceMeters(aveiro, porto),
            distanceMeters(porto, aveiro),
            absoluteTolerance = 1e-9,
        )
    }

    @Test
    fun `antimeridian crossing computes shortest arc`() {
        val west = Coordinate(0.0, 179.9)
        val east = Coordinate(0.0, -179.9)

        val distance = distanceMeters(west, east)

        assertWithinPercent(expected = 22_239.0, actual = distance, tolerancePercent = 1.0)
    }

    @Test
    fun `antipodal points return half earth circumference without NaN`() {
        val origin = Coordinate(0.0, 0.0)
        val antipode = Coordinate(0.0, 180.0)

        val distance = distanceMeters(origin, antipode)

        assertTrue(distance.isFinite())
        assertEquals(PI * EARTH_RADIUS_METERS, distance, absoluteTolerance = 1e-6)
    }

    @Test
    fun `boundary coordinates are accepted`() {
        val northPole = Coordinate(90.0, 180.0)
        val southPole = Coordinate(-90.0, -180.0)

        assertEquals(PI * EARTH_RADIUS_METERS, distanceMeters(northPole, southPole), absoluteTolerance = 1e-6)
    }

    @Test
    fun `latitude 91 is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            Coordinate(91.0, 0.0)
        }
    }

    @Test
    fun `out of range and non finite coordinates are rejected`() {
        assertFailsWith<IllegalArgumentException> { Coordinate(-91.0, 0.0) }
        assertFailsWith<IllegalArgumentException> { Coordinate(0.0, 181.0) }
        assertFailsWith<IllegalArgumentException> { Coordinate(0.0, -181.0) }
        assertFailsWith<IllegalArgumentException> { Coordinate(Double.NaN, 0.0) }
        assertFailsWith<IllegalArgumentException> { Coordinate(0.0, Double.NaN) }
        assertFailsWith<IllegalArgumentException> { Coordinate(Double.POSITIVE_INFINITY, 0.0) }
        assertFailsWith<IllegalArgumentException> { Coordinate(0.0, Double.NEGATIVE_INFINITY) }
    }

    private fun assertWithinPercent(expected: Double, actual: Double, tolerancePercent: Double) {
        val maxDelta = expected * (tolerancePercent / 100.0)
        assertTrue(
            abs(actual - expected) <= maxDelta,
            "Expected $actual m to be within $tolerancePercent% (±$maxDelta m) of $expected m.",
        )
    }
}
