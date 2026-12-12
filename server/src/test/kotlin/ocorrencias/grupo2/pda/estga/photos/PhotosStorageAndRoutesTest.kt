package ocorrencias.grupo2.pda.estga.photos

import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.client.request.bearerAuth
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.HttpHeaders
import io.ktor.server.testing.testApplication
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.PhotoVisibilityLookup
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
    private val jwtService = JwtService(
        secret = "photo-authorization-test-secret",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val accounts = mutableMapOf(
        1 to AccountAuthData(
            accountId = 1,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = true,
        ),
        2 to AccountAuthData(
            accountId = 2,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = true,
        ),
        3 to AccountAuthData(
            accountId = 3,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = false,
        ),
    )

    private val accountsRepository = AccountAuthLookup { userId ->
        accounts[userId]
    }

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
    fun defaultPhotoRemainsPublic() = testApplication {
        application {
            module(photosStorage = storage)
        }

        val response = client.get("/photos/default")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Image.JPEG, response.contentType())
        assertContentEquals(
            storage.loadDefault().bytes,
            response.readRawBytes(),
        )
    }

    @Test
    fun anonymousUserCanAccessVisiblePhoto() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { reference, userId ->
                    reference == ref && userId == null
                },
            )
        }

        val response = client.get("/photos/$ref")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Image.PNG, response.contentType())
        assertContentEquals(samplePngBytes, response.readRawBytes())
    }

    @Test
    fun anonymousUserCannotAccessPrivatePhoto() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    false
                },
            )
        }

        val response = client.get("/photos/$ref")

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun authorizedUserCanAccessPrivatePhoto() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { reference, userId ->
                    reference == ref && userId == 1
                },
            )
        }

        val response = client.get("/photos/$ref") {
            bearerAuth(jwtService.generateToken(1))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertContentEquals(samplePngBytes, response.readRawBytes())
    }

    @Test
    fun unauthorizedUserCannotAccessPrivatePhoto() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { reference, userId ->
                    reference == ref && userId == 1
                },
            )
        }

        val response = client.get("/photos/$ref") {
            bearerAuth(jwtService.generateToken(2))
        }

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun blockedUserCannotAccessPhoto() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    error("Visibility must not be checked for blocked accounts.")
                },
            )
        }

        val response = client.get("/photos/$ref") {
            bearerAuth(jwtService.generateToken(3))
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun invalidTokenIsRejected() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    error("Visibility must not be checked for invalid tokens.")
                },
            )
        }

        val response = client.get("/photos/$ref") {
            bearerAuth("invalid-token")
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun missingPhotoReturnsNotFound() = testApplication {
        val ref = storage.save(samplePngBytes)
        storage.delete(ref)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    true
                },
            )
        }

        val response = client.get("/photos/$ref")

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun invalidReferenceReturnsNotFound() = testApplication {
        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    error("Invalid references must not reach the visibility lookup.")
                },
            )
        }

        val response = client.get("/photos/invalid-reference.jpeg")

        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun unavailableVisibilityPreventsPhotoAccess() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
            )
        }

        val response = client.get("/photos/$ref")

        assertEquals(
            HttpStatusCode.ServiceUnavailable,
            response.status,
        )
    }

    @Test
    fun protectedPhotoCannotBeCached() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    true
                },
            )
        }

        val response = client.get("/photos/$ref") {
            bearerAuth(jwtService.generateToken(1))
        }

        assertEquals(HttpStatusCode.OK, response.status)

        val cacheControl = response.headers[HttpHeaders.CacheControl].orEmpty()

        assertTrue(cacheControl.contains("private"))
        assertTrue(cacheControl.contains("no-store"))
    }

    @Test
    fun visibilityLookupFailurePreventsPhotoAccess() = testApplication {
        val ref = storage.save(samplePngBytes)

        application {
            module(
                photosStorage = storage,
                jwtService = jwtService,
                accountsRepository = accountsRepository,
                photoVisibilityLookup = PhotoVisibilityLookup { _, _ ->
                    throw IllegalStateException("Database unavailable")
                },
            )
        }

        val response = client.get("/photos/$ref")

        assertEquals(
            HttpStatusCode.InternalServerError,
            response.status,
        )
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
