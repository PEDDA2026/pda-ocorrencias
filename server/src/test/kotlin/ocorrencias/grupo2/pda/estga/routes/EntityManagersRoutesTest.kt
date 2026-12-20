package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.EntityManagers
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntityManagersRoutesTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-entity-managers-routes",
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

    private data class ListCall(val entityId: Int, val text: String?, val page: Int, val pageSize: Int)
    private data class CreateCall(val entityId: Int, val name: String, val email: String, val passwordHash: String)

    private class FakeEntityManagers : EntityManagers {
        val listCalls = mutableListOf<ListCall>()
        val createCalls = mutableListOf<CreateCall>()

        override suspend fun list(entityId: Int, text: String?, request: PageRequest): Page<EntityTeamMemberDto> {
            listCalls += ListCall(entityId, text, request.page, request.pageSize)
            return Page(
                items = listOf(
                    EntityTeamMemberDto(
                        id = 11,
                        name = "Ana Gestora",
                        email = "ana@entidade.pt",
                        role = UserRoles.ENTITY_MANAGER,
                        isBlocked = false,
                    ),
                ),
                total = 1L,
                page = request.page,
                pageSize = request.pageSize,
                hasMore = false,
            )
        }

        override suspend fun create(
            entityId: Int,
            name: String,
            email: String,
            passwordHash: String,
        ): EntityMemberDto {
            createCalls += CreateCall(entityId, name, email, passwordHash)
            return EntityMemberDto(
                id = 12,
                name = name,
                email = email,
                role = UserRoles.ENTITY_MANAGER,
                entityId = entityId,
            )
        }
    }

    private fun tokenFor(accountId: Int): String = jwtService.generateToken(accountId)

    private fun withTestApp(
        fake: FakeEntityManagers = FakeEntityManagers(),
        block: suspend ApplicationTestBuilder.(FakeEntityManagers) -> Unit,
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountAuthLookup,
                entityManagers = fake,
            )
        }
        block(fake)
    }

    @Test
    fun `only entity managers with an entity are allowed`() = withTestApp { fake ->
        assertEquals(HttpStatusCode.Unauthorized, client.get("/entity/managers").status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/entity/managers").status)

        for (userId in listOf(3, 4, 5, 6)) {
            val getResp = client.get("/entity/managers") { bearerAuth(tokenFor(userId)) }
            assertEquals(HttpStatusCode.Forbidden, getResp.status, "GET should be forbidden for user $userId")

            val postResp = client.post("/entity/managers") {
                bearerAuth(tokenFor(userId))
                contentType(ContentType.Application.Json)
                setBody("""{"name":"Novo","email":"novo@pda.pt","password":"password123","confirmPassword":"password123"}""")
            }
            assertEquals(HttpStatusCode.Forbidden, postResp.status, "POST should be forbidden for user $userId")
        }

        assertTrue(fake.listCalls.isEmpty())
        assertTrue(fake.createCalls.isEmpty())
    }

    @Test
    fun `get entity managers forwards token entityId, trimmed search and bounded pagination`() = withTestApp { fake ->
        val r1 = client.get("/entity/managers?q=%20ana%20&page=2&pageSize=15") {
            bearerAuth(tokenFor(1))
        }
        assertEquals(HttpStatusCode.OK, r1.status)
        val page1 = Json.decodeFromString<Page<EntityTeamMemberDto>>(r1.bodyAsText())
        assertEquals(1, page1.items.size)
        assertEquals("Ana Gestora", page1.items.single().name)

        val r2 = client.get("/entity/managers?q=%20&page=0&pageSize=999") {
            bearerAuth(tokenFor(2))
        }
        assertEquals(HttpStatusCode.OK, r2.status)

        val bad = client.get("/entity/managers?q=%00") { bearerAuth(tokenFor(1)) }
        assertEquals(HttpStatusCode.BadRequest, bad.status)

        assertEquals(
            listOf(
                ListCall(entityId = 10, text = "ana", page = 2, pageSize = 15),
                ListCall(entityId = 20, text = null, page = 1, pageSize = 50),
            ),
            fake.listCalls,
        )
    }

    @Test
    fun `post entity managers normalizes input, hashes password and uses token entityId`() = withTestApp { fake ->
        val response = client.post("/entity/managers") {
            bearerAuth(tokenFor(1))
            contentType(ContentType.Application.Json)
            setBody("""{"name":" Carla ","email":" CARLA@pda.pt ","password":"password123","confirmPassword":"password123"}""")
        }
        assertEquals(HttpStatusCode.Created, response.status)
        val bodyText = response.bodyAsText()
        assertFalse("password" in bodyText)

        val created = Json.decodeFromString<EntityMemberDto>(bodyText)
        assertEquals(
            EntityMemberDto(12, "Carla", "carla@pda.pt", UserRoles.ENTITY_MANAGER, 10),
            created,
        )
        val call = fake.createCalls.single()
        assertEquals(10, call.entityId)
        assertEquals("Carla", call.name)
        assertEquals("carla@pda.pt", call.email)
        assertTrue(PasswordHasher.verify("password123", call.passwordHash))
    }

    @Test
    fun `post entity managers rejects invalid payloads with 400`() = withTestApp { fake ->
        val longPassword = "é".repeat(37)
        val cases = mapOf(
            """{"name":" ","email":"a@pda.pt","password":"password123","confirmPassword":"password123"}""" to
                "O nome é obrigatório.",
            """{"name":"Ana","email":"invalido","password":"password123","confirmPassword":"password123"}""" to
                "O endereço de email não é válido.",
            """{"name":"Ana","email":"a@pda.pt","password":"curta","confirmPassword":"curta"}""" to
                "A password deve ter pelo menos 8 caracteres.",
            """{"name":"Ana","email":"a@pda.pt","password":"$longPassword","confirmPassword":"$longPassword"}""" to
                "A password não pode exceder 72 bytes.",
            """{"name":"Ana","email":"a@pda.pt","password":"password123","confirmPassword":"diferente123"}""" to
                "A confirmação da password não coincide.",
        )

        for ((payload, expectedError) in cases) {
            val response = client.post("/entity/managers") {
                bearerAuth(tokenFor(1))
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            assertEquals(HttpStatusCode.BadRequest, response.status, payload)
            val err = Json.decodeFromString<ErroApi>(response.bodyAsText())
            assertEquals(expectedError, err.mensagem)
        }
        assertTrue(fake.createCalls.isEmpty())
    }

    @Test
    fun `editing peer entity managers is not exposed`() = withTestApp { fake ->
        val patchResp = client.patch("/entity/managers/11") {
            bearerAuth(tokenFor(1))
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Outro"}""")
        }
        val putResp = client.put("/entity/managers/11") {
            bearerAuth(tokenFor(1))
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Outro"}""")
        }
        assertEquals(HttpStatusCode.NotFound, patchResp.status)
        assertEquals(HttpStatusCode.NotFound, putResp.status)
        assertTrue(fake.createCalls.isEmpty())
    }
}
