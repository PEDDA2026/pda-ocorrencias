package ocorrencias.grupo2.pda.estga.services

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopImageCompressorTest {

    private val compressor = DesktopImageCompressor()

    @Test
    fun `compress scales large landscape image so longest side is at most 1600 px`() {
        val rawPng = createImageBytes(width = 3200, height = 1800, format = "png", withAlpha = false)

        val compressed = compressor.compress(rawPng)

        assertNotNull(compressed)
        assertEquals(SupportedImageFormat.JPEG, compressor.detectFormat(compressed))
        assertTrue(compressed.size <= DesktopImageCompressor.DEFAULT_MAX_SIZE_BYTES)

        val decoded = ImageIO.read(ByteArrayInputStream(compressed))
        assertNotNull(decoded)
        assertTrue(max(decoded.width, decoded.height) <= 1600)
        assertEquals(1600, decoded.width)
        assertEquals(900, decoded.height)
    }

    @Test
    fun `compress scales large portrait image preserving aspect ratio`() {
        val rawJpeg = createImageBytes(width = 1800, height = 3200, format = "jpg", withAlpha = false)

        val compressed = compressor.compress(rawJpeg)

        assertNotNull(compressed)
        val decoded = ImageIO.read(ByteArrayInputStream(compressed))
        assertNotNull(decoded)
        assertEquals(900, decoded.width)
        assertEquals(1600, decoded.height)
    }

    @Test
    fun `compress does not upscale small png with alpha and converts cleanly to jpeg`() {
        val rawPng = createImageBytes(width = 640, height = 480, format = "png", withAlpha = true)

        val photo = compressor.compressToLocalPhoto(rawPng, "captura.PNG")

        assertNotNull(photo)
        assertEquals("captura.jpg", photo.fileName)
        assertEquals(SupportedImageFormat.JPEG, compressor.detectFormat(photo.bytes))

        val decoded = ImageIO.read(ByteArrayInputStream(photo.bytes))
        assertNotNull(decoded)
        assertEquals(640, decoded.width)
        assertEquals(480, decoded.height)
    }

    @Test
    fun `compress rejects empty or non-image bytes`() {
        assertNull(compressor.compress(ByteArray(0)))
        assertNull(compressor.compress("isto nao e uma imagem".encodeToByteArray()))
    }

    @Test
    fun `hasSupportedExtension accepts only jpg jpeg png and webp`() {
        assertTrue(compressor.hasSupportedExtension("foto.jpg"))
        assertTrue(compressor.hasSupportedExtension("foto.JPEG"))
        assertTrue(compressor.hasSupportedExtension("foto.png"))
        assertTrue(compressor.hasSupportedExtension("foto.WebP"))

        assertFalse(compressor.hasSupportedExtension("documento.pdf"))
        assertFalse(compressor.hasSupportedExtension("animacao.gif"))
        assertFalse(compressor.hasSupportedExtension("sem_extensao"))
    }

    private fun createImageBytes(
        width: Int,
        height: Int,
        format: String,
        withAlpha: Boolean,
    ): ByteArray {
        val type = if (withAlpha) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB
        val image = BufferedImage(width, height, type)
        val g = image.createGraphics()
        try {
            g.color = if (withAlpha) Color(5, 150, 105, 180) else Color(5, 150, 105)
            g.fillRect(0, 0, width, height)
            g.color = Color.WHITE
            g.fillOval(width / 4, height / 4, width / 2, height / 2)
        } finally {
            g.dispose()
        }
        val out = ByteArrayOutputStream()
        assertTrue(ImageIO.write(image, format, out))
        return out.toByteArray()
    }
}
