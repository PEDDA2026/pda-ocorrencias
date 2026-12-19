package ocorrencias.grupo2.pda.estga.comum

import io.ktor.client.request.forms.*
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.photos.withSavedPhotos
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds

class MultipartRequestTest {

    @Serializable
    data class TestRequest(
        val title: String,
        val description: String,
    )

    @Serializable
    data class TestResponse(
        val title: String,
        val description: String,
        val photoCount: Int,
        val photoSizes: List<Int>,
    )

    private lateinit var tempDir: Path
    private lateinit var storage: PhotosStorage

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("pda-multipart-test")
        storage = PhotosStorage(photosDir = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.toFile().deleteRecursively()
    }

    private companion object {
        const val ENDPOINT = "/test/multipart"
        const val MAX_PHOTO_BYTES = 5 * 1024 * 1024
        const val MAX_JSON_BYTES = 64 * 1024

        val validJson = """
            {
                "title": "Test incident",
                "description": "Test description"
            }
        """.trimIndent()

        const val BOUNDARY = "test-boundary"
        const val MULTIPART_CONTENT_TYPE = "multipart/form-data; boundary=$BOUNDARY"
        const val RAW_PHOTO_BYTES = 20_000

        val bodyUntilPhoto = (
            "--$BOUNDARY\r\n" +
                "Content-Disposition: form-data; name=\"dados\"\r\n\r\n" +
                "$validJson\r\n" +
                "--$BOUNDARY\r\n" +
                "Content-Disposition: form-data; name=\"foto0\"; filename=\"a.jpeg\"\r\n" +
                "Content-Type: image/jpeg\r\n\r\n"
        ).encodeToByteArray()

        val completeBody = bodyUntilPhoto +
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) +
            ByteArray(RAW_PHOTO_BYTES - 3) +
            "\r\n--$BOUNDARY--".encodeToByteArray()

