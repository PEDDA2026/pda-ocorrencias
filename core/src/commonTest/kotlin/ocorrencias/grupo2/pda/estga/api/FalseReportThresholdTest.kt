package ocorrencias.grupo2.pda.estga.api

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FalseReportThresholdTest {

    @Test
    fun `flags only when total votes reach minimum and invalidations reach percentage`() {
        val threshold = FalseReportThreshold.DEFAULT

        assertFalse(threshold.isPossibleFalseReport(validationsCount = 0, invalidationsCount = 0))
        assertFalse(threshold.isPossibleFalseReport(validationsCount = 0, invalidationsCount = 9))
        assertFalse(threshold.isPossibleFalseReport(validationsCount = 9, invalidationsCount = 0))
        assertFalse(threshold.isPossibleFalseReport(validationsCount = 9, invalidationsCount = 1))
        assertTrue(threshold.isPossibleFalseReport(validationsCount = 8, invalidationsCount = 2))
        assertTrue(threshold.isPossibleFalseReport(validationsCount = 0, invalidationsCount = 10))
        assertTrue(threshold.isPossibleFalseReport(validationsCount = 12, invalidationsCount = 3))
        assertFalse(threshold.isPossibleFalseReport(validationsCount = 13, invalidationsCount = 3))
    }

    @Test
    fun `supports custom thresholds`() {
        val threshold = FalseReportThreshold(minTotalVotes = 5, minInvalidationPercent = 40)

        assertFalse(threshold.isPossibleFalseReport(validationsCount = 2, invalidationsCount = 2))
        assertFalse(threshold.isPossibleFalseReport(validationsCount = 4, invalidationsCount = 1))
        assertTrue(threshold.isPossibleFalseReport(validationsCount = 3, invalidationsCount = 2))
    }

    @Test
    fun `rejects invalid threshold parameters`() {
        assertFailsWith<IllegalArgumentException> { FalseReportThreshold(minTotalVotes = 0) }
        assertFailsWith<IllegalArgumentException> { FalseReportThreshold(minTotalVotes = -1) }
        assertFailsWith<IllegalArgumentException> { FalseReportThreshold(minInvalidationPercent = 0) }
        assertFailsWith<IllegalArgumentException> { FalseReportThreshold(minInvalidationPercent = -10) }
        assertFailsWith<IllegalArgumentException> { FalseReportThreshold(minInvalidationPercent = 101) }
    }
}
