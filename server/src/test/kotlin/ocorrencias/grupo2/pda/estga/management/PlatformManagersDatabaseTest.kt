package ocorrencias.grupo2.pda.estga.management

import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.PlatformManagerDto
import ocorrencias.grupo2.pda.estga.auth.Roles
import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformManagersDatabaseTest {

    @Test
    fun `a created manager has no entity, is listed and can log in and manage the own account`() =
        withManagementFixture { fx ->
            val created = fx.api.post("/management/platform-managers", fx.accountJson("ana"))
                .decode<PlatformManagerDto>(HttpStatusCode.Created)

            val entityIds = fx.bd.executarSelect("SELECT entity_id FROM users WHERE id = ?", created.id) {
                it.getObject("entity_id")
            }
            assertEquals(listOf<Any?>(null), entityIds)

            val listed = fx.api.get("/management/platform-managers?q=ANA-${fx.unique}").decode<Page<PlatformManagerDto>>()
            assertEquals(listOf(created), listed.items)
            assertEquals(1L, listed.total)

            assertEquals(Roles.PLATFORM_MANAGER, fx.api.login(created.email).user().role)

            val renamed = fx.api.send(
                HttpMethod.Patch,
                "/contas/eu",
                """{"name":"Ana Maria","email":"${created.email}"}""",
                created.id,
            ).decode<AuthUserResponse>()
            assertEquals("Ana Maria", renamed.name)

            val changed = fx.api.send(
                HttpMethod.Put,
                "/contas/eu/password",
                """{"currentPassword":"$TEST_PASSWORD","newPassword":"outra-password"}""",
                created.id,
            )
            assertEquals(HttpStatusCode.NoContent, changed.status)
            assertEquals(created.id, fx.api.login(created.email, "outra-password").user().id)
        }

    @Test
    fun `a repeated email gives 409, whatever the case`() = withManagementFixture { fx ->
        val authorEmail = fx.emailOf(fx.incidents.authorId).uppercase()
        fx.api.post("/management/platform-managers", fx.accountJson("ana", email = authorEmail))
            .assertError(HttpStatusCode.Conflict, "Já existe uma conta registada com este email.")
    }

    @Test
    fun `only active platform managers are listed`() = withManagementFixture { fx ->
        val deletedId = fx.incidents.newUser(Roles.PLATFORM_MANAGER)
        fx.incidents.update("UPDATE users SET is_deleted = true WHERE id = ?", deletedId)

        val listed = fx.api.get("/management/platform-managers?q=resposta-${fx.unique}").decode<Page<PlatformManagerDto>>()
        assertEquals(listOf(fx.incidents.platformManagerId), listed.items.map { it.id })
    }
}
