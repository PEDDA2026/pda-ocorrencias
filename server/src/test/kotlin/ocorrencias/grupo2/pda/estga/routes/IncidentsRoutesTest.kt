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
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateCountDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder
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
        5 to AccountAuthData(5, Roles.ENTITY_MANAGER, null, true),
    )

    private val accountLookup = AccountAuthLookup { accounts[it] }

    private data class ListingCall(
        val scope: IncidentScope,
        val filter: IncidentFilter,
        val page: Int,
        val pageSize: Int,
    )

    private val calls = mutableListOf<ListingCall>()
    private val countCalls = mutableListOf<Int>()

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

    private val sampleCounts = listOf(
        StateCountDto("REPORTADA", 3),
        StateCountDto("FECHADA", 1),
    )

    private val fakeListings = object : IncidentListings {
        override suspend fun list(
            scope: IncidentScope,
            filter: IncidentFilter,
            page: Int,
            pageSize: Int,
        ): Page<IncidentSummaryDto> {
            calls += ListingCall(scope, filter, page, pageSize)
            return Page(
                items = listOf(sampleSummary),
                total = 1,
                page = page,
                pageSize = pageSize,
                hasMore = false,
            )
        }

        override suspend fun countsForEntity(entityId: Int): List<StateCountDto> {
            countCalls += entityId
            return sampleCounts
        }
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
    fun `public feed endpoint returns paginated incidents without authentication`() {
        var receivedFilter: IncidentFilter? = null
        var receivedPage = 0
        var receivedPageSize = 0
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(
                filter: IncidentFilter,
                page: Int,
                pageSize: Int,
            ): Page<IncidentSummaryDto> {
                receivedFilter = filter
                receivedPage = page
                receivedPageSize = pageSize
                return Page(listOf(sampleSummary), total = 1, page = page, pageSize = pageSize, hasMore = false)
            }

            override suspend fun getIncidentDetail(id: Int): IncidentDetailDto? = null
        }

        incidentsTest(repo) {
            val response = client.get("/incidents")
            assertEquals(HttpStatusCode.OK, response.status)
            val result = Json.decodeFromString<Page<IncidentSummaryDto>>(response.bodyAsText())
            assertEquals(listOf(sampleSummary), result.items)
            assertEquals(1, result.total)
            assertEquals(IncidentFilter(), receivedFilter)
            assertEquals(1, receivedPage)
            assertEquals(20, receivedPageSize)
        }
    }

    @Test
    fun `public feed endpoint parses filter parameters and clamps pageSize to 50`() {
        var receivedFilter: IncidentFilter? = null
        var receivedPage = 0
        var receivedPageSize = 0
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(
                filter: IncidentFilter,
                page: Int,
                pageSize: Int,
            ): Page<IncidentSummaryDto> {
                receivedFilter = filter
                receivedPage = page
                receivedPageSize = pageSize
                return Page(emptyList(), total = 0, page = page, pageSize = pageSize, hasMore = false)
            }

            override suspend fun getIncidentDetail(id: Int): IncidentDetailDto? = null
        }

        incidentsTest(repo) {
            val response = client.get("/incidents") {
                parameter("q", "buraco")
                parameter("categoryId", "2")
                parameter("lat", "40.6305")
                parameter("lon", "-8.6575")
                parameter("radiusMeters", "1500")
                parameter("includeClosed", "false")
                parameter("order", "distance")
                parameter("page", "0")
                parameter("pageSize", "999")
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(
                IncidentFilter(
                    text = "buraco",
                    categoryId = 2,
                    lat = 40.6305,
                    lon = -8.6575,
                    radiusMeters = 1500,
                    includeClosed = false,
                    order = IncidentSortOrder.DISTANCE,
                ),
                receivedFilter,
            )
            assertEquals(1, receivedPage)
            assertEquals(50, receivedPageSize)
        }
    }

    @Test
    fun `incident detail endpoint returns 200 400 and 404 appropriately`() {
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(
                filter: IncidentFilter,
                page: Int,
                pageSize: Int,
            ): Page<IncidentSummaryDto> = Page(emptyList(), 0, page, pageSize, false)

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
    fun `unauthenticated listing requests are rejected with 401`() = listingsTest {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/accounts/me/incidents").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/entity/incidents").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/technician/assigned-incidents").status)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `only citizens can list their own incidents`() = listingsTest {
        for (userId in listOf(2, 3, 4)) {
            val res = client.get("/accounts/me/incidents") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `only entity managers with an entity can list entity incidents`() = listingsTest {
        for (userId in listOf(1, 2, 4, 5)) {
            val res = client.get("/entity/incidents") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
        assertTrue(countCalls.isEmpty())
    }

    @Test
    fun `only technicians can list their assigned incidents`() = listingsTest {
        for (userId in listOf(1, 3, 4)) {
            val res = client.get("/technician/assigned-incidents") { bearerAuth(jwtService.generateToken(userId)) }
            assertEquals(HttpStatusCode.Forbidden, res.status)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `citizen gets paginated incidents reported by themselves`() = listingsTest {
        val res = client.get("/accounts/me/incidents") {
            bearerAuth(jwtService.generateToken(1))
            parameter("lat", "40.64")
            parameter("lon", "-8.65")
            parameter("page", "2")
            parameter("pageSize", "10")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        val body = Json.decodeFromString<Page<IncidentSummaryDto>>(res.bodyAsText())
        assertEquals(listOf(sampleSummary), body.items)
        assertEquals(2, body.page)
        assertEquals(10, body.pageSize)
        assertEquals(
            listOf(ListingCall(IncidentScope.ReportedBy(1), IncidentFilter(lat = 40.64, lon = -8.65), 2, 10)),
            calls,
        )
    }

    @Test
    fun `entity manager gets entity incidents page and state counts`() = listingsTest {
        val res = client.get("/entity/incidents") {
            bearerAuth(jwtService.generateToken(3))
            parameter("q", "luz")
            parameter("stateId", "1")
            parameter("categoryId", "4")
            parameter("freguesiaId", "010512")
            parameter("withoutTechnician", "true")
            parameter("includeClosed", "false")
            parameter("page", "1")
            parameter("pageSize", "15")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        val body = Json.decodeFromString<EntityIncidentsPageDto>(res.bodyAsText())
        assertEquals(listOf(sampleSummary), body.page.items)
        assertEquals(sampleCounts, body.counts)
        assertEquals(listOf(10), countCalls)
        assertEquals(
            listOf(
                ListingCall(
                    scope = IncidentScope.ForEntity(10),
                    filter = IncidentFilter(
                        text = "luz",
                        stateId = 1,
                        categoryId = 4,
                        freguesiaId = "010512",
                        withoutTechnician = true,
                        includeClosed = false,
                    ),
                    page = 1,
                    pageSize = 15,
                )
            ),
            calls,
        )
    }

    @Test
    fun `technician gets paginated assigned incidents with filters`() = listingsTest {
        val res = client.get("/technician/assigned-incidents") {
            bearerAuth(jwtService.generateToken(2))
            parameter("stateId", "2")
            parameter("includeClosed", "false")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        val body = Json.decodeFromString<Page<IncidentSummaryDto>>(res.bodyAsText())
        assertEquals(listOf(sampleSummary), body.items)
        assertEquals(
            listOf(
                ListingCall(
                    scope = IncidentScope.AssignedTo(2),
                    filter = IncidentFilter(stateId = 2, includeClosed = false),
                    page = 1,
                    pageSize = 20,
                )
            ),
            calls,
        )
    }
}
