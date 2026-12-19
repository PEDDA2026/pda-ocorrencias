package ocorrencias.grupo2.pda.estga.management

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.EntityAreaRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.ManagementEntities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManagementEntitiesRoutesTest {
    private val calls = mutableListOf<String>()
    private val saved = mutableListOf<SaveEntityRequest>()
    private var lastHash: String? = null

    private val fake = object : ManagementEntities {
        override suspend fun list(text: String?, request: PageRequest): Page<ManagedEntitySummaryDto> {
            calls += "list $text ${request.page} ${request.pageSize}"
            return Page(emptyList(), 0, request.page, request.pageSize, false)
        }

        override suspend fun find(entityId: Int) =
            ManagedEntityDto(entityId, "Câmara", false, emptyList(), emptyList()).takeIf { entityId != 404 }

        override suspend fun create(request: SaveEntityRequest): Int {
            saved += request
            return 30
        }

        override suspend fun edit(entityId: Int, request: SaveEntityRequest) {
            calls += "edit $entityId"
            saved += request
        }

        override suspend fun setBlocked(entityId: Int, isBlocked: Boolean) {
            calls += "block $entityId $isBlocked"
        }

        override suspend fun team(
            entityId: Int,
            role: String?,
            text: String?,
            request: PageRequest,
        ): Page<EntityTeamMemberDto> {
            calls += "team $entityId $role $text ${request.page} ${request.pageSize}"
            return Page(emptyList(), 0, request.page, request.pageSize, false)
        }

        override suspend fun createMember(
            entityId: Int,
            role: String,
            name: String,
            email: String,
            passwordHash: String,
        ): EntityMemberDto {
            calls += "createMember"
            lastHash = passwordHash
            return EntityMemberDto(50, name, email, role, entityId)
        }

        override suspend fun editMember(
            entityId: Int,
            role: String,
            memberId: Int,
            name: String?,
            email: String?,
            passwordHash: String?,
        ): EntityMemberDto {
            calls += "editMember $name $email"
            lastHash = passwordHash
            return EntityMemberDto(memberId, name ?: "Atual", email ?: "atual@pda.pt", role, entityId)
        }
    }

    private fun test(block: suspend ManagementClient.() -> Unit) = managementRoutesTest(
        configure = { jwt, accounts ->
            module(jwtService = jwt, accountsRepository = accounts, managementEntities = fake)
        },
        block = block,
    )

    @Test
    fun `only platform managers are accepted`() = test {
        assertOnlyPlatformManagers(
            HttpMethod.Get to "/management/entities",
            HttpMethod.Post to "/management/entities",
            HttpMethod.Get to "/management/entities/10",
            HttpMethod.Put to "/management/entities/10",
            HttpMethod.Put to "/management/entities/10/block",
            HttpMethod.Get to "/management/entities/10/team",
            HttpMethod.Post to "/management/entities/10/team",
            HttpMethod.Put to "/management/entities/10/team/2",
        )
        assertTrue(calls.isEmpty() && saved.isEmpty())
    }

    @Test
    fun `creating and editing normalize the request and answer with the entity`() = test {
        val body = """{"name":" Câmara ","categoryIds":[1],"areas":[{"type":"concelho","id":" 0101 "}]}"""
        val expected = SaveEntityRequest("Câmara", listOf(1), listOf(EntityAreaRequest("CONCELHO", "0101")))

        assertEquals(30, post("/management/entities", body).decode<ManagedEntityDto>(HttpStatusCode.Created).id)
        assertEquals(10, put("/management/entities/10", body).decode<ManagedEntityDto>().id)
        assertEquals(listOf(expected, expected), saved.toList())
    }

    @Test
    fun `invalid entities are rejected with 400`() = test {
        val area = """[{"type":"CONCELHO","id":"0101"}]"""
        val cases = mapOf(
            """{"name":" ","categoryIds":[1],"areas":$area}""" to "O nome é obrigatório.",
            """{"name":"${"a".repeat(151)}","categoryIds":[1],"areas":$area}""" to
                "O nome não pode exceder 150 caracteres.",
            """{"name":"A","categoryIds":[],"areas":$area}""" to "Selecione pelo menos uma categoria.",
            """{"name":"A","categoryIds":[1],"areas":[]}""" to "Selecione pelo menos uma área de atuação.",
            """{"name":"A","categoryIds":[1],"areas":[{"type":"PAIS","id":"1"}]}""" to
                "Tipo de área inválido. Use DISTRITO, CONCELHO ou FREGUESIA.",
            """{"name":"A"}""" to "Corpo do pedido inválido.",
        )
        for ((body, message) in cases) {
            post("/management/entities", body).assertError(HttpStatusCode.BadRequest, message, body)
            put("/management/entities/10", body).assertError(HttpStatusCode.BadRequest, message, body)
        }
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `listing, detail, block and team pass their parameters on`() = test {
        get("/management/entities?q=agueda&page=2&pageSize=5")
        assertEquals(10, get("/management/entities/10").decode<ManagedEntityDto>().id)
        get("/management/entities/404").assertError(HttpStatusCode.NotFound, "Entidade não encontrada.")
        get("/management/entities/abc").assertError(HttpStatusCode.BadRequest, "ID de entidade inválido.")
        assertEquals(HttpStatusCode.NoContent, put("/management/entities/10/block", """{"blocked":true}""").status)
        get("/management/entities/10/team")
        get("/management/entities/10/team?role=tecnico&q=ana&page=2&pageSize=5")
        assertEquals(
            listOf("list agueda 2 5", "block 10 true", "team 10 null null 1 20", "team 10 TECNICO ana 2 5"),
            calls.toList(),
        )
    }

    @Test
    fun `creating a member hashes the password and does not return it`() = test {
        val response = post(
            "/management/entities/10/team",
            """{"role":"gestor_entidade","name":"Ana","email":"ANA@pda.pt",""" +
                """"password":"$TEST_PASSWORD","confirmPassword":"$TEST_PASSWORD"}""",
        )
        assertEquals(
            EntityMemberDto(50, "Ana", "ana@pda.pt", Roles.ENTITY_MANAGER, 10),
            response.decode(HttpStatusCode.Created),
        )
        assertTrue(PasswordHasher.verify(TEST_PASSWORD, lastHash!!))
        assertFalse("password" in response.bodyAsText())
    }

    @Test
    fun `editing a member only touches the fields sent`() = test {
        val edited = put("/management/entities/10/team/2", """{"role":"TECNICO","name":"Rui"}""")
        assertEquals("Rui", edited.decode<EntityMemberDto>().name)
        assertEquals(listOf("editMember Rui null"), calls.toList())
        assertNull(lastHash)
    }

    @Test
    fun `invalid members are rejected with 400`() = test {
        for (role in listOf("CIDADAO", "GESTOR_PLATAFORMA", "")) {
            val message = "Papel inválido. Use TECNICO ou GESTOR_ENTIDADE."
            post(
                "/management/entities/10/team",
                """{"role":"$role","name":"A","email":"a@pda.pt","password":"12345678","confirmPassword":"12345678"}""",
            ).assertError(HttpStatusCode.BadRequest, message, role)
            put("/management/entities/10/team/2", """{"role":"$role","name":"A"}""")
                .assertError(HttpStatusCode.BadRequest, message, role)
        }
        get("/management/entities/10/team?role=CIDADAO").assertError(HttpStatusCode.BadRequest)
        put("/management/entities/10/team/2", """{"role":"TECNICO"}""")
            .assertError(HttpStatusCode.BadRequest, "Indique pelo menos um campo para atualizar.")
        put("/management/entities/10/team/0", """{"role":"TECNICO","name":"A"}""")
            .assertError(HttpStatusCode.BadRequest, "ID de membro inválido.")
        assertTrue(calls.isEmpty())
    }
}
