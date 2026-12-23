package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.patch
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentResponse
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateCountDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.CreatedIncident
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.geo.FreguesiasTeste
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.DatabaseIncidentCreator
import ocorrencias.grupo2.pda.estga.repositories.IncidentCreator
import ocorrencias.grupo2.pda.estga.repositories.IncidentEditor
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository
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

            override suspend fun getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto? = null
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

            override suspend fun getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto? = null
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

            override suspend fun getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto? =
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
    fun `incident detail is read with the session when there is one`() {
        val viewers = mutableListOf<Int?>()
        val repo = object : IncidentsRepository {
            override suspend fun listIncidents(
                filter: IncidentFilter,
                page: Int,
                pageSize: Int,
            ): Page<IncidentSummaryDto> = Page(emptyList(), 0, page, pageSize, false)

            override suspend fun getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto? {
                viewers += userId
                return sampleDetail.takeIf { userId == 1 }
            }
        }

        testApplication {
            application {
                module(incidents = repo, jwtService = jwtService, accountsRepository = accountLookup)
            }

            assertEquals(HttpStatusCode.NotFound, client.get("/incidents/1").status)
            for ((userId, status) in mapOf(1 to HttpStatusCode.OK, 2 to HttpStatusCode.NotFound)) {
                val response = client.get("/incidents/1") { bearerAuth(jwtService.generateToken(userId)) }
                assertEquals(status, response.status)
            }
            assertEquals(listOf(null, 1, 2), viewers)

            val invalidToken = client.get("/incidents/1") { bearerAuth("invalid") }
            assertEquals(HttpStatusCode.Unauthorized, invalidToken.status)
            assertEquals(3, viewers.size)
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

    @Test
    fun `technician filters assigned incidents by text, category and distance`() = listingsTest {
        val res = client.get("/technician/assigned-incidents") {
            bearerAuth(jwtService.generateToken(2))
            parameter("q", "buraco")
            parameter("categoryId", "4")
            parameter("lat", "40.6305")
            parameter("lon", "-8.6575")
            parameter("radiusMeters", "1500")
            parameter("order", "DISTANCE")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        assertEquals(
            listOf(
                ListingCall(
                    scope = IncidentScope.AssignedTo(2),
                    filter = IncidentFilter(
                        text = "buraco",
                        categoryId = 4,
                        lat = 40.6305,
                        lon = -8.6575,
                        radiusMeters = 1500,
                        order = IncidentSortOrder.DISTANCE,
                    ),
                    page = 1,
                    pageSize = 20,
                )
            ),
            calls,
        )
    }

    private data class CreationCall(
        val userId: Int,
        val request: CreateIncidentRequest,
        val freguesiaId: String?,
        val photos: List<String>,
    )

    private val creationCalls = mutableListOf<CreationCall>()
    private val pushes = mutableListOf<PushEvent>()

    private val fakeCreator = IncidentCreator { userId, request, freguesiaId, photos ->
        creationCalls += CreationCall(userId, request, freguesiaId, photos)
        CreatedIncident(42, notifiedUserIds = listOf(7, 9))
    }

    private val expectedPush = PushEvent(listOf(7, 9), 42, "Nova ocorrência numa área que segues.")

    private val photosDir = Files.createTempDirectory("pda-incidents-test")

    @AfterTest
    fun deletePhotos() {
        photosDir.toFile().deleteRecursively()
    }

    private fun storedPhotos(): List<String> = photosDir.toFile().list().orEmpty().toList()

    /** FreguesiasTeste: this point is inside freguesia 020202; swapping x and y leaves every freguesia. */
    private val creationRequest = CreateIncidentRequest(
        title = "Buraco na estrada",
        description = "Junto à passadeira.",
        x = 2.5,
        y = 0.5,
        categoryIds = listOf(2, 3),
    )

    private fun jpeg(marker: Int): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), marker.toByte())

    private fun creationTest(
        creator: IncidentCreator = fakeCreator,
        freguesias: LocalizadorFreguesias? = FreguesiasTeste.localizador(),
        publishPush: (PushEvent) -> Unit = { pushes += it },
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                freguesias = freguesias,
                photosStorage = PhotosStorage(photosDir = photosDir),
                jwtService = jwtService,
                accountsRepository = accountLookup,
                incidentCreator = creator,
                publishPush = publishPush,
            )
        }
        block()
    }

    /** Sends the photos in the given order; photo `i` has the content `jpeg(i)`. */
    private suspend fun ApplicationTestBuilder.postIncident(
        userId: Int? = 1,
        data: String = Json.encodeToString(creationRequest),
        photoIndexes: Iterable<Int> = listOf(0, 1),
    ): HttpResponse = client.post("/incidents") {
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
    fun `citizen creates an incident without photos and the followers are notified`() = creationTest {
        val response = postIncident(photoIndexes = emptyList())

        assertEquals(HttpStatusCode.Created, response.status)
        assertEquals(CreateIncidentResponse(42), Json.decodeFromString<CreateIncidentResponse>(response.bodyAsText()))
        assertEquals(listOf(CreationCall(1, creationRequest, "020202", emptyList())), creationCalls)
        assertEquals(listOf(expectedPush), pushes)
    }

    @Test
    fun `no push is sent when nobody follows the freguesia`() =
        creationTest(creator = { _, _, _, _ -> CreatedIncident(42) }) {
            assertEquals(HttpStatusCode.Created, postIncident().status)
            assertTrue(pushes.isEmpty())
        }

    @Test
    fun `push failure does not fail the creation nor remove its photos`() =
        creationTest(publishPush = { throw IllegalStateException("Push indisponível.") }) {
            val response = postIncident()

            assertEquals(HttpStatusCode.Created, response.status)
            assertEquals(CreateIncidentResponse(42), Json.decodeFromString(response.bodyAsText()))
            assertEquals(creationCalls.single().photos.toSet(), storedPhotos().toSet())
            assertEquals(2, storedPhotos().size)
        }

    @Test
    fun `photos are stored and referenced in index order`() = creationTest {
        val response = postIncident(photoIndexes = listOf(1, 0))

        assertEquals(HttpStatusCode.Created, response.status)
        val refs = creationCalls.single().photos
        assertEquals(2, refs.size)
        refs.forEachIndexed { index, ref ->
            assertContentEquals(jpeg(index), Files.readAllBytes(photosDir.resolve(ref)))
        }
    }

    @Test
    fun `point outside every freguesia is rejected with 400`() = creationTest {
        val swapped = creationRequest.copy(x = creationRequest.y, y = creationRequest.x)
        val response = postIncident(data = Json.encodeToString(swapped))

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(
            "A localização tem de ficar em Portugal.",
            Json.decodeFromString<ErroApi>(response.bodyAsText()).mensagem,
        )
        assertNothingCreated("outside every freguesia")
    }

    @Test
    fun `only authenticated citizens can create incidents`() = creationTest {
        val cases = mapOf(
            null to HttpStatusCode.Unauthorized,
            2 to HttpStatusCode.Forbidden,
            3 to HttpStatusCode.Forbidden,
            4 to HttpStatusCode.Forbidden,
        )

        for ((userId, status) in cases) {
            assertEquals(status, postIncident(userId = userId).status, "user $userId")
            assertNothingCreated("user $userId")
        }
    }

    @Test
    fun `invalid creation requests are rejected with 400`() = creationTest {
        val invalidData = mapOf(
            "missing title" to """{"x":2.5,"y":0.5,"categoryIds":[2]}""",
            "short title" to Json.encodeToString(creationRequest.copy(title = "Oi")),
            "no categories" to Json.encodeToString(creationRequest.copy(categoryIds = emptyList())),
        )

        for ((case, data) in invalidData) {
            assertEquals(HttpStatusCode.BadRequest, postIncident(data = data).status, case)
            assertNothingCreated(case)
        }

        assertEquals(HttpStatusCode.BadRequest, postIncident(photoIndexes = 0..6).status)
        assertNothingCreated("seventh photo")
    }

    @Test
    fun `creation without loaded freguesias returns 503`() = creationTest(freguesias = null) {
        assertEquals(HttpStatusCode.ServiceUnavailable, postIncident().status)
        assertNothingCreated("no freguesias")
    }

    @Test
    fun `database rejections remove the photos and send no push`() {
        val serverMessage = "Mensagem do Postgres."
        val internalError = HttpStatusCode.InternalServerError to "Erro interno do servidor."
        val cases = mapOf(
            "PD400" to (HttpStatusCode.BadRequest to serverMessage),
            "PD403" to (HttpStatusCode.Forbidden to serverMessage),
            "23503" to internalError,
            "23505" to internalError,
        )

        for ((sqlState, expected) in cases) {
            val (status, message) = expected
            val session = FailingSession(serverError(sqlState, serverMessage))

            creationTest(DatabaseIncidentCreator(session)) {
                val response = postIncident()

                assertEquals(status, response.status, sqlState)
                assertEquals(message, Json.decodeFromString<ErroApi>(response.bodyAsText()).mensagem, sqlState)
                assertEquals(emptyList(), storedPhotos(), sqlState)
                assertTrue(pushes.isEmpty(), sqlState)
            }
        }
    }

    @Test
    fun `photos are kept and no push is sent when the database outcome is unknown`() {
        val failures = mapOf(
            "lost connection" to PSQLException("Ligação perdida.", PSQLState.CONNECTION_FAILURE),
            "no SQLSTATE" to PSQLException("Sem estado.", null),
            "server shutdown" to serverError("57P01", "terminating connection"),
            "driver error" to PSQLException("Erro do driver.", PSQLState.NUMERIC_VALUE_OUT_OF_RANGE),
        )

        for ((case, failure) in failures) {
            val photosBefore = storedPhotos().size

            creationTest(DatabaseIncidentCreator(FailingSession(failure))) {
                assertEquals(HttpStatusCode.InternalServerError, postIncident().status, case)
                assertEquals(photosBefore + 2, storedPhotos().size, case)
                assertTrue(pushes.isEmpty(), case)
            }
        }
    }

    @Test
    fun `repeated submission answers with the same id, keeps no photos and sends no push`() {
        val repeated = IncidentCreator { _, _, _, _ ->
            CreatedIncident(42, isRepeated = true, notifiedUserIds = listOf(7))
        }

        creationTest(repeated) {
            val response = postIncident()

            assertEquals(HttpStatusCode.Created, response.status)
            assertEquals(CreateIncidentResponse(42), Json.decodeFromString(response.bodyAsText()))
            assertEquals(emptyList(), storedPhotos())
            assertTrue(pushes.isEmpty())
        }
    }

    @Test
    fun `invalid submission id is rejected with 400`() = creationTest {
        val response = postIncident(data = Json.encodeToString(creationRequest.copy(clientId = "abc")))

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(creationCalls.isEmpty())
        assertEquals(emptyList(), storedPhotos())
    }

    private data class EditCall(
        val incidentId: Int,
        val userId: Int,
        val request: UpdateIncidentRequest,
        val freguesiaId: String?,
    )

    private val editCalls = mutableListOf<EditCall>()

    private fun editingTest(
        freguesias: LocalizadorFreguesias? = FreguesiasTeste.localizador(),
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                freguesias = freguesias,
                jwtService = jwtService,
                accountsRepository = accountLookup,
                incidentEditor = IncidentEditor { incidentId, userId, request, freguesiaId ->
                    editCalls += EditCall(incidentId, userId, request, freguesiaId)
                },
            )
        }
        block()
    }

    private suspend fun ApplicationTestBuilder.patchIncident(
        body: String,
        userId: Int? = 1,
        incidentId: String = "7",
    ): HttpResponse = client.patch("/incidents/$incidentId") {
        if (userId != null) bearerAuth(jwtService.generateToken(userId))
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    @Test
    fun `edit sends only the given fields and finds the freguesia of a new position`() = editingTest {
        assertEquals(HttpStatusCode.NoContent, patchIncident("""{"title":"Outro título"}""").status)
        assertEquals(HttpStatusCode.NoContent, patchIncident("""{"x":2.5,"y":0.5}""").status)

        assertEquals(
            listOf(
                EditCall(7, 1, UpdateIncidentRequest(title = "Outro título"), null),
                EditCall(7, 1, UpdateIncidentRequest(x = 2.5, y = 0.5), "020202"),
            ),
            editCalls,
        )
    }

    @Test
    fun `invalid edits are rejected with 400`() = editingTest {
        val bodies = listOf(
            """{"title":"abc"}""",
            """{"categoryIds":[]}""",
            """{"x":2.5}""",
            """{"y":0.5}""",
            """{"x":500.0,"y":0.5}""",
            """{"x":0.5,"y":2.5}""",
            """{"description":"a\u0000b"}""",
            "{",
        )

        for (body in bodies) assertEquals(HttpStatusCode.BadRequest, patchIncident(body).status, body)
        assertEquals(HttpStatusCode.BadRequest, patchIncident("{}", incidentId = "abc").status)
        assertTrue(editCalls.isEmpty())
    }

    @Test
    fun `without freguesias only the position cannot be edited`() = editingTest(freguesias = null) {
        assertEquals(HttpStatusCode.ServiceUnavailable, patchIncident("""{"x":2.5,"y":0.5}""").status)
        assertEquals(HttpStatusCode.NoContent, patchIncident("""{"title":"Outro título"}""").status)
    }

    @Test
    fun `only authenticated citizens can edit`() = editingTest {
        assertEquals(HttpStatusCode.Unauthorized, patchIncident("{}", userId = null).status)
        for (userId in 2..4) assertEquals(HttpStatusCode.Forbidden, patchIncident("{}", userId).status, "user $userId")
        assertTrue(editCalls.isEmpty())
    }
}
