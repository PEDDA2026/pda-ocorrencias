package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.InteractionsCountDto
import ocorrencias.grupo2.pda.estga.api.InvalidationsCountDto
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.ValidationsCountDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.IncidentVotes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VotesRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-votes-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val accounts = mapOf(
        1 to AccountAuthData(1, Roles.CITIZEN, null, true),
        2 to AccountAuthData(2, Roles.TECHNICIAN, 10, true),
        3 to AccountAuthData(3, Roles.ENTITY_MANAGER, 10, true),
        4 to AccountAuthData(4, Roles.PLATFORM_MANAGER, null, true),
    )

    private val calls = mutableListOf<String>()

    private val fakeVotes = object : IncidentVotes {
        override suspend fun validate(incidentId: Int, userId: Int, position: ValidateIncidentRequest): Int {
            calls += "validate $incidentId $userId ${position.x} ${position.y}"
            return 5
        }

        override suspend fun invalidate(incidentId: Int, userId: Int, position: ValidateIncidentRequest): Int {
            calls += "invalidate $incidentId $userId ${position.x} ${position.y}"
            return 3
        }

        override suspend fun setInteraction(incidentId: Int, userId: Int, isRelevant: Boolean): Int {
            calls += "interaction $incidentId $userId $isRelevant"
            return 9
        }
    }

    private fun votesTest(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = AccountAuthLookup { accounts[it] },
                incidentVotes = fakeVotes,
            )
        }
        block()
    }

    private suspend fun ApplicationTestBuilder.send(
        method: HttpMethod,
        path: String,
        userId: Int? = 1,
        body: String? = null,
    ): HttpResponse = client.request(path) {
        this.method = method
        if (userId != null) bearerAuth(jwtService.generateToken(userId))
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    private val position = """{"x":-8.6,"y":40.6}"""

    @Test
    fun `citizen validates with the position and gets the total`() = votesTest {
        val response = send(HttpMethod.Post, "/incidents/7/validations", body = position)

        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals(ValidationsCountDto(5), Json.decodeFromString<ValidationsCountDto>(response.bodyAsText()))
        assertEquals(listOf("validate 7 1 -8.6 40.6"), calls)
    }

    @Test
    fun `citizen invalidates with the position and gets the total`() = votesTest {
        val response = send(HttpMethod.Post, "/incidents/7/invalidations", body = position)

        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals(InvalidationsCountDto(3), Json.decodeFromString<InvalidationsCountDto>(response.bodyAsText()))
        assertEquals(listOf("invalidate 7 1 -8.6 40.6"), calls)
    }

    @Test
    fun `citizen marks and unmarks as relevant and gets the total`() = votesTest {
        for (method in listOf(HttpMethod.Put, HttpMethod.Delete)) {
            val response = send(method, "/incidents/7/interaction")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(InteractionsCountDto(9), Json.decodeFromString<InteractionsCountDto>(response.bodyAsText()))
        }
        assertEquals(listOf("interaction 7 1 true", "interaction 7 1 false"), calls)
    }

    @Test
    fun `only authenticated citizens are accepted`() = votesTest {
        for (userId in listOf(null, 2, 3, 4)) {
            val expected = if (userId == null) HttpStatusCode.Unauthorized else HttpStatusCode.Forbidden
            val statuses = listOf(
                send(HttpMethod.Post, "/incidents/7/validations", userId, position).status,
                send(HttpMethod.Post, "/incidents/7/invalidations", userId, position).status,
                send(HttpMethod.Put, "/incidents/7/interaction", userId).status,
                send(HttpMethod.Delete, "/incidents/7/interaction", userId).status,
            )
            assertEquals(List(4) { expected }, statuses, "user $userId")
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `invalid ids and bodies are rejected with 400`() = votesTest {
        for (id in listOf("abc", "0", "-1")) {
            val responses = listOf(
                send(HttpMethod.Post, "/incidents/$id/validations", body = position),
                send(HttpMethod.Post, "/incidents/$id/invalidations", body = position),
                send(HttpMethod.Put, "/incidents/$id/interaction"),
                send(HttpMethod.Delete, "/incidents/$id/interaction"),
            )
            for (response in responses) {
                assertEquals(HttpStatusCode.BadRequest, response.status, id)
                assertEquals(
                    "ID de ocorrência inválido.",
                    Json.decodeFromString<ErroApi>(response.bodyAsText()).mensagem,
                )
            }
        }
        for (path in listOf("/incidents/7/validations", "/incidents/7/invalidations")) {
            for (body in listOf("{", "{}", """{"x":-8.6}""", """{"x":"a","y":40.6}""")) {
                assertEquals(
                    HttpStatusCode.BadRequest,
                    send(HttpMethod.Post, path, body = body).status,
                    "$path $body",
                )
            }
        }
        assertTrue(calls.isEmpty())
    }
}
