package ocorrencias.grupo2.pda.estga.common

import kotlin.test.Test
import kotlin.test.assertEquals

class RelativeTimeTest {

    private val baseNow = 1_700_000_000_000L

    @Test
    fun `returns agora for less than one minute or future instant`() {
        assertEquals("agora", relativeTime(baseNow, baseNow))
        assertEquals("agora", relativeTime(baseNow - 59_999L, baseNow))
        assertEquals("agora", relativeTime(baseNow + 10_000L, baseNow))
    }

    @Test
    fun `returns minutes between 1 and 59 minutes`() {
        assertEquals("há 1 min", relativeTime(baseNow - 60_000L, baseNow))
        assertEquals("há 5 min", relativeTime(baseNow - 5 * 60_000L, baseNow))
        assertEquals("há 59 min", relativeTime(baseNow - 59 * 60_000L, baseNow))
    }

    @Test
    fun `returns hours between 1 and 23 hours`() {
        assertEquals("há 1 h", relativeTime(baseNow - 60 * 60_000L, baseNow))
        assertEquals("há 2 h", relativeTime(baseNow - 2 * 3_600_000L, baseNow))
        assertEquals("há 23 h", relativeTime(baseNow - 23 * 3_600_000L, baseNow))
    }

    @Test
    fun `returns days for 24 hours or more`() {
        assertEquals("há 1 dia", relativeTime(baseNow - 24 * 3_600_000L, baseNow))
        assertEquals("há 3 dias", relativeTime(baseNow - 3 * 86_400_000L, baseNow))
        assertEquals("há 14 dias", relativeTime(baseNow - 14 * 86_400_000L, baseNow))
    }

    @Test
    fun `relativeTimeFromMinutes formats minutes hours and days`() {
        assertEquals("agora", relativeTimeFromMinutes(0))
        assertEquals("há 5 min", relativeTimeFromMinutes(5))
        assertEquals("há 2 h", relativeTimeFromMinutes(120))
        assertEquals("há 3 dias", relativeTimeFromMinutes(3 * 1440))
    }

    @Test
    fun `TimeFormatter implementation formats consistently`() {
        val formatter: TimeFormatter = RelativeTimeFormatter()
        assertEquals("agora", formatter.format(baseNow, baseNow))
        assertEquals("há 5 min", formatter.format(baseNow - 5 * 60_000L, baseNow))
        assertEquals("há 2 h", formatter.format(baseNow - 2 * 3_600_000L, baseNow))
        assertEquals("há 3 dias", formatter.format(baseNow - 3 * 86_400_000L, baseNow))
    }
}
