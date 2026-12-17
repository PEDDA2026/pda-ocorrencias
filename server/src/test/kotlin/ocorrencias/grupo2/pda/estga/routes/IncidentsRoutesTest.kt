package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository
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

    private val sampleSummary = IncidentSummaryDto(
        id = 1,
        title = "Buraco no pavimento junto ao DETI",
        category = "🕳️ Buraco na via pública",
        state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = 120,
        validationsCount = 2,
        interactionsCount = 3,
        dateIso8601 = "2026-12-16T12:00:00.000000Z",
        isHidden = false,
        photos = emptyList(),
        x = -8.6594,
        y = 40.6332,
    )

    private val sampleDetail = IncidentDetailDto(
        id = 1,
        title = "Buraco no pavimento junto ao DETI",
        description = "Buraco fundo na faixa de rodagem.",
        x = -8.6594,
        y = 40.6332,
        dateIso8601 = "2026-12-16T12:00:00.000000Z",
        isHidden = false,
        state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
        reporterName = "Cidadão Demo 1",
        reporterId = 2,
        freguesia = null,
        photos = emptyList(),
        categories = listOf(CategoryDto(2, "🕳️ Buraco na via pública", 1000)),
        validationsCount = 2,
        invalidationsCount = 0,
        interactionsCount = 3,
        assignedTechnicians = emptyList(),
        responses = emptyList(),
    )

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
        repository: IncidentsRepository,
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(incidents = repository)
        }
        block()
    }

    private fun listingsTest(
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
    fun `public feed endpoint returns incidents list without authentication`() {
        var receivedLat: Double? = -1.0
        var receivedLon: Double? = -1.0
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(userLat: Double?, userLon: Double?): List<IncidentSummaryDto> {
                receivedLat = userLat
                receivedLon = userLon
                return listOf(sampleSummary)
            }

            override suspend fun getIncidentDetail(id: Int): IncidentDetailDto? = null
        }

        incidentsTest(repo) {
            val response = client.get("/incidents")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = Json.decodeFromString<List<IncidentSummaryDto>>(response.bodyAsText())
            assertEquals(listOf(sampleSummary), result)
            assertEquals(null, receivedLat)
            assertEquals(null, receivedLon)
        }
    }

    @Test
    fun `public feed endpoint forwards optional lat and lon query parameters`() {
        var receivedLat: Double? = null
        var receivedLon: Double? = null
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(userLat: Double?, userLon: Double?): List<IncidentSummaryDto> {
                receivedLat = userLat
                receivedLon = userLon
                return emptyList()
            }

            override suspend fun getIncidentDetail(id: Int): IncidentDetailDto? = null
        }

        incidentsTest(repo) {
            val response = client.get("/incidents?lat=40.6305&lon=-8.6575")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = Json.decodeFromString<List<IncidentSummaryDto>>(response.bodyAsText())
            assertEquals(emptyList(), result)
            assertEquals(40.6305, receivedLat)
            assertEquals(-8.6575, receivedLon)
        }
    }

    @Test
    fun `incident detail endpoint returns 200 400 and 404 appropriately`() {
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(userLat: Double?, userLon: Double?): List<IncidentSummaryDto> =
                emptyList()

            override suspend fun getIncidentDetail(id: Int): IncidentDetailDto? =
                if (id == sampleDetail.id) sampleDetail else null
        }

        incidentsTest(repo) {
            val okResponse = client.get("/incidents/1")
            assertEquals(HttpStatusCode.OK, okResponse.status)
            assertEquals(sampleDetail, Json.decodeFromString<IncidentDetailDto>(okResponse.bodyAsText()))

            assertEquals(HttpStatusCode.BadRequest, client.get("/incidents/abc").status)
            assertEquals(HttpStatusCode.BadRequest, client.get("/incidents/0").status)
            assertEquals(HttpStatusCode.NotFound, client.get("/incidents/999").status)
        }
    }

    @Test
    fun unauthenticatedRequestsAreRejected() = listingsTest {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/contas/eu/ocorrencias").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/tecnico/tarefas").status)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun onlyCitizensListTheirOwnIncidents() = listingsTest {
        for (userId in listOf(2, 3, 4)) {
            val res = client.get("/contas/eu/ocorrencias") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun onlyTechniciansListTheirTasks() = listingsTest {
        for (userId in listOf(1, 3, 4)) {
            val res = client.get("/tecnico/tarefas") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun citizenGetsIncidentsReportedByThemselves() = listingsTest {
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
    fun technicianGetsIncidentsAssignedToThemselves() = listingsTest {
        val res = client.get("/tecnico/tarefas") { bearerAuth(jwtService.generateToken(2)) }

        assertEquals(HttpStatusCode.OK, res.status)
        assertEquals(listOf(sampleIncident), Json.decodeFromString<List<IncidentSummaryDto>>(res.bodyAsText()))
        assertEquals(listOf(ListingCall(IncidentScope.AssignedTo(2), null, null)), calls)
    }
}
