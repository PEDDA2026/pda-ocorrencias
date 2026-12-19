package ocorrencias.grupo2.pda.estga.management

import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import ocorrencias.grupo2.pda.estga.api.EntityAreaRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.editEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManagementEntitiesDatabaseTest {

    private suspend fun ManagementFixture.strings(sql: String, vararg params: Any?): List<String> =
        bd.executarSelect(sql, *params) { it.getString(1) }

    private suspend fun ManagementFixture.categoryIds(): List<Int> =
        bd.executarSelect("SELECT id FROM category ORDER BY id LIMIT 3") { it.getInt(1) }

    private fun ManagementFixture.entityJson(suffix: String, categoryIds: List<Int>, vararg areas: Pair<String, String>) =
        """{"name":"${entityName(suffix)}","categoryIds":$categoryIds,"areas":[""" +
            areas.joinToString(",") { (type, id) -> """{"type":"$type","id":"$id"}""" } + "]}"

    private suspend fun ManagementFixture.createEntity(suffix: String = "A"): ManagedEntityDto =
        api.post("/management/entities", entityJson(suffix, categoryIds().take(1), "CONCELHO" to "0101"))
            .decode(HttpStatusCode.Created)

    private fun ManagementFixture.memberJson(role: String, name: String) =
        accountJson(name, extra = ""","role":"$role"""")

    private suspend fun ManagementFixture.createMember(entityId: Int, role: String, name: String): EntityMemberDto =
        api.post("/management/entities/$entityId/team", memberJson(role, name)).decode(HttpStatusCode.Created)

    private suspend fun ManagementFixture.setBlocked(path: String, blocked: Boolean): HttpResponse =
        api.put("/management/$path/block", """{"blocked":$blocked}""").also {
            assertEquals(HttpStatusCode.NoContent, it.status)
        }

    @Test
    fun `areas are expanded to freguesias without duplicates`() = withManagementFixture { fx ->
        val concelho = fx.strings("SELECT id FROM freguesia WHERE concelho_id = '0101' ORDER BY id")
        val (first, second) = fx.categoryIds()
        assertTrue(concelho.size > 1)

        val created = fx.api.post(
            "/management/entities",
            fx.entityJson("A", listOf(first, second, first), "CONCELHO" to "0101", "FREGUESIA" to concelho.first()),
        ).decode<ManagedEntityDto>(HttpStatusCode.Created)

        assertEquals(concelho, created.areas.map { it.freguesiaId }.sorted())
        assertEquals(setOf("0101"), created.areas.map { it.concelhoId }.toSet())
        assertEquals(listOf(first, second), created.categories.map { it.id })
        assertFalse(created.isBlocked)

        val distrito = fx.strings("SELECT id FROM freguesia WHERE left(id, 2) = '01' ORDER BY id")
        val byDistrito = fx.api.post(
            "/management/entities",
            fx.entityJson("B", listOf(first), "DISTRITO" to "01"),
        ).decode<ManagedEntityDto>(HttpStatusCode.Created)
        assertEquals(distrito, byDistrito.areas.map { it.freguesiaId }.sorted())

        val listed = fx.api.get("/management/entities?q=Gerida%20${fx.unique}").decode<Page<ManagedEntitySummaryDto>>()
        assertEquals(listOf(created.name, byDistrito.name), listed.items.map { it.name })
    }

    @Test
    fun `editing replaces name, categories and areas`() = withManagementFixture { fx ->
        val created = fx.createEntity()
        val freguesiaId = fx.strings("SELECT min(id) FROM freguesia WHERE concelho_id = '0102'").single()
        val lastCategory = fx.categoryIds().last()

        val edited = fx.api.put(
            "/management/entities/${created.id}",
            fx.entityJson("Nova", listOf(lastCategory), "FREGUESIA" to freguesiaId),
        ).decode<ManagedEntityDto>()

        assertEquals(fx.entityName("Nova"), edited.name)
        assertEquals(listOf(lastCategory), edited.categories.map { it.id })
        assertEquals(listOf(freguesiaId), edited.areas.map { it.freguesiaId })
        assertEquals(edited, fx.api.get("/management/entities/${created.id}").decode<ManagedEntityDto>())
    }

    @Test
    fun `unknown categories and areas are rejected and nothing is saved`() = withManagementFixture { fx ->
        val created = fx.createEntity()
        val category = fx.categoryIds().take(1)
        val cases = mapOf(
            fx.entityJson("X", listOf(Int.MAX_VALUE), "CONCELHO" to "0101") to "Categoria inválida.",
            fx.entityJson("X", category, "CONCELHO" to "9999") to "Área de atuação inválida.",
            fx.entityJson("X", category, "DISTRITO" to "0101") to "Área de atuação inválida.",
            fx.entityJson("X", category, "CONCELHO" to "0101", "FREGUESIA" to "") to "Área de atuação inválida.",
        )
        for ((body, message) in cases) {
            fx.api.post("/management/entities", body).assertError(HttpStatusCode.BadRequest, message, body)
            fx.api.put("/management/entities/${created.id}", body).assertError(HttpStatusCode.BadRequest, message, body)
        }
        assertEquals(
            listOf(created.name),
            fx.strings("SELECT name FROM entity WHERE name LIKE ?", fx.entityName("%")),
        )
        assertEquals(created, fx.api.get("/management/entities/${created.id}").decode<ManagedEntityDto>())
    }

    @Test
    fun `an edit waits for another one in progress and replaces it whole`() = withManagementFixture { fx ->
        val created = fx.createEntity()
        val (first, second) = fx.categoryIds()
        val path = "/management/entities/${created.id}"

        coroutineScope {
            val waiting = fx.bd.transacao {
                editEntity(
                    created.id,
                    SaveEntityRequest(fx.entityName("1"), listOf(first), listOf(EntityAreaRequest("CONCELHO", "0101"))),
                )
                val put = async { fx.api.put(path, fx.entityJson("2", listOf(second), "CONCELHO" to "0102")) }
                assertNull(withTimeoutOrNull(1_000) { put.await() }, "The second edit did not wait.")
                put
            }
            assertEquals(HttpStatusCode.OK, waiting.await().status)
        }

        val final = fx.api.get(path).decode<ManagedEntityDto>()
        assertEquals(fx.entityName("2"), final.name)
        assertEquals(listOf(second), final.categories.map { it.id })
        assertEquals(setOf("0102"), final.areas.map { it.concelhoId }.toSet())
    }

    @Test
    fun `missing entities give 404 everywhere`() = withManagementFixture { fx ->
        val path = "/management/entities/${Int.MAX_VALUE}"
        val body = fx.entityJson("X", fx.categoryIds().take(1), "CONCELHO" to "0101")
        val responses = listOf(
            fx.api.get(path),
            fx.api.put(path, body),
            fx.api.put("$path/block", """{"blocked":true}"""),
            fx.api.get("$path/team"),
            fx.api.post("$path/team", fx.memberJson(Roles.TECHNICIAN, "ana")),
        )
        responses.forEach { it.assertError(HttpStatusCode.NotFound, "Entidade não encontrada.") }
    }

    @Test
    fun `blocking the entity stops its team and unblocking keeps individual blocks`() = withManagementFixture { fx ->
        val entity = fx.createEntity()
        val manager = fx.createMember(entity.id, Roles.ENTITY_MANAGER, "gestora")
        val technician = fx.createMember(entity.id, Roles.TECHNICIAN, "tecnico")
        val blocked = fx.createMember(entity.id, Roles.TECHNICIAN, "bloqueado")
        val accounts = listOf(manager, technician, blocked)
        assertEquals(accounts.map { it.role }, accounts.map { fx.api.login(it.email).user().role })

        fx.setBlocked("users/${blocked.id}", true)
        fx.setBlocked("entities/${entity.id}", true)
        assertTrue(fx.api.get("/management/entities/${entity.id}").decode<ManagedEntityDto>().isBlocked)
        for (account in accounts) {
            assertEquals(HttpStatusCode.Forbidden, fx.api.login(account.email).status, account.name)
            assertEquals(HttpStatusCode.Forbidden, fx.api.get("/contas/eu", account.id).status, account.name)
        }

        fx.setBlocked("entities/${entity.id}", false)
        assertEquals(
            listOf(HttpStatusCode.OK, HttpStatusCode.OK, HttpStatusCode.Forbidden),
            accounts.map { fx.api.login(it.email).status },
        )
    }

    @Test
    fun `the team is filtered by role and text`() = withManagementFixture { fx ->
        val entity = fx.createEntity()
        val manager = fx.createMember(entity.id, Roles.ENTITY_MANAGER, "ana")
        val technician = fx.createMember(entity.id, Roles.TECHNICIAN, "rui")
        val deleted = fx.createMember(entity.id, Roles.TECHNICIAN, "saiu")
        fx.incidents.update("UPDATE users SET is_deleted = true WHERE id = ?", deleted.id)

        suspend fun ids(query: String) = fx.api.get("/management/entities/${entity.id}/team$query")
            .decode<Page<EntityTeamMemberDto>>().items.map { it.id }

        assertEquals(listOf(manager.id, technician.id), ids(""))
        assertEquals(listOf(technician.id), ids("?role=TECNICO"))
        assertEquals(listOf(manager.id), ids("?role=GESTOR_ENTIDADE&q=ANA"))
        assertEquals(emptyList(), ids("?role=TECNICO&q=ana"))
    }

    @Test
    fun `members are edited only through their entity and role`() = withManagementFixture { fx ->
        val entity = fx.createEntity()
        val technician = fx.createMember(entity.id, Roles.TECHNICIAN, "rui")
        val path = "/management/entities/${entity.id}/team"

        val edited = fx.api.put("$path/${technician.id}", """{"role":"TECNICO","name":"Rui Novo"}""")
            .decode<EntityMemberDto>()
        assertEquals(technician.copy(name = "Rui Novo"), edited)
        assertEquals(HttpStatusCode.OK, fx.api.login(technician.email).status)

        val notFound = listOf(
            "$path/${technician.id}" to Roles.ENTITY_MANAGER,
            "$path/${fx.incidents.technicianId}" to Roles.TECHNICIAN,
            "/management/entities/${fx.incidents.entityId}/team/${technician.id}" to Roles.TECHNICIAN,
        )
        for ((memberPath, role) in notFound) {
            fx.api.put(memberPath, """{"role":"$role","name":"X"}""")
                .assertError(HttpStatusCode.NotFound, "Membro não encontrado nesta entidade.")
        }

        val taken = fx.emailOf(fx.incidents.authorId)
        fx.api.put("$path/${technician.id}", """{"role":"TECNICO","email":"$taken"}""")
            .assertError(HttpStatusCode.Conflict)
        fx.api.post(path, fx.memberJson(Roles.TECHNICIAN, "rui")).assertError(HttpStatusCode.Conflict)
    }
}
