package ocorrencias.grupo2.pda.estga.photos

import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.module
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotosStorageAndRoutesTest {

    private lateinit var tempDir: Path
    private lateinit var storage: PhotosStorage

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("pda-photos-test")
        storage = PhotosStorage(photosDir = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.toFile().deleteRecursively()
    }

    @Test
    fun `loadDefault returns packaged default jpeg`() {
        val loaded = storage.loadDefault()
        assertTrue(loaded.isDefault)
        assertTrue(loaded.bytes.isNotEmpty())
        assertEquals(ContentType.Image.JPEG, loaded.contentType)
    }

    @Test
    fun `save stores image and loadOrDefault returns exact bytes`() {
        val ref = storage.save(sampleJpegBytes)
        assertTrue(ref.endsWith(".jpeg"))

        val loaded = storage.loadOrDefault(ref)
        assertFalse(loaded.isDefault)
        assertEquals(ContentType.Image.JPEG, loaded.contentType)
        assertContentEquals(sampleJpegBytes, loaded.bytes)

        assertTrue(storage.delete(ref))
        assertTrue(storage.loadOrDefault(ref).isDefault)
    }

    @Test
    fun `loadOrDefault falls back to default for missing or traversal refs`() {
        val defaultPhoto = storage.loadDefault()

        val missing = storage.loadOrDefault("nao_existe.jpeg")
        assertTrue(missing.isDefault)
        assertContentEquals(defaultPhoto.bytes, missing.bytes)

        val traversal1 = storage.loadOrDefault("../default/default.jpeg")
        assertTrue(traversal1.isDefault)
        assertContentEquals(defaultPhoto.bytes, traversal1.bytes)

        val traversal2 = storage.loadOrDefault("..\\segredo.png")
        assertTrue(traversal2.isDefault)
        assertContentEquals(defaultPhoto.bytes, traversal2.bytes)
    }

    @Test
    fun `save rejects empty invalid or oversized bytes`() {
        val emptyError = assertFailsWith<ErroNegocio> {
            storage.save(byteArrayOf())
        }
        assertEquals(HttpStatusCode.BadRequest, emptyError.codigoHttp)

        val invalidError = assertFailsWith<ErroNegocio> {
            storage.save("nao-e-imagem".encodeToByteArray())
        }
        assertEquals(HttpStatusCode.BadRequest, invalidError.codigoHttp)

        val smallLimitStorage = PhotosStorage(photosDir = tempDir, maxSizeBytes = 4)
        val tooLargeError = assertFailsWith<ErroNegocio> {
            smallLimitStorage.save(sampleJpegBytes)
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, tooLargeError.codigoHttp)
    }

    @Test
    fun `GET photos endpoints serve saved photo and fallback to default`() = testApplication {
        val savedRef = storage.save(samplePngBytes)
        val expectedDefault = storage.loadDefault().bytes

        application {
            module(photosStorage = storage)
        }

        val defaultResponse = client.get("/photos/default")
        assertEquals(HttpStatusCode.OK, defaultResponse.status)
        assertEquals(ContentType.Image.JPEG, defaultResponse.contentType())
        assertContentEquals(expectedDefault, defaultResponse.readRawBytes())

        val existingResponse = client.get("/photos/$savedRef")
        assertEquals(HttpStatusCode.OK, existingResponse.status)
        assertEquals(ContentType.Image.PNG, existingResponse.contentType())
        assertContentEquals(samplePngBytes, existingResponse.readRawBytes())

        val missingResponse = client.get("/photos/inexistente.jpeg")
        assertEquals(HttpStatusCode.OK, missingResponse.status)
        assertEquals(ContentType.Image.JPEG, missingResponse.contentType())
        assertContentEquals(expectedDefault, missingResponse.readRawBytes())

        val traversalResponse = client.get("/photos/..%2Fsegredo.jpeg")
        assertEquals(HttpStatusCode.OK, traversalResponse.status)
        assertEquals(ContentType.Image.JPEG, traversalResponse.contentType())
        assertContentEquals(expectedDefault, traversalResponse.readRawBytes())
    }

    private companion object {
        val sampleJpegBytes = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01,
            0xFF.toByte(), 0xD9.toByte(),
        )

        val samplePngBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x02, 0x00, 0x00, 0x00, 0x90.toByte(), 0x77, 0x53,
            0xDE.toByte(), 0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41,
            0x54, 0x78, 0x9C.toByte(), 0x63, 0x60, 0x9D.toByte(), 0x96.toByte(), 0x09,
            0x00, 0x01, 0xA8.toByte(), 0x01, 0x05, 0xC4.toByte(), 0x70, 0x51,
            0xDC.toByte(), 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E,
            0x44, 0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
        )
    }
}
