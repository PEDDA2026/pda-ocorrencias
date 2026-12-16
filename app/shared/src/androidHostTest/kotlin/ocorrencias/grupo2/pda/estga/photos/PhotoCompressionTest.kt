package ocorrencias.grupo2.pda.estga.photos

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhotoCompressionTest {

    @Test
    fun calculateInSampleSizeSubsamplesHighResolutionPhotosToAvoidOom() {
        // 48 MP (8000x6000) -> inSampleSize = 4 -> 2000x1500 before exact scale to 1600x1200
        assertEquals(4, calculateInSampleSize(8000, 6000, DEFAULT_MAX_SIDE_PX))
        // 12 MP (4000x3000) -> inSampleSize = 2 -> 2000x1500
        assertEquals(2, calculateInSampleSize(4000, 3000, DEFAULT_MAX_SIDE_PX))
        // Exact double (3200x2400) -> inSampleSize = 2 -> 1600x1200
        assertEquals(2, calculateInSampleSize(3200, 2400, DEFAULT_MAX_SIDE_PX))
        // Portrait orientation uses longest side
        assertEquals(2, calculateInSampleSize(3000, 4000, DEFAULT_MAX_SIDE_PX))
    }

    @Test
    fun calculateInSampleSizeReturnsOneForSmallOrInvalidDimensions() {
        assertEquals(1, calculateInSampleSize(1600, 1200, DEFAULT_MAX_SIDE_PX))
        assertEquals(1, calculateInSampleSize(800, 600, DEFAULT_MAX_SIDE_PX))
        assertEquals(1, calculateInSampleSize(0, 600, DEFAULT_MAX_SIDE_PX))
        assertEquals(1, calculateInSampleSize(800, -1, DEFAULT_MAX_SIDE_PX))
        assertEquals(1, calculateInSampleSize(800, 600, 0))
    }

    @Test
    fun calculateScaleFactorScalesDownWithoutUpscaling() {
        assertEquals(0.8f, calculateScaleFactor(2000, 1500, 1600), 0.0001f)
        assertEquals(0.8f, calculateScaleFactor(1500, 2000, 1600), 0.0001f)
        assertEquals(1f, calculateScaleFactor(1600, 1200, 1600), 0.0001f)
        assertEquals(1f, calculateScaleFactor(640, 480, 1600), 0.0001f)
    }

    @Test
    fun remainingPhotoSlotsClampsWithinZeroAndMax() {
        assertEquals(6, remainingPhotoSlots(0))
        assertEquals(1, remainingPhotoSlots(5))
        assertEquals(0, remainingPhotoSlots(6))
        assertEquals(0, remainingPhotoSlots(9))
        assertEquals(6, remainingPhotoSlots(-2))
    }

    @Test
    fun trimToRemainingKeepsAllWhenWithinLimit() {
        val result = trimToRemaining(listOf("a", "b"), remaining = 4)
        assertEquals(listOf("a", "b"), result.kept)
        assertEquals(0, result.discardedCount)
    }

    @Test
    fun trimToRemainingTruncatesOverflowFromOpenDocumentFallback() {
        val result = trimToRemaining(listOf("1", "2", "3", "4", "5"), remaining = 2)
        assertEquals(listOf("1", "2"), result.kept)
        assertEquals(3, result.discardedCount)

        val singleSlot = trimToRemaining(listOf("1", "2", "3"), remaining = 1)
        assertEquals(listOf("1"), singleSlot.kept)
        assertEquals(2, singleSlot.discardedCount)

        val zeroSlots = trimToRemaining(listOf("1", "2"), remaining = 0)
        assertTrue(zeroSlots.kept.isEmpty())
        assertEquals(2, zeroSlots.discardedCount)
    }

    @Test
    fun formatTrimmedPhotosWarningHandlesSingularAndPlural() {
        assertEquals(
            "Só podes adicionar mais 1 foto (1 foto extra foi ignorada).",
            formatTrimmedPhotosWarning(remaining = 1, discardedCount = 1),
        )
        assertEquals(
            "Só podes adicionar mais 2 fotos (3 fotos extras foram ignoradas).",
            formatTrimmedPhotosWarning(remaining = 2, discardedCount = 3),
        )
        assertEquals(
            "Limite máximo de 6 fotos atingido.",
            formatTrimmedPhotosWarning(remaining = 0, discardedCount = 2),
        )
    }

    @Test
    fun qualityStepsRespectInitialQuality() {
        assertEquals(listOf(80, 70, 60, 50, 40), qualitySteps(80))
        assertEquals(listOf(65, 60, 50, 40), qualitySteps(65))
        assertEquals(listOf(40), qualitySteps(40))
    }

    @Test
    fun normalizeJpegFileNameUsesJpgExtensionAndFallback() {
        assertEquals("buraco.jpg", normalizeJpegFileName("buraco.PNG", 123L))
        assertEquals("IMG_001.jpg", normalizeJpegFileName("IMG_001.heic", 123L))
        assertEquals("photo_999.jpg", normalizeJpegFileName(null, 999L))
        assertEquals("photo_999.jpg", normalizeJpegFileName("   ", 999L))
    }
}
