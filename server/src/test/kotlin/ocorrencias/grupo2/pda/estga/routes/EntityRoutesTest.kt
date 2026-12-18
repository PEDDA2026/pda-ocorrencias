package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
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
import ocorrencias.grupo2.pda.estga.api.CreateTechnicianRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansCountsDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAssignedIncidentDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.TechnicianResponseDto
import ocorrencias.grupo2.pda.estga.api.UpdateTechnicianRequest
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.EntityTechniciansRepository
import ocorrencias.grupo2.pda.estga.users.UserRoles
import org.postgresql.util.PSQLException
import org.postgresql.util.ServerErrorMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntityRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-entity-technicians-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val accounts = mapOf(
        1 to AccountAuthData(accountId = 1, role = Roles.ENTITY_MANAGER, entityId = 10, isActive = true),
        2 to AccountAuthData(accountId = 2, role = Roles.ENTITY_MANAGER, entityId = 20, isActive = true),
        3 to AccountAuthData(accountId = 3, role = Roles.ENTITY_MANAGER, entityId = null, isActive = true),
        4 to AccountAuthData(accountId = 4, role = Roles.CITIZEN, entityId = null, isActive = true),
        5 to AccountAuthData(accountId = 5, role = Roles.TECHNICIAN, entityId = 10, isActive = true),
        6 to AccountAuthData(accountId = 6, role = Roles.PLATFORM_MANAGER, entityId = null, isActive = true),
    )

    private val accountAuthLookup = AccountAuthLookup { userId -> accounts[userId] }

    private data class ListCall(
        val entityId: Int,
        val text: String?,
        val filter: TechnicianAvailabilityFilter,
        val page: Int,
        val pageSize: Int,
    )

    private data class CreateCall(
        val entityId: Int,
        val name: String,
        val email: String,
        val passwordHash: String,
    )

    private data class EditCall(
        val entityId: Int,
        val technicianId: Int,
        val name: String?,
        val email: String?,
        val passwordHash: String?,
    )

    private class FakeEntityTechniciansRepository : EntityTechniciansRepository {
        val listCalls = mutableListOf<ListCall>()
        val createCalls = mutableListOf<CreateCall>()
        val editCalls = mutableListOf<EditCall>()
        val detailCalls = mutableListOf<Pair<Int, Int>>()

        var listResponse: EntityTechniciansPageDto = EntityTechniciansPageDto(
            page = Page(
                items = listOf(
                    EntityTechnicianSummaryDto(
                        id = 101,
                        name = "Ana Técnica",
                        email = "ana@entidade.pt",
                        inField = false,
                        assignedCount = 2,
                        openCount = 0,
                    ),
                    EntityTechnicianSummaryDto(
                        id = 102,
                        name = "Bruno Campo",
                        email = "bruno@entidade.pt",
                        inField = true,
                        assignedCount = 3,
                        openCount = 1,
                    ),
                ),
                total = 2L,
                page = 1,
                pageSize = 20,
                hasMore = false,
            ),
            counts = EntityTechniciansCountsDto(total = 2L, available = 1L, inField = 1L),
        )

        var detailResponse: EntityTechnicianDetailDto? = EntityTechnicianDetailDto(
            id = 102,
            name = "Bruno Campo",
            email = "bruno@entidade.pt",
            inField = true,
            assignedCount = 1,
            openCount = 1,
            assignedIncidents = listOf(
                TechnicianAssignedIncidentDto(
                    id = 500,
                    title = "Semáforo avariado",
                    state = StateDto(
                        id = 2,
                        state = "TÉCNICO ATRIBUÍDO",
                        textColor = "#FFFFFF",
                        bgColor = "#1565C0",
                    ),
                    freguesiaName = "Águeda e Borralha",
                    concelhoName = "Águeda",
                    dateIso8601 = "2026-04-10T09:30:00.000000Z",
                ),
            ),
            responses = listOf(
                TechnicianResponseDto(
                    id = 700,
                    incidentId = 500,
                    incidentTitle = "Semáforo avariado",
                    description = "Equipa a caminho para reparação.",
                    dateIso8601 = "2026-04-10T10:00:00.000000Z",
                    photos = listOf("resp-1.jpg"),
                ),
            ),
        )

        var createError: Throwable? = null
        var editError: Throwable? = null

        override suspend fun listTechnicians(
            entityId: Int,
            text: String?,
            filter: TechnicianAvailabilityFilter,
            page: Int,
            pageSize: Int,
        ): EntityTechniciansPageDto {
            listCalls += ListCall(entityId, text, filter, page, pageSize)
            return listResponse
        }

        override suspend fun getTechnicianDetail(
            entityId: Int,
            technicianId: Int,
        ): EntityTechnicianDetailDto? {
            detailCalls += entityId to technicianId
            return detailResponse
        }

        override suspend fun createTechnician(
            entityId: Int,
            name: String,
            email: String,
            passwordHash: String,
        ): EntityMemberDto {
            createCalls += CreateCall(entityId, name, email, passwordHash)
            createError?.let { throw it }
            return EntityMemberDto(
                id = 200,
                name = name,
                email = email,
                role = UserRoles.TECHNICIAN,
                entityId = entityId,
            )
        }

        override suspend fun editTechnician(
            entityId: Int,
            technicianId: Int,
            name: String?,
            email: String?,
            passwordHash: String?,
        ): EntityMemberDto {
            editCalls += EditCall(entityId, technicianId, name, email, passwordHash)
            editError?.let { throw it }
            return EntityMemberDto(
                id = technicianId,
                name = name ?: "Nome Atual",
                email = email ?: "atual@entidade.pt",
                role = UserRoles.TECHNICIAN,
                entityId = entityId,
            )
        }
    }

    private fun entityTest(
        repository: FakeEntityTechniciansRepository = FakeEntityTechniciansRepository(),
        block: suspend ApplicationTestBuilder.(FakeEntityTechniciansRepository) -> Unit,
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountAuthLookup,
                entityTechnicians = repository,
            )
        }
        block(repository)
    }

    private fun psqlBusinessError(sqlState: String, message: String): PSQLException =
        PSQLException(ServerErrorMessage("SERROR\u0000C$sqlState\u0000M$message\u0000"))

    @Test
    fun `unauthenticated requests to all technician routes return 401`() = entityTest { _ ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/entity/technicians").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/entity/technicians/101").status)
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.post("/entity/technicians") {
                contentType(ContentType.Application.Json)
                setBody(
                    Json.encodeToString(
                        CreateTechnicianRequest("Ana", "ana@pda.pt", "Password123!", "Password123!"),
                    ),
                )
            }.status,
        )
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.patch("/entity/technicians/101") {
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Novo Nome")))
            }.status,
        )
    }

    @Test
    fun `non-entity-manager roles and entity manager without entityId return 403`() = entityTest { repo ->
        val forbiddenUserIds = listOf(3, 4, 5, 6)

        for (userId in forbiddenUserIds) {
            val token = jwtService.generateToken(userId)

            assertEquals(
                HttpStatusCode.Forbidden,
                client.get("/entity/technicians") { bearerAuth(token) }.status,
                "Expected 403 for user $userId on GET /entity/technicians",
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.get("/entity/technicians/101") { bearerAuth(token) }.status,
                "Expected 403 for user $userId on GET /entity/technicians/101",
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.post("/entity/technicians") {
                    bearerAuth(token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            CreateTechnicianRequest("Ana", "ana@pda.pt", "Password123!", "Password123!"),
                        ),
                    )
                }.status,
                "Expected 403 for user $userId on POST /entity/technicians",
            )
            assertEquals(
                HttpStatusCode.Forbidden,
                client.patch("/entity/technicians/101") {
                    bearerAuth(token)
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Novo")))
                }.status,
                "Expected 403 for user $userId on PATCH /entity/technicians/101",
            )
        }

        assertTrue(repo.listCalls.isEmpty())
        assertTrue(repo.createCalls.isEmpty())
        assertTrue(repo.editCalls.isEmpty())
        assertTrue(repo.detailCalls.isEmpty())
    }

    @Test
    fun `list technicians extracts entityId from token and forwards query params`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val response = client.get("/entity/technicians?q=bruno&filter=in_field&page=2&pageSize=10") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = Json.decodeFromString<EntityTechniciansPageDto>(response.bodyAsText())
        assertEquals(2L, body.counts.total)
        assertEquals(1L, body.counts.available)
        assertEquals(1L, body.counts.inField)
        assertEquals(2, body.page.items.size)

        assertEquals(
            listOf(
                ListCall(
                    entityId = 10,
                    text = "bruno",
                    filter = TechnicianAvailabilityFilter.IN_FIELD,
                    page = 2,
                    pageSize = 10,
                ),
            ),
            repo.listCalls,
        )
    }

    @Test
    fun `list technicians defaults blank filter and clamps pagination bounds`() = entityTest { repo ->
        val token = jwtService.generateToken(2)

        val response = client.get("/entity/technicians?q=%20%20&filter=&page=-3&pageSize=999") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            listOf(
                ListCall(
                    entityId = 20,
                    text = null,
                    filter = TechnicianAvailabilityFilter.ALL,
                    page = 1,
                    pageSize = 50,
                ),
            ),
            repo.listCalls,
        )
    }

    @Test
    fun `list technicians rejects unknown availability filter with 400`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val response = client.get("/entity/technicians?filter=BUSY") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(repo.listCalls.isEmpty())
    }

    @Test
    fun `create technician normalizes fields, hashes password and returns 201`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val response = client.post("/entity/technicians") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    CreateTechnicianRequest(
                        name = "  Joana Técnica  ",
                        email = "  Joana.Tecnica@Entidade.PT ",
                        password = "StrongPassword123!",
                        confirmPassword = "StrongPassword123!",
                    ),
                ),
            )
        }

        assertEquals(HttpStatusCode.Created, response.status)
        val created = Json.decodeFromString<EntityMemberDto>(response.bodyAsText())
        assertEquals(200, created.id)
        assertEquals("Joana Técnica", created.name)
        assertEquals("joana.tecnica@entidade.pt", created.email)
        assertEquals(UserRoles.TECHNICIAN, created.role)
        assertEquals(10, created.entityId)

        val call = assertNotNull(repo.createCalls.singleOrNull())
        assertEquals(10, call.entityId)
        assertEquals("Joana Técnica", call.name)
        assertEquals("joana.tecnica@entidade.pt", call.email)
        assertFalse(call.passwordHash == "StrongPassword123!")
        assertTrue(PasswordHasher.verify("StrongPassword123!", call.passwordHash))
    }

    @Test
    fun `create technician validates inputs before calling repository`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val invalidRequests = listOf(
            CreateTechnicianRequest("   ", "ana@pda.pt", "Password123!", "Password123!"),
            CreateTechnicianRequest("A".repeat(101), "ana@pda.pt", "Password123!", "Password123!"),
            CreateTechnicianRequest("Ana", "email-invalido", "Password123!", "Password123!"),
            CreateTechnicianRequest("Ana", "ana@pda.pt", "short", "short"),
            CreateTechnicianRequest("Ana", "ana@pda.pt", "A".repeat(73), "A".repeat(73)),
            CreateTechnicianRequest("Ana", "ana@pda.pt", "Password123!", "Different123!"),
        )

        for (request in invalidRequests) {
            val response = client.post("/entity/technicians") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(request))
            }
            assertEquals(HttpStatusCode.BadRequest, response.status, "Expected 400 for $request")
        }

        assertTrue(repo.createCalls.isEmpty())
    }

    @Test
    fun `create technician maps PD409 duplicate email to 409 Conflict`() = entityTest { repo ->
        repo.createError = psqlBusinessError("PD409", "Já existe uma conta registada com este email.")
        val token = jwtService.generateToken(1)

        val response = client.post("/entity/technicians") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    CreateTechnicianRequest("Ana", "ana@pda.pt", "Password123!", "Password123!"),
                ),
            )
        }

        assertEquals(HttpStatusCode.Conflict, response.status)
        val error = Json.decodeFromString<ErroApi>(response.bodyAsText())
        assertEquals(409, error.codigo)
    }

    @Test
    fun `get technician detail returns 200 with assigned incidents and responses`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val response = client.get("/entity/technicians/102") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val detail = Json.decodeFromString<EntityTechnicianDetailDto>(response.bodyAsText())
        assertEquals(102, detail.id)
        assertTrue(detail.inField)
        assertEquals(1, detail.assignedIncidents.size)
        assertEquals(500, detail.assignedIncidents.single().id)
        assertEquals(1, detail.responses.size)
        assertEquals(500, detail.responses.single().incidentId)
        assertEquals(listOf(10 to 102), repo.detailCalls)
    }

    @Test
    fun `get technician detail returns 404 when not found and 400 on invalid id`() = entityTest { repo ->
        repo.detailResponse = null
        val token = jwtService.generateToken(1)

        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/entity/technicians/999") { bearerAuth(token) }.status,
        )
        assertEquals(
            HttpStatusCode.BadRequest,
            client.get("/entity/technicians/abc") { bearerAuth(token) }.status,
        )
        assertEquals(
            HttpStatusCode.BadRequest,
            client.get("/entity/technicians/0") { bearerAuth(token) }.status,
        )
    }

    @Test
    fun `edit technician supports partial updates and hashes password`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val response = client.patch("/entity/technicians/101") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    UpdateTechnicianRequest(
                        name = "  Ana Atualizada  ",
                        email = "  ANA.NOVA@Entidade.PT  ",
                        password = "NewPassword456!",
                        confirmPassword = "NewPassword456!",
                    ),
                ),
            )
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val updated = Json.decodeFromString<EntityMemberDto>(response.bodyAsText())
        assertEquals(101, updated.id)
        assertEquals("Ana Atualizada", updated.name)
        assertEquals("ana.nova@entidade.pt", updated.email)

        val call = assertNotNull(repo.editCalls.singleOrNull())
        assertEquals(10, call.entityId)
        assertEquals(101, call.technicianId)
        assertEquals("Ana Atualizada", call.name)
        assertEquals("ana.nova@entidade.pt", call.email)
        assertNotNull(call.passwordHash)
        assertTrue(PasswordHasher.verify("NewPassword456!", call.passwordHash))
    }

    @Test
    fun `edit technician with only name leaves email and password null`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        val response = client.patch("/entity/technicians/101") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Apenas Nome")))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val call = assertNotNull(repo.editCalls.singleOrNull())
        assertEquals("Apenas Nome", call.name)
        assertNull(call.email)
        assertNull(call.passwordHash)
    }

    @Test
    fun `edit technician rejects empty patch, invalid fields and invalid id with 400`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        assertEquals(
            HttpStatusCode.BadRequest,
            client.patch("/entity/technicians/101") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(UpdateTechnicianRequest()))
            }.status,
        )
        assertEquals(
            HttpStatusCode.BadRequest,
            client.patch("/entity/technicians/101") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(
                    Json.encodeToString(
                        UpdateTechnicianRequest(password = "Password123!", confirmPassword = "Other123!"),
                    ),
                )
            }.status,
        )
        assertEquals(
            HttpStatusCode.BadRequest,
            client.patch("/entity/technicians/not-an-id") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Valido")))
            }.status,
        )

        assertTrue(repo.editCalls.isEmpty())
    }

    @Test
    fun `edit technician maps PD404 and PD409 to 404 and 409`() = entityTest { repo ->
        val token = jwtService.generateToken(1)

        repo.editError = psqlBusinessError("PD404", "Membro não encontrado nesta entidade.")
        assertEquals(
            HttpStatusCode.NotFound,
            client.patch("/entity/technicians/101") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Novo")))
            }.status,
        )

        repo.editError = ErroNegocio(HttpStatusCode.Conflict, "Email já registado.")
        assertEquals(
            HttpStatusCode.Conflict,
            client.patch("/entity/technicians/101") {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(UpdateTechnicianRequest(email = "duplicado@pda.pt")))
            }.status,
        )
    }
}
