package ocorrencias.grupo2.pda.estga.management

import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.auth.Roles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManagementUsersDatabaseTest {

    private suspend fun ManagementFixture.users(text: String = "resposta-$unique", page: Int = 1, pageSize: Int = 50) =
        api.get("/management/users?q=$text&page=$page&pageSize=$pageSize").decode<Page<ManagedUserDto>>()

    @Test
    fun `the listing has every account that is not deleted, with its entity and incident counts`() =
        withManagementFixture { fx ->
            val incidents = fx.incidents
            incidents.hideIncident()
            val deletedId = incidents.newUser(Roles.CITIZEN)
            incidents.update("UPDATE users SET is_deleted = true WHERE id = ?", deletedId)

            val users = fx.users().items.associateBy { it.id }
            assertFalse(deletedId in users)
            assertEquals(7, users.size)

            val author = users.getValue(incidents.authorId)
            assertEquals(2, author.incidentsCount)
            assertEquals(1, author.removedIncidentsCount)
            assertNull(author.entityId)

            val technician = users.getValue(incidents.technicianId)
            assertEquals(Roles.TECHNICIAN, technician.role)
            assertEquals(incidents.entityId, technician.entityId)
            assertEquals("Entidade ${fx.unique}-0", technician.entityName)
            assertEquals(0, technician.incidentsCount)
        }

    @Test
    fun `pages do not repeat accounts and wildcards are plain text`() = withManagementFixture { fx ->
        val first = fx.users(pageSize = 4)
        val second = fx.users(page = 2, pageSize = 4)
        assertEquals(7L, first.total)
        assertTrue(first.hasMore)
        assertFalse(second.hasMore)
        assertEquals(7, (first.items + second.items).map { it.id }.toSet().size)

        assertEquals(0L, fx.users("resposta_${fx.unique}").total)
        assertEquals(0L, fx.users("%25${fx.unique}").total)
    }

    @Test
    fun `the incidents of an account include the removed ones, which stay out of the own listing`() =
        withManagementFixture { fx ->
            val incidents = fx.incidents
            incidents.hideIncident()

            val managed = fx.api.get("/management/users/${incidents.authorId}/incidents")
                .decode<Page<IncidentSummaryDto>>()
            assertEquals(2L, managed.total)
            assertEquals(listOf(incidents.incidentId), managed.items.filter { it.isHidden }.map { it.id })

            val own = fx.api.get("/accounts/me/incidents", incidents.authorId).decode<Page<IncidentSummaryDto>>()
            assertFalse(incidents.incidentId in own.items.map { it.id })

            fx.api.get("/management/users/${Int.MAX_VALUE}/incidents")
                .assertError(HttpStatusCode.NotFound, "Utilizador não encontrado.")
        }

    @Test
    fun `a created citizen can log in and a repeated email gives 409`() = withManagementFixture { fx ->
        val created = fx.api.post("/management/users", fx.accountJson("rita"))
            .decode<AuthUserResponse>(HttpStatusCode.Created)
        assertEquals(Roles.CITIZEN, created.role)
        assertEquals(created, fx.api.login(created.email).user())

        fx.api.post("/management/users", fx.accountJson("rita")).assertError(HttpStatusCode.Conflict)
    }

    @Test
    fun `editing a citizen keeps the password unless a new one is sent`() = withManagementFixture { fx ->
        val created = fx.api.post("/management/users", fx.accountJson("rita"))
            .decode<AuthUserResponse>(HttpStatusCode.Created)
        val path = "/management/users/${created.id}"
        val newEmail = fx.email("rita-nova")

        val edited = fx.api.put(path, """{"name":"Rita Nova","email":"$newEmail"}""").decode<AuthUserResponse>()
        assertEquals(AuthUserResponse(created.id, "Rita Nova", newEmail, Roles.CITIZEN), edited)
        assertEquals(HttpStatusCode.OK, fx.api.login(newEmail).status)

        fx.api.put(path, """{"name":"Rita Nova","email":"$newEmail","password":"outra-password"}""")
            .decode<AuthUserResponse>()
        assertEquals(HttpStatusCode.Unauthorized, fx.api.login(newEmail).status)
        assertEquals(HttpStatusCode.OK, fx.api.login(newEmail, "outra-password").status)
    }

    @Test
    fun `a rejected edit changes nothing, not even the password`() = withManagementFixture { fx ->
        val created = fx.api.post("/management/users", fx.accountJson("rita"))
            .decode<AuthUserResponse>(HttpStatusCode.Created)
        val taken = fx.emailOf(fx.incidents.authorId)

        fx.api.put(
            "/management/users/${created.id}",
            """{"name":"Outra","email":"$taken","password":"outra-password"}""",
        ).assertError(HttpStatusCode.Conflict, "Já existe uma conta registada com este email.")
        assertEquals(created, fx.api.login(created.email).user())
    }

    @Test
    fun `only citizens can be edited`() = withManagementFixture { fx ->
        val body = """{"name":"A","email":"${fx.email("a")}"}"""
        for (id in listOf(fx.incidents.technicianId, fx.incidents.platformManagerId, Int.MAX_VALUE)) {
            fx.api.put("/management/users/$id", body)
                .assertError(HttpStatusCode.NotFound, "Cidadão não encontrado.")
        }
    }

    @Test
    fun `blocked citizens and team members cannot log in until unblocked`() = withManagementFixture { fx ->
        for (id in listOf(fx.incidents.authorId, fx.incidents.technicianId)) {
            fx.enableLogin(id)
            val email = fx.emailOf(id)
            val path = "/management/users/$id/block"

            assertEquals(HttpStatusCode.NoContent, fx.api.put(path, """{"blocked":true}""").status)
            assertEquals(HttpStatusCode.Forbidden, fx.api.login(email).status)
            assertEquals(HttpStatusCode.Forbidden, fx.api.get("/contas/eu", id).status)
            assertTrue(fx.users(email).items.single().isBlocked)

            assertEquals(HttpStatusCode.NoContent, fx.api.put(path, """{"blocked":false}""").status)
            assertEquals(HttpStatusCode.OK, fx.api.login(email).status)
        }
    }

    @Test
    fun `platform managers cannot be blocked and missing accounts give 404`() = withManagementFixture { fx ->
        val body = """{"blocked":true}"""
        fx.api.put("/management/users/${fx.incidents.platformManagerId}/block", body)
            .assertError(HttpStatusCode.Forbidden, "Não é possível bloquear um gestor da plataforma.")

        val deletedId = fx.incidents.newUser(Roles.CITIZEN)
        fx.incidents.update("UPDATE users SET is_deleted = true WHERE id = ?", deletedId)
        for (id in listOf(deletedId, Int.MAX_VALUE)) {
            fx.api.put("/management/users/$id/block", body)
                .assertError(HttpStatusCode.NotFound, "Utilizador não encontrado.")
        }
    }
}
