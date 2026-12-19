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
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.IncidentTransitions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransitionsRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-transitions-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val accounts = mapOf(
        1 to AccountAuthData(1, Roles.CITIZEN, null, true),
        2 to AccountAuthData(2, Roles.TECHNICIAN, 10, true),
        3 to AccountAuthData(3, Roles.ENTITY_MANAGER, 10, true),
        4 to AccountAuthData(4, Roles.PLATFORM_MANAGER, null, true),
    )

    private data class TransitionCall(val incidentId: Int, val userId: Int, val request: TransitionIncidentRequest)

    private val calls = mutableListOf<TransitionCall>()
    private val pushes = mutableListOf<PushEvent>()

    private val fakeTransitions = IncidentTransitions { incidentId, userId, request ->
        calls += TransitionCall(incidentId, userId, request)
        1
    }

    private fun transitionsTest(
        transitions: IncidentTransitions = fakeTransitions,
        publishPush: (PushEvent) -> Unit = { pushes += it },
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = AccountAuthLookup { accounts[it] },
                incidentTransitions = transitions,
                publishPush = publishPush,
            )
        }
        block()
    }

    private suspend fun ApplicationTestBuilder.send(
        body: String,
        userId: Int? = 3,
        incidentId: String = "7",
    ): HttpResponse = client.request("/incidents/$incidentId/transitions") {
        method = HttpMethod.Post
        if (userId != null) bearerAuth(jwtService.generateToken(userId))
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun HttpResponse.errorMessage(): String =
        Json.decodeFromString<ErroApi>(bodyAsText()).mensagem

    @Test
    fun `each change is passed on and the author gets one push`() = transitionsTest {
        val cases = listOf(
            Triple(3, TransitionIncidentRequest("TÉCNICO ATRIBUÍDO", 2), "A sua ocorrência tem um técnico atribuído."),
            Triple(2, TransitionIncidentRequest("EM ANÁLISE"), "A sua ocorrência está em análise."),
            Triple(3, TransitionIncidentRequest("FECHADA"), "A sua ocorrência foi fechada."),
        )
        for ((userId, request, text) in cases) {
            calls.clear()
            pushes.clear()

            val response = send(Json.encodeToString(request), userId)

            assertEquals(HttpStatusCode.NoContent, response.status, request.state)
            assertEquals(listOf(TransitionCall(7, userId, request)), calls)
            assertEquals(listOf(PushEvent(listOf(1), 7, text)), pushes)
        }
    }

    @Test
    fun `invalid requests are rejected with 400`() = transitionsTest {
        val cases = mapOf(
            """{"state":"VALIDADA"}""" to "Estado inválido.",
            """{"state":"TÉCNICO ATRIBUÍDO"}""" to "Indique o técnico a atribuir.",
            """{"state":"FECHADA","technicianId":2}""" to "O técnico só se indica ao atribuir.",
            "{}" to "Corpo do pedido inválido.",
        )
        for ((body, message) in cases) {
            val response = send(body)
            assertEquals(HttpStatusCode.BadRequest, response.status, body)
            assertEquals(message, response.errorMessage(), body)
        }
        for (id in listOf("abc", "0", "-1")) {
            assertEquals("ID de ocorrência inválido.", send("{}", incidentId = id).errorMessage(), id)
        }
        assertTrue(calls.isEmpty())
        assertTrue(pushes.isEmpty())
    }

    @Test
    fun `only authenticated technicians and entity managers are accepted`() = transitionsTest {
        val cases = mapOf(
            null to HttpStatusCode.Unauthorized,
            1 to HttpStatusCode.Forbidden,
            4 to HttpStatusCode.Forbidden,
        )
        for ((userId, status) in cases) {
            assertEquals(status, send("""{"state":"FECHADA"}""", userId).status, "user $userId")
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `rejected change sends no push`() = transitionsTest(
        transitions = { _, _, _ -> throw ErroNegocio(HttpStatusCode.Conflict, "Conflito.") },
    ) {
        assertEquals(HttpStatusCode.Conflict, send("""{"state":"FECHADA"}""").status)
        assertTrue(pushes.isEmpty())
    }

    @Test
    fun `push failure does not fail the request`() = transitionsTest(
        publishPush = { throw IllegalStateException("Push indisponível.") },
    ) {
        assertEquals(HttpStatusCode.NoContent, send("""{"state":"FECHADA"}""").status)
        assertEquals(1, calls.size)
    }
}
