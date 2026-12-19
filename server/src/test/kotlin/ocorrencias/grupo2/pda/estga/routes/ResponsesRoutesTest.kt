package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.CreatedResponse
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.DatabaseResponseCreator
import ocorrencias.grupo2.pda.estga.repositories.ResponseCreator
import org.postgresql.util.PSQLException
import org.postgresql.util.PSQLState
import org.postgresql.util.ServerErrorMessage
import java.nio.file.Files
import java.sql.ResultSet
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResponsesRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-responses-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val accounts = mapOf(
        1 to AccountAuthData(1, Roles.CITIZEN, null, true),
        2 to AccountAuthData(2, Roles.TECHNICIAN, 10, true),
        3 to AccountAuthData(3, Roles.ENTITY_MANAGER, 10, true),
        4 to AccountAuthData(4, Roles.PLATFORM_MANAGER, null, true),
    )

    private data class CreationCall(
        val incidentId: Int,
        val userId: Int,
        val request: CreateResponseRequest,
        val photos: List<String>,
    )

    private val creationCalls = mutableListOf<CreationCall>()
    private val pushes = mutableListOf<PushEvent>()

    private val fakeCreator = ResponseCreator { incidentId, userId, request, photos ->
        creationCalls += CreationCall(incidentId, userId, request, photos)
        CreatedResponse(id = 42, incidentAuthorId = 1)
    }

    private val responseRequest = CreateResponseRequest("Equipa a caminho.")

    private val expectedPush = PushEvent(listOf(1), 7, "A sua ocorrência recebeu uma resposta.")

    private val photosDir = Files.createTempDirectory("pda-responses-test")

    @AfterTest
    fun deletePhotos() {
        photosDir.toFile().deleteRecursively()
    }

    private fun storedPhotos(): List<String> = photosDir.toFile().list().orEmpty().toList()

    private fun jpeg(marker: Int): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), marker.toByte())

    private fun responsesTest(
        creator: ResponseCreator = fakeCreator,
        publishPush: (PushEvent) -> Unit = { pushes += it },
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                photosStorage = PhotosStorage(photosDir = photosDir),
                jwtService = jwtService,
                accountsRepository = AccountAuthLookup { accounts[it] },
                responseCreator = creator,
                publishPush = publishPush,
            )
        }
        block()
    }

    /** Sends the photos in the given order; photo `i` has the content `jpeg(i)`. */
    private suspend fun ApplicationTestBuilder.postResponse(
        userId: Int? = 2,
        incidentId: String = "7",
        data: String = Json.encodeToString(responseRequest),
        photoIndexes: Iterable<Int> = listOf(0, 1),
    ): HttpResponse = client.post("/incidents/$incidentId/responses") {
        if (userId != null) bearerAuth(jwtService.generateToken(userId))
        setBody(
            MultiPartFormDataContent(
                formData {
                    append("dados", data)
                    for (index in photoIndexes) {
                        append(
                            "foto$index",
                            jpeg(index),
                            Headers.build {
                                append(HttpHeaders.ContentType, "image/jpeg")
                                append(HttpHeaders.ContentDisposition, "filename=\"foto$index.jpeg\"")
                            },
                        )
                    }
                },
            ),
        )
    }

    private suspend fun HttpResponse.errorMessage(): String =
        Json.decodeFromString<ErroApi>(bodyAsText()).mensagem

    private fun assertNothingCreated(case: String) {
        assertTrue(creationCalls.isEmpty(), case)
        assertEquals(emptyList(), storedPhotos(), case)
        assertTrue(pushes.isEmpty(), case)
    }

    private class FailingSession(private val failure: PSQLException) : SessaoBd {
        override suspend fun <T> executarSelect(
            sql: String,
            vararg params: Any?,
            mapear: (ResultSet) -> T,
        ): List<T> = throw failure

        override suspend fun chamarProcedure(procedure: String, vararg params: Any?): Unit = throw failure

        override suspend fun <T> chamarFuncao(
            funcao: String,
            vararg params: Any?,
            mapear: (ResultSet) -> T,
        ): List<T> = throw failure
    }

    private fun serverError(sqlState: String, message: String) =
        PSQLException(ServerErrorMessage("SERROR\u0000C$sqlState\u0000M$message\u0000"))

    @Test
    fun `technicians and entity managers answer without photos and the author is notified`() = responsesTest {
        for (userId in listOf(2, 3)) {
            creationCalls.clear()
            pushes.clear()

            val response = postResponse(userId = userId, photoIndexes = emptyList())

            assertEquals(HttpStatusCode.Created, response.status, "user $userId")
            assertEquals(
                CreateResponseResponse(42),
                Json.decodeFromString<CreateResponseResponse>(response.bodyAsText()),
            )
            assertEquals(listOf(CreationCall(7, userId, responseRequest, emptyList())), creationCalls)
            assertEquals(listOf(expectedPush), pushes)
        }
    }

    @Test
    fun `photos are stored and referenced in index order`() = responsesTest {
        val response = postResponse(photoIndexes = listOf(1, 0))

        assertEquals(HttpStatusCode.Created, response.status)
        val refs = creationCalls.single().photos
        assertEquals(2, refs.size)
        refs.forEachIndexed { index, ref ->
            assertContentEquals(jpeg(index), Files.readAllBytes(photosDir.resolve(ref)))
        }
        assertEquals(listOf(expectedPush), pushes)
    }

    @Test
    fun `invalid incident ids are rejected with 400`() = responsesTest {
        for (id in listOf("abc", "0", "-1")) {
            val response = postResponse(incidentId = id)

            assertEquals(HttpStatusCode.BadRequest, response.status, id)
            assertEquals("ID de ocorrência inválido.", response.errorMessage(), id)
            assertNothingCreated(id)
        }
    }

    @Test
    fun `invalid incident id is reported before an invalid body`() = responsesTest {
        val response = postResponse(incidentId = "abc", data = "{")

        assertEquals("ID de ocorrência inválido.", response.errorMessage())
    }

    @Test
    fun `empty and blank texts are rejected with 400`() = responsesTest {
        for (text in listOf("", " \n\t ")) {
            val response = postResponse(data = Json.encodeToString(CreateResponseRequest(text)))

            assertEquals(HttpStatusCode.BadRequest, response.status, "text '$text'")
            assertEquals("O texto da resposta é obrigatório.", response.errorMessage(), "text '$text'")
            assertNothingCreated("text '$text'")
        }
    }

    @Test
    fun `seventh photo is rejected with 400`() = responsesTest {
        assertEquals(HttpStatusCode.BadRequest, postResponse(photoIndexes = 0..6).status)
        assertNothingCreated("seventh photo")
    }

    @Test
    fun `only authenticated technicians and entity managers can answer`() = responsesTest {
        val cases = mapOf(
            null to HttpStatusCode.Unauthorized,
            1 to HttpStatusCode.Forbidden,
            4 to HttpStatusCode.Forbidden,
        )

        for ((userId, status) in cases) {
            assertEquals(status, postResponse(userId = userId).status, "user $userId")
            assertNothingCreated("user $userId")
        }
    }

    @Test
    fun `database rejections are translated, remove the photos and send no push`() {
        val serverMessage = "Mensagem do Postgres."
        val cases = mapOf(
            "PD403" to HttpStatusCode.Forbidden,
            "PD404" to HttpStatusCode.NotFound,
            "PD409" to HttpStatusCode.Conflict,
        )

        for ((sqlState, status) in cases) {
            val session = FailingSession(serverError(sqlState, serverMessage))

            responsesTest(DatabaseResponseCreator(session)) {
                val response = postResponse()

                assertEquals(status, response.status, sqlState)
                assertEquals(serverMessage, response.errorMessage(), sqlState)
                assertEquals(emptyList(), storedPhotos(), sqlState)
                assertTrue(pushes.isEmpty(), sqlState)
            }
        }
    }

    @Test
    fun `photos are kept and no push is sent when the connection is lost`() {
        val failure = PSQLException("Ligação perdida.", PSQLState.CONNECTION_FAILURE)

        responsesTest(DatabaseResponseCreator(FailingSession(failure))) {
            assertEquals(HttpStatusCode.InternalServerError, postResponse().status)
            assertEquals(2, storedPhotos().size)
            assertTrue(pushes.isEmpty())
        }
    }

    @Test
    fun `push failure does not fail the response nor remove its photos`() =
        responsesTest(publishPush = { throw IllegalStateException("Push indisponível.") }) {
            val response = postResponse()

            assertEquals(HttpStatusCode.Created, response.status)
            assertEquals(
                CreateResponseResponse(42),
                Json.decodeFromString<CreateResponseResponse>(response.bodyAsText()),
            )
            assertEquals(creationCalls.single().photos.toSet(), storedPhotos().toSet())
            assertEquals(2, storedPhotos().size)
        }

    @Test
    fun `repeated response answers with the same id, keeps no photos and sends no push`() {
        val repeated = ResponseCreator { _, _, _, _ ->
            CreatedResponse(id = 42, incidentAuthorId = 1, isRepeated = true)
        }

        responsesTest(repeated) {
            val response = postResponse()

            assertEquals(HttpStatusCode.Created, response.status)
            assertEquals(CreateResponseResponse(42), Json.decodeFromString(response.bodyAsText()))
            assertNothingCreated("repeated")
        }
    }

    @Test
    fun `invalid submission id is rejected with 400`() = responsesTest {
        val data = Json.encodeToString(responseRequest.copy(clientId = "abc"))

        assertEquals(HttpStatusCode.BadRequest, postResponse(data = data).status)
        assertNothingCreated("invalid id")
    }
}