        /** Where each upload is cut, with the number of bytes that still get through. */
        val cutPoints = mapOf(
            "inside the photo" to bodyUntilPhoto.size + 10_000,
            "inside dados" to 100,
            "inside the photo headers" to bodyUntilPhoto.size - 20,
            "after the photo" to bodyUntilPhoto.size + RAW_PHOTO_BYTES,
            "inside the final boundary" to completeBody.size - 2,
        )
    }

    private fun jpegBytes(size: Int = 16): ByteArray =
        ByteArray(size).apply {
            this[0] = 0xFF.toByte()
            this[1] = 0xD8.toByte()
            this[2] = 0xFF.toByte()
        }

    private fun FormBuilder.appendPhoto(
        name: String,
        bytes: ByteArray,
    ) {
        append(
            name,
            bytes,
            Headers.build {
                append(HttpHeaders.ContentType, "image/jpeg")
                append(
                    HttpHeaders.ContentDisposition,
                    "filename=\"test.jpeg\"",
                )
            },
        )
    }

    private fun multipartTest(
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(photosStorage = storage)

            routing {
                post(ENDPOINT) {
                    val request =
                        call.receiveMultipartRequest<TestRequest>(
                            photosStorage = storage,
                        )

                    call.respond(
                        HttpStatusCode.OK,
                        TestResponse(
                            title = request.data.title,
                            description = request.data.description,
                            photoCount = request.photos.size,
                            photoSizes = request.photos.map { it.size },
                        ),
                    )
                }
            }
        }

        block()
    }

    private suspend fun ApplicationTestBuilder.sendMultipart(
        parts: List<PartData>,
    ): HttpResponse =
        client.post(ENDPOINT) {
            setBody(MultiPartFormDataContent(parts))
        }

    private suspend fun decodeResponse(
        response: HttpResponse,
    ): TestResponse {
        assertEquals(HttpStatusCode.OK, response.status)

        return Json.decodeFromString<TestResponse>(
            response.bodyAsText(),
        )
    }

    // --------------------------------------------------
    // Valid requests
    // --------------------------------------------------

    @Test
    fun validJsonWithoutPhotos() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
            },
        )

        val result = decodeResponse(response)

        assertEquals("Test incident", result.title)
        assertEquals("Test description", result.description)
        assertEquals(0, result.photoCount)
        assertTrue(result.photoSizes.isEmpty())
    }

    @Test
    fun validJsonWithOnePhoto() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                appendPhoto("foto0", jpegBytes())
            },
        )

        val result = decodeResponse(response)

        assertEquals(1, result.photoCount)
        assertEquals(listOf(16), result.photoSizes)
    }

    @Test
    fun validJsonWithSixPhotos() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)

                repeat(6) { index ->
                    appendPhoto("foto$index", jpegBytes())
                }
            },
        )

        val result = decodeResponse(response)

        assertEquals(6, result.photoCount)
    }

    @Test
    fun sixMaximumSizedPhotosAreAccepted() = multipartTest {
        val photoSize = 5 * 1024 * 1024

        val response = sendMultipart(
            formData {
                append("dados", validJson)

                repeat(6) { index ->
                    appendPhoto("foto$index", jpegBytes(photoSize))
                }
            },
        )

        assertEquals(HttpStatusCode.OK, response.status)

        val result = decodeResponse(response)

        assertEquals(6, result.photoCount)
        assertEquals(List(6) { photoSize }, result.photoSizes)
        assertEquals(30 * 1024 * 1024, result.photoSizes.sum())
    }

    @Test
    fun photoLargerThanJsonLimitIsAccepted() = multipartTest {
        val photoSize = 128 * 1024

        val response = sendMultipart(
            formData {
                append("dados", validJson)
                appendPhoto("foto0", jpegBytes(photoSize))
            },
        )

        val result = decodeResponse(response)

        assertEquals(listOf(photoSize), result.photoSizes)
    }

    @Test
    fun photoExactlyAtMaximumSizeIsAccepted() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                appendPhoto(
                    "foto0",
                    jpegBytes(MAX_PHOTO_BYTES),
                )
            },
        )

        val result = decodeResponse(response)

        assertEquals(
            listOf(MAX_PHOTO_BYTES),
            result.photoSizes,
        )
    }

    @Test
    fun photosAreReturnedInNumericalOrder() = multipartTest {
        val response = sendMultipart(
            formData {
                appendPhoto("foto2", jpegBytes(30))
                appendPhoto("foto0", jpegBytes(10))
                append("dados", validJson)
                appendPhoto("foto1", jpegBytes(20))
            },
        )

        val result = decodeResponse(response)

        assertEquals(
            listOf(10, 20, 30),
            result.photoSizes,
        )
    }

    // --------------------------------------------------
    // Invalid JSON and form fields
    // --------------------------------------------------

    @Test
    fun missingJsonFieldIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                appendPhoto("foto0", jpegBytes())
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun duplicateJsonFieldIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                append("dados", validJson)
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun malformedJsonIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", "{invalid-json")
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun incompatibleJsonIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", """{"title":123}""")
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun unexpectedFormFieldIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                append("unexpected", "value")
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun oversizedJsonIsRejected() = multipartTest {
        val oversizedJson = Json.encodeToString(
            TestRequest(
                title = "Test",
                description = "a".repeat(MAX_JSON_BYTES),
            ),
        )

        val response = sendMultipart(
            formData {
                append("dados", oversizedJson)
            },
        )

        assertEquals(
            HttpStatusCode.PayloadTooLarge,
            response.status,
        )
    }

    // --------------------------------------------------
    // Invalid photographs
    // --------------------------------------------------

    @Test
    fun duplicatePhotoFieldIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                appendPhoto("foto0", jpegBytes())
                appendPhoto("foto0", jpegBytes())
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun seventhPhotoIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)

                repeat(7) { index ->
                    appendPhoto("foto$index", jpegBytes())
                }
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun unsupportedImageFormatIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)

                appendPhoto(
                    "foto0",
                    "not-an-image".encodeToByteArray(),
                )
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun emptyPhotoIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                appendPhoto("foto0", byteArrayOf())
            },
        )

        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun oversizedPhotoIsRejected() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)

                appendPhoto(
                    "foto0",
                    jpegBytes(MAX_PHOTO_BYTES + 1),
                )
            },
        )

        assertEquals(
            HttpStatusCode.PayloadTooLarge,
            response.status,
        )
    }

    // --------------------------------------------------
    // HTTP and storage behaviour
    // --------------------------------------------------

    @Test
    fun incorrectContentTypeIsRejected() = multipartTest {
        val response = client.post(ENDPOINT) {
            header(
                HttpHeaders.ContentType,
                ContentType.Application.Json.toString(),
            )

            setBody(validJson)
        }

        assertEquals(
            HttpStatusCode.UnsupportedMediaType,
            response.status,
        )
    }

    @Test
    fun parsingDoesNotCreateFiles() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", validJson)
                appendPhoto("foto0", jpegBytes())
                appendPhoto("foto1", jpegBytes())
            },
        )

        assertEquals(HttpStatusCode.OK, response.status)

        Files.list(tempDir).use { files ->
            assertEquals(0L, files.count())
        }
    }

    // --------------------------------------------------
    // Incomplete requests
    // --------------------------------------------------

    private class RawBody(
        private val bytes: ByteArray,
        override val contentLength: Long?,
    ) : OutgoingContent.WriteChannelContent() {
        override val contentType = ContentType.parse(MULTIPART_CONTENT_TYPE)

        override suspend fun writeTo(channel: ByteWriteChannel) {
            channel.writeFully(bytes)
        }
    }

    private suspend fun ApplicationTestBuilder.sendRaw(
        bytes: ByteArray,
        withContentLength: Boolean,
    ): HttpResponse =
        client.post(ENDPOINT) {
            setBody(RawBody(bytes, bytes.size.toLong().takeIf { withContentLength }))
        }

    @Test
    fun completeRequestIsAcceptedWithAndWithoutContentLength() = multipartTest {
        for (withContentLength in listOf(true, false)) {
            for (ending in listOf("", "\r\n", "\r\nepilogue")) {
                val result = decodeResponse(
                    sendRaw(completeBody + ending.encodeToByteArray(), withContentLength),
                )

                assertEquals(listOf(RAW_PHOTO_BYTES), result.photoSizes)
            }
        }
    }

    @Test
    fun bodyWithoutFinalBoundaryIsRejected() = multipartTest {
        for (withContentLength in listOf(true, false)) {
            for ((cut, size) in cutPoints) {
                val response = sendRaw(completeBody.copyOf(size), withContentLength)
                val case = "$cut, Content-Length: $withContentLength"

                assertEquals(HttpStatusCode.BadRequest, response.status, case)
                assertContains(response.bodyAsText(), "O pedido chegou incompleto", message = case)
            }
        }
    }

    @Test
    fun oversizedBodyWithoutContentLengthIsStillTooLarge() = multipartTest {
        val padding = ByteArray(MAX_MULTIPART_REQUEST_BYTES.toInt())
        val oversizedDados = bodyUntilPhoto.copyOf(100) + padding

        for (body in listOf(oversizedDados, completeBody + padding)) {
            assertEquals(
                HttpStatusCode.PayloadTooLarge,
                sendRaw(body, withContentLength = false).status,
            )
        }
    }

    // The test engine never drops a connection, so these go through Netty and a raw socket.
    @Test
    fun droppedChunkedUploadIsRejectedAndSavesNothing() = nettyTest { port, outcomes ->
        for ((cut, size) in cutPoints) {
            for (insideChunk in listOf(true, false)) {
                val case = "$cut, inside a chunk: $insideChunk"
                val sent = completeBody.copyOf(size)

                Socket("127.0.0.1", port).use { socket ->
                    val declaredSize = if (insideChunk) completeBody.size else sent.size
                    socket.getOutputStream().write(
                        chunkedHead(declaredSize) + sent + (if (insideChunk) "" else "\r\n").encodeToByteArray(),
                    )
                }

                val error = withTimeout(10.seconds) { outcomes.receive() }.exceptionOrNull()

                assertEquals(
                    HttpStatusCode.BadRequest,
                    assertIs<ErroNegocio>(error, case).codigoHttp,
                    case,
                )
                assertEquals(0, savedFiles(), case)
            }
        }
    }

    @Test
    fun completeChunkedUploadIsAccepted() = nettyTest { port, outcomes ->
        Socket("127.0.0.1", port).use { socket ->
            socket.getOutputStream().write(
                chunkedHead(completeBody.size) + completeBody + "\r\n0\r\n\r\n".encodeToByteArray(),
            )

            val request = withTimeout(10.seconds) { outcomes.receive() }.getOrThrow()

            assertEquals(listOf(RAW_PHOTO_BYTES), request.photos.map { it.size })
            assertEquals(1, savedFiles())
        }
    }

    private fun savedFiles(): Int = tempDir.toFile().list().orEmpty().size

    private fun chunkedHead(chunkSize: Int): ByteArray =
        (
            "POST $ENDPOINT HTTP/1.1\r\n" +
                "Host: 127.0.0.1\r\n" +
                "Content-Type: $MULTIPART_CONTENT_TYPE\r\n" +
                "Transfer-Encoding: chunked\r\n\r\n" +
                "${chunkSize.toString(16)}\r\n"
        ).encodeToByteArray()

    /** Saves the photos like the real routes do, and reports how each request ended. */
    private fun nettyTest(
        block: suspend (port: Int, outcomes: Channel<Result<MultipartRequest<TestRequest>>>) -> Unit,
    ) = runBlocking {
        val outcomes = Channel<Result<MultipartRequest<TestRequest>>>(Channel.UNLIMITED)

        val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
            module(photosStorage = storage)

            routing {
                post(ENDPOINT) {
                    val outcome = runCatching {
                        call.receiveMultipartRequest<TestRequest>(photosStorage = storage)
                            .also { storage.withSavedPhotos(it.photos) {} }
                    }
                    outcomes.send(outcome)
                    outcome.getOrThrow()
                    call.respond(HttpStatusCode.OK)
                }
            }
        }.start()

        try {
            block(server.engine.resolvedConnectors().first().port, outcomes)
        } finally {
            server.stop(gracePeriodMillis = 0, timeoutMillis = 1_000)
        }
    }

    // --------------------------------------------------
    // Null characters (PostgreSQL text cannot store them)
    // --------------------------------------------------

    @Test
    fun nullCharacterInAnyTextFieldIsRejected() = multipartTest {
        val nullCharacters = listOf("\u0000", "\\u0000", "\\\\\\u0000")

        for (nullCharacter in nullCharacters) {
            val bodies = listOf(
                """{"title":"a${nullCharacter}b","description":"ok"}""",
                """{"title":"ok","description":"$nullCharacter"}""",
            )

            for (body in bodies) {
                val response = sendMultipart(formData { append("dados", body) })

                assertEquals(HttpStatusCode.BadRequest, response.status, body)
                assertContains(response.bodyAsText(), "carácter nulo", message = body)
            }
        }
    }

    @Test
    fun escapedBackslashBeforeU0000IsPlainText() = multipartTest {
        val response = sendMultipart(
            formData {
                append("dados", """{"title":"C:\\u0000","description":"ok"}""")
            },
        )

        assertEquals("C:\\u0000", decodeResponse(response).title)
    }
}
