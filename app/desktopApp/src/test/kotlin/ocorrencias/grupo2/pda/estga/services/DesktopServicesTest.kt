package ocorrencias.grupo2.pda.estga.services

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopServicesTest {

    @Test
    fun `choosePhotos returns empty and skips picker when max is zero or negative`() {
        var pickerCalled = false
        val services = DesktopServices(
            filePicker = { _, _ ->
                pickerCalled = true
                emptyList()
            },
        )

        assertEquals(emptyList(), services.choosePhotos(0))
        assertEquals(emptyList(), services.choosePhotos(-2))
        assertFalse(pickerCalled)
    }

    @Test
    fun `choosePhotos cuts selected list to remaining maximum and filters invalid files`() {
        val tempDir = Files.createTempDirectory("pda-desktop-photos-test").toFile()
        try {
            val valid1 = writeTestImage(File(tempDir, "foto1.png"), 2000, 1000, "png")
            val disguised = File(tempDir, "falsa.jpg").apply { writeText("texto simples") }
            val unsupported = File(tempDir, "doc.pdf").apply { writeText("%PDF-1.4") }
            val valid2 = writeTestImage(File(tempDir, "foto2.jpg"), 800, 600, "jpg")
            val valid3 = writeTestImage(File(tempDir, "foto3.png"), 400, 400, "png")

            val services = DesktopServices(
                filePicker = { _, _ -> listOf(valid1, disguised, unsupported, valid2, valid3) },
            )

            val chosen = services.choosePhotos(max = 2)

            assertEquals(2, chosen.size)
            assertEquals(listOf("foto1.jpg", "foto2.jpg"), chosen.map { it.fileName })
            chosen.forEach { photo ->
                assertEquals(
                    SupportedImageFormat.JPEG,
                    DesktopImageCompressor.Default.detectFormat(photo.bytes),
                )
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `remainingPhotoSlots computes remaining slots from maximum of 6`() {
        assertEquals(6, DesktopServices.remainingPhotoSlots(0))
        assertEquals(2, DesktopServices.remainingPhotoSlots(4))
        assertEquals(0, DesktopServices.remainingPhotoSlots(6))
        assertEquals(0, DesktopServices.remainingPhotoSlots(9))
    }

    @Test
    fun `resolveServerUrl prioritizes PDA_SERVIDOR_URL over PDA_SERVIDOR_URL_DESKTOP and fallback`() {
        assertEquals(
            "http://api.exemplo:8080",
            DesktopServices.resolveServerUrl(
                env = mapOf(
                    "PDA_SERVIDOR_URL" to "http://api.exemplo:8080",
                    "PDA_SERVIDOR_URL_DESKTOP" to "http://desktop.exemplo:8080",
                )::get,
                fallback = "http://localhost:8080",
            ),
        )
        assertEquals(
            "http://desktop.exemplo:8080",
            DesktopServices.resolveServerUrl(
                env = mapOf("PDA_SERVIDOR_URL_DESKTOP" to "http://desktop.exemplo:8080")::get,
                fallback = "http://localhost:8080",
            ),
        )
        assertEquals(
            "http://localhost:8080",
            DesktopServices.resolveServerUrl(
                env = { null },
                fallback = "http://localhost:8080",
            ),
        )
    }

    @Test
    fun `openLink validates http and https urls before delegating`() {
        val opened = mutableListOf<URI>()
        val services = DesktopServices(urlOpener = { uri -> opened += uri; true })

        assertTrue(services.openLink("https://www.ua.pt/ocorrencias"))
        assertEquals(listOf(URI("https://www.ua.pt/ocorrencias")), opened)

        assertFalse(services.openLink(""))
        assertFalse(services.openLink("file:///etc/passwd"))
        assertFalse(services.openLink("nao e um url"))
        assertEquals(1, opened.size)
    }

    private fun writeTestImage(file: File, width: Int, height: Int, format: String): File {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.color = Color(30, 68, 179)
            g.fillRect(0, 0, width, height)
        } finally {
            g.dispose()
        }
        assertTrue(ImageIO.write(image, format, file))
        return file
    }
}
