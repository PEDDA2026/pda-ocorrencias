package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IncidentsRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-incidents-routes",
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

    private data class ListingCall(val scope: IncidentScope, val lat: Double?, val lon: Double?)

    private val calls = mutableListOf<ListingCall>()

    private val sampleIncident = IncidentSummaryDto(
        id = 7,
        title = "Buraco na estrada",
        category = "Pavimento",
        state = StateDto(id = 1, state = "Pendente", textColor = null, bgColor = null),
        freguesiaName = "Glória",
        concelhoName = "Aveiro",
        distanceMeters = 0,
        validationsCount = 0,
        interactionsCount = 0,
        dateIso8601 = "2026-12-15T12:00:00.000000Z",
        isHidden = false,
        photos = emptyList(),
    )

    private val fakeListings = IncidentListings { scope, lat, lon ->
        calls += ListingCall(scope, lat, lon)
        listOf(sampleIncident)
    }

    private fun incidentsTest(
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountLookup,
                incidentListings = fakeListings,
            )
        }
        block()
    }

    @Test
    fun unauthenticatedRequestsAreRejected() = incidentsTest {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/contas/eu/ocorrencias").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/tecnico/tarefas").status)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun onlyCitizensListTheirOwnIncidents() = incidentsTest {
        for (userId in listOf(2, 3, 4)) {
            val res = client.get("/contas/eu/ocorrencias") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun onlyTechniciansListTheirTasks() = incidentsTest {
        for (userId in listOf(1, 3, 4)) {
            val res = client.get("/tecnico/tarefas") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun citizenGetsIncidentsReportedByThemselves() = incidentsTest {
        val res = client.get("/contas/eu/ocorrencias") {
            bearerAuth(jwtService.generateToken(1))
            parameter("lat", "40.64")
            parameter("lon", "-8.65")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        assertEquals(listOf(sampleIncident), Json.decodeFromString<List<IncidentSummaryDto>>(res.bodyAsText()))
        assertEquals(listOf(ListingCall(IncidentScope.ReportedBy(1), 40.64, -8.65)), calls)
    }

    @Test
    fun technicianGetsIncidentsAssignedToThemselves() = incidentsTest {
        val res = client.get("/tecnico/tarefas") { bearerAuth(jwtService.generateToken(2)) }

        assertEquals(HttpStatusCode.OK, res.status)
        assertEquals(listOf(sampleIncident), Json.decodeFromString<List<IncidentSummaryDto>>(res.bodyAsText()))
        assertEquals(listOf(ListingCall(IncidentScope.AssignedTo(2), null, null)), calls)
    }
}
