package ocorrencias.grupo2.pda.estga.management

import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.push.PushEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncidentModerationDatabaseTest {

    private suspend fun ManagementFixture.moderated(filter: String = "") =
        api.get("/management/incidents?q=$unique$filter").decode<Page<ManagedIncidentDto>>()

    private suspend fun ManagementFixture.feedIds() =
        api.get("/incidents?q=$unique", userId = null).decode<Page<IncidentSummaryDto>>().items.map { it.id }

    @Test
    fun `a removed incident leaves the feed, stays visible to its author and comes back when restored`() =
        withManagementFixture { fx ->
            val id = fx.incidents.incidentId
            val path = "/management/incidents/$id/removal"
            assertTrue(id in fx.feedIds())

            assertEquals(HttpStatusCode.NoContent, fx.api.post(path).status)
            assertFalse(id in fx.feedIds())
            assertTrue(fx.api.get("/incidents/$id", fx.incidents.authorId).decode<IncidentDetailDto>().isHidden)
            fx.api.get("/incidents/$id", userId = null).assertError(HttpStatusCode.NotFound)
            assertEquals(
                listOf(
                    PushEvent(
                        listOf(fx.incidents.authorId),
                        id,
                        "A sua ocorrência foi removida pela gestão da plataforma.",
                    ),
                ),
                fx.pushes,
            )
            assertTrue(fx.incidents.authorNotifications().isEmpty())

            assertEquals(HttpStatusCode.NoContent, fx.api.delete(path).status)
            assertTrue(id in fx.feedIds())
            assertEquals(1, fx.pushes.size)
        }

    @Test
    fun `removing or restoring twice gives 409 and a missing incident 404`() = withManagementFixture { fx ->
        val path = "/management/incidents/${fx.incidents.incidentId}/removal"
        fx.api.delete(path).assertError(HttpStatusCode.Conflict, "A ocorrência não está removida.")
        fx.api.post(path)
        fx.api.post(path).assertError(HttpStatusCode.Conflict, "A ocorrência já está removida.")
        assertEquals(1, fx.pushes.size)

        val missing = "/management/incidents/${Int.MAX_VALUE}/removal"
        fx.api.post(missing).assertError(HttpStatusCode.NotFound, "Ocorrência não encontrada.")
        fx.api.delete(missing).assertError(HttpStatusCode.NotFound, "Ocorrência não encontrada.")
    }

    @Test
    fun `the listing shows visible and removed incidents and filters them`() = withManagementFixture { fx ->
        val hiddenId = fx.incidents.incidentId
        fx.incidents.hideIncident()
        val inFreguesiaId = fx.incidents.newIncident()
        val freguesiaId = fx.bd.executarSelect("SELECT min(id) FROM freguesia") { it.getString(1) }.single()
        fx.incidents.update("UPDATE incident SET freguesia_id = ? WHERE id = ?", freguesiaId, inFreguesiaId)

        val all = fx.moderated()
        assertEquals(3L, all.total)
        assertEquals(listOf(hiddenId), all.items.filter { it.incident.isHidden }.map { it.incident.id })

        assertEquals(listOf(hiddenId), fx.moderated("&removed=true").items.map { it.incident.id })
        assertFalse(hiddenId in fx.moderated("&removed=false").items.map { it.incident.id })
        assertEquals(listOf(inFreguesiaId), fx.moderated("&freguesiaId=$freguesiaId").items.map { it.incident.id })

        val page = fx.moderated("&pageSize=2")
        assertEquals(2, page.items.size)
        assertTrue(page.hasMore)
    }

    @Test
    fun `an incident is flagged from the third invalidation on`() = withManagementFixture { fx ->
        val id = fx.incidents.incidentId
        suspend fun invalidate() = fx.incidents.update(
            "INSERT INTO invalid (incident_id, user_id) VALUES (?, ?)",
            id,
            fx.incidents.newUser(Roles.CITIZEN),
        )

        repeat(2) { invalidate() }
        assertEquals(0L, fx.moderated("&flagged=true").total)
        assertEquals(2, fx.moderated().items.single { it.incident.id == id }.invalidationsCount)

        invalidate()
        val flagged = fx.moderated("&flagged=true").items.single()
        assertEquals(id, flagged.incident.id)
        assertEquals(3, flagged.invalidationsCount)
    }
}
