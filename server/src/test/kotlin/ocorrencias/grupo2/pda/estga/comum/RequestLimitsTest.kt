package ocorrencias.grupo2.pda.estga.comum

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.*
import ocorrencias.grupo2.pda.estga.module
import kotlin.test.*

class RequestLimitsTest {

    private companion object {
        const val ENDPOINT = "/test/request-limit"

        val multipartContentType =
            ContentType.MultiPart.FormData.withParameter(
                "boundary",
                "test-boundary",
            )
    }

    private fun requestLimitTest(
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module()

            routing {
                post(ENDPOINT) {
                    val channel = call.receiveChannel()
                    val buffer = ByteArray(8192)

                    var totalBytes = 0L

                    while (true) {
                        val bytesRead = channel.readAvailable(
                            buffer,
                            0,
                            buffer.size,
                        )

                        if (bytesRead == -1) break

                        totalBytes += bytesRead
                    }

                    channel.closedCause?.let { throw it }
                    call.respondText(totalBytes.toString())
                }
            }
        }

        block()
    }

    private fun requestBody(
        size: Int,
        type: ContentType = multipartContentType,
        includeContentLength: Boolean = true,
    ): OutgoingContent =
        object : OutgoingContent.WriteChannelContent() {

            override val contentType: ContentType = type

            override val contentLength: Long? =
                if (includeContentLength) size.toLong() else null

            override suspend fun writeTo(channel: ByteWriteChannel) {
                val buffer = ByteArray(8192)

                var remaining = size

                while (remaining > 0) {
                    val chunkSize = minOf(
                        remaining,
                        buffer.size,
                    )

                    channel.writeFully(
                        buffer,
                        0,
                        chunkSize,
                    )

                    remaining -= chunkSize
                }

                channel.flush()
            }
        }

    @Test
    fun smallMultipartRequestIsAccepted() = requestLimitTest {
        val size = 1024

        val response = client.post(ENDPOINT) {
            setBody(requestBody(size))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(size.toString(), response.bodyAsText())
    }

    @Test
    fun requestExactlyAtLimitIsAccepted() = requestLimitTest {
        val size = MAX_MULTIPART_REQUEST_BYTES.toInt()

        val response = client.post(ENDPOINT) {
            setBody(requestBody(size))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(size.toString(), response.bodyAsText())
    }

    @Test
    fun oversizedRequestWithContentLengthIsRejected() =
        requestLimitTest {
            val size = MAX_MULTIPART_REQUEST_BYTES.toInt() + 1

            val response = client.post(ENDPOINT) {
                setBody(requestBody(size))
            }

            assertEquals(
                HttpStatusCode.PayloadTooLarge,
                response.status,
            )
        }

    @Test
    fun oversizedRequestWithoutContentLengthIsRejected() =
        requestLimitTest {
            val size = MAX_MULTIPART_REQUEST_BYTES.toInt() + 1

            val response = client.post(ENDPOINT) {
                setBody(
                    requestBody(
                        size = size,
                        includeContentLength = false,
                    ),
                )
            }

            assertEquals(
                HttpStatusCode.PayloadTooLarge,
                response.status,
            )
        }

    @Test
    fun validRequestWithoutContentLengthIsAccepted() =
        requestLimitTest {
            val size = 1024 * 1024

            val response = client.post(ENDPOINT) {
                setBody(
                    requestBody(
                        size = size,
                        includeContentLength = false,
                    ),
                )
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(size.toString(), response.bodyAsText())
        }

    @Test
    fun nonMultipartRequestIsNotAffectedByMultipartLimit() =
        requestLimitTest {
            val size = MAX_MULTIPART_REQUEST_BYTES.toInt() + 1

            val response = client.post(ENDPOINT) {
                setBody(
                    requestBody(
                        size = size,
                        type = ContentType.Application.OctetStream,
                    ),
                )
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(size.toString(), response.bodyAsText())
        }
}
