package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.MarkNotificationReadRequest
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.AlertsRepository
import java.time.OffsetDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AlertsRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-alerts-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val accounts = mapOf(
        1 to AccountAuthData(1, Roles.CITIZEN, null, true),
        2 to AccountAuthData(2, Roles.TECHNICIAN, 10, true),
        3 to AccountAuthData(3, Roles.ENTITY_MANAGER, 10, true),
        4 to AccountAuthData(4, Roles.PLATFORM_MANAGER, null, true),
    )

    private val accountLookup = AccountAuthLookup { accounts[it] }

    private val followedCalls = mutableListOf<Triple<Int, String, String>>()
    private val unfollowedCalls = mutableListOf<Triple<Int, String, String>>()
    private var lastSince: OffsetDateTime? = null
    private var lastLimit: Int? = null
    private val markCalls = mutableListOf<Triple<Int, Int, Boolean>>()

    private val sampleAreas = listOf(
        AlertAreaDto(
            freguesiaId = "010121",
            freguesiaName = "Águeda e Borralha",
            concelhoId = "0101",
            concelhoName = "Águeda",
            distritoId = "01",
            distritoName = "Aveiro",
        )
    )

    private val sampleNotifications = mutableListOf(
        NotificationDto(
            id = 10,
            incidentId = 5,
            type = "INCIDENT_ALERT",
            message = "Nova ocorrência em Águeda",
            isRead = false,
            createdAt = "2026-12-15T12:00:00Z",
        ),
        NotificationDto(
            id = 11,
            incidentId = 6,
            type = "INCIDENT_RESPONSE",
            message = "Resposta da entidade",
            isRead = false,
            createdAt = "2026-12-15T14:00:00Z",
        ),
    )

    private val fakeAlerts = object : AlertsRepository {
        override suspend fun listAlertAreas(userId: Int): List<AlertAreaDto> = sampleAreas

        override suspend fun followArea(userId: Int, type: String, areaId: String) {
            followedCalls += Triple(userId, type, areaId)
        }

        override suspend fun unfollowArea(userId: Int, type: String, areaId: String) {
            unfollowedCalls += Triple(userId, type, areaId)
        }

        override suspend fun listNotifications(
            userId: Int,
            since: OffsetDateTime?,
            limit: Int,
        ): List<NotificationDto> {
            lastSince = since
            lastLimit = limit
            return sampleNotifications
                .filter { since == null || OffsetDateTime.parse(it.createdAt).isAfter(since) }
                .take(limit)
        }

        override suspend fun markNotificationRead(
            userId: Int,
            notificationId: Int,
            isRead: Boolean,
        ) {
            if (userId != 1 || sampleNotifications.none { it.id == notificationId }) {
                throw ErroNegocio(HttpStatusCode.NotFound, "Notificação não encontrada.")
            }
            markCalls += Triple(userId, notificationId, isRead)
        }
    }

    private fun alertsTest(
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountLookup,
                alerts = fakeAlerts,
            )
        }
        block()
    }

    @Test
    fun unauthenticatedRequestsAreRejected() = alertsTest {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/contas/eu/areas-alerta").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/notificacoes").status)
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.patch("/notificacoes/10") {
                contentType(ContentType.Application.Json)
                setBody("""{"isRead":true}""")
            }.status,
        )
    }

    @Test
    fun nonCitizensCannotManageAlertAreas() = alertsTest {
        for (userId in listOf(2, 3, 4)) {
            val token = jwtService.generateToken(userId)

            val getRes = client.get("/contas/eu/areas-alerta") { bearerAuth(token) }
            assertEquals(HttpStatusCode.Forbidden, getRes.status)
            assertEquals("ACESSO_NEGADO", Json.decodeFromString<ErroApi>(getRes.bodyAsText()).codigoErro)

            val postRes = client.post("/contas/eu/areas-alerta") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(AlertAreaRequest("CONCELHO", "0101")))
            }
            assertEquals(HttpStatusCode.Forbidden, postRes.status)

            val deleteRes = client.delete("/contas/eu/areas-alerta") {
                bearerAuth(token)
                parameter("type", "CONCELHO")
                parameter("areaId", "0101")
            }
            assertEquals(HttpStatusCode.Forbidden, deleteRes.status)
        }
        assertTrue(followedCalls.isEmpty())
        assertTrue(unfollowedCalls.isEmpty())
    }

    @Test
    fun citizenCanListFollowAndUnfollowAlertAreas() = alertsTest {
        val token = jwtService.generateToken(1)

        val listRes = client.get("/contas/eu/areas-alerta") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, listRes.status)
        val areas = Json.decodeFromString<List<AlertAreaDto>>(listRes.bodyAsText())
        assertEquals(1, areas.size)
        assertEquals("010121", areas.single().freguesiaId)

        val followRes = client.post("/contas/eu/areas-alerta") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(AlertAreaRequest("concelho", " 0101 ")))
        }
        assertEquals(HttpStatusCode.NoContent, followRes.status)
        assertEquals(listOf(Triple(1, "CONCELHO", "0101")), followedCalls)

        // DELETE via query params
        val unfollowQueryRes = client.delete("/contas/eu/areas-alerta") {
            bearerAuth(token)
            parameter("type", "CONCELHO")
            parameter("areaId", "0101")
        }
        assertEquals(HttpStatusCode.NoContent, unfollowQueryRes.status)

        // DELETE via JSON body
        val unfollowBodyRes = client.delete("/contas/eu/areas-alerta") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(AlertAreaRequest("DISTRITO", "01")))
        }
        assertEquals(HttpStatusCode.NoContent, unfollowBodyRes.status)
        assertEquals(
            listOf(Triple(1, "CONCELHO", "0101"), Triple(1, "DISTRITO", "01")),
            unfollowedCalls,
        )
    }

    @Test
    fun invalidAreaRequestReturnsBadRequest() = alertsTest {
        val token = jwtService.generateToken(1)

        val badType = client.post("/contas/eu/areas-alerta") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(AlertAreaRequest("PAIS", "PT")))
        }
        assertEquals(HttpStatusCode.BadRequest, badType.status)

        val emptyId = client.post("/contas/eu/areas-alerta") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(AlertAreaRequest("FREGUESIA", "   ")))
        }
        assertEquals(HttpStatusCode.BadRequest, emptyId.status)
        assertTrue(followedCalls.isEmpty())
    }

    @Test
    fun notificationsSupportSinceLimitAndValidation() = alertsTest {
        val token = jwtService.generateToken(1)

        val filtered = client.get("/notificacoes") {
            bearerAuth(token)
            parameter("desde", "2026-12-15T12:30:00Z")
            parameter("limite", "10")
        }
        assertEquals(HttpStatusCode.OK, filtered.status)
        val items = Json.decodeFromString<List<NotificationDto>>(filtered.bodyAsText())
        assertEquals(listOf(11), items.map { it.id })
        assertEquals(OffsetDateTime.parse("2026-12-15T12:30:00Z"), lastSince)
        assertEquals(10, lastLimit)

        val badDate = client.get("/notificacoes") {
            bearerAuth(token)
            parameter("desde", "nao-e-data")
        }
        assertEquals(HttpStatusCode.BadRequest, badDate.status)

        val badLimit = client.get("/notificacoes") {
            bearerAuth(token)
            parameter("limite", "999")
        }
        assertEquals(HttpStatusCode.BadRequest, badLimit.status)
    }

    @Test
    fun markNotificationReadAcceptsEnglishAndPortugueseFieldsAndRejectsOthers() = alertsTest {
        val citizenToken = jwtService.generateToken(1)
        val otherToken = jwtService.generateToken(2)

        val resEnglish = client.patch("/notificacoes/10") {
            bearerAuth(citizenToken)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(MarkNotificationReadRequest(isRead = true)))
        }
        assertEquals(HttpStatusCode.NoContent, resEnglish.status)

        val resPortuguese = client.patch("/notificacoes/11") {
            bearerAuth(citizenToken)
            contentType(ContentType.Application.Json)
            setBody("""{"lida": true}""")
        }
        assertEquals(HttpStatusCode.NoContent, resPortuguese.status)
        assertEquals(
            listOf(Triple(1, 10, true), Triple(1, 11, true)),
            markCalls,
        )

        val invalidId = client.patch("/notificacoes/abc") {
            bearerAuth(citizenToken)
            contentType(ContentType.Application.Json)
            setBody("""{"isRead": true}""")
        }
        assertEquals(HttpStatusCode.BadRequest, invalidId.status)

        val otherUsersNotification = client.patch("/notificacoes/10") {
            bearerAuth(otherToken)
            contentType(ContentType.Application.Json)
            setBody("""{"isRead": true}""")
        }
        assertEquals(HttpStatusCode.NotFound, otherUsersNotification.status)
    }
}
