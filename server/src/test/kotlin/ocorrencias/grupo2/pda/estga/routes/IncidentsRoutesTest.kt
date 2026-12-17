package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class IncidentsRoutesTest {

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

    private fun incidentsTest(
        repository: IncidentsRepository,
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(incidents = repository)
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
}
