package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.updateIncident
import org.postgresql.util.PSQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class IncidentEditingDatabaseTest {

    @Test
    fun `only the given fields change`() = withIncidentFixture { fx ->
        val before = fx.detail()

        fx.edit(UpdateIncidentRequest(title = "  Título novo  "))
        assertEquals(before.copy(title = "Título novo"), fx.detail())

        fx.edit(UpdateIncidentRequest(description = "Descrição nova"))
        assertEquals(before.copy(title = "Título novo", description = "Descrição nova"), fx.detail())

        fx.edit(UpdateIncidentRequest())
        assertEquals(before.copy(title = "Título novo", description = "Descrição nova"), fx.detail())
    }

    @Test
    fun `moving the incident replaces its freguesia and other edits keep it`() = withIncidentFixture { fx ->
        val freguesiaId = fx.bd.executarSelect("SELECT id FROM freguesia ORDER BY id LIMIT 1") { it.getString(1) }.single()

        fx.edit(UpdateIncidentRequest(x = -8.5, y = 40.5), freguesiaId)
        fx.edit(UpdateIncidentRequest(title = "Outro título"))

        val detail = fx.detail()
        assertEquals(-8.5 to 40.5, detail.x to detail.y)
        assertEquals(freguesiaId, detail.freguesia?.id)
    }

    @Test
    fun `categories are replaced`() = withIncidentFixture { fx ->
        val ids = fx.bd.executarSelect("SELECT id FROM category ORDER BY id DESC LIMIT 2") { it.getInt(1) }

        fx.edit(UpdateIncidentRequest(categoryIds = ids + ids))

        assertEquals(ids.toSet(), fx.detail().categories.map { it.id }.toSet())
        assertEquals(2, fx.detail().categories.size)
    }

    @Test
    fun `invalid values change nothing`() = withIncidentFixture { fx ->
        val before = fx.detail()
        val invalid = listOf(
            UpdateIncidentRequest(title = " "),
            UpdateIncidentRequest(title = "Título novo", categoryIds = emptyList()),
            UpdateIncidentRequest(title = "Título novo", categoryIds = listOf(Int.MAX_VALUE)),
            UpdateIncidentRequest(x = -8.5),
            UpdateIncidentRequest(x = Double.NaN, y = 40.5),
        )

        for (request in invalid) fx.assertRejected("PD400", fx.authorId, request)
        assertEquals(before, fx.detail())
    }

    @Test
    fun `only the author can edit`() = withIncidentFixture { fx ->
        fx.assertRejected("PD403", fx.newUser(Roles.CITIZEN))
        for (userId in listOf(fx.technicianId, fx.managerId, fx.platformManagerId)) fx.assertRejected("PD403", userId)
        fx.assertRejected("PD404", fx.authorId, incidentId = Int.MAX_VALUE)
        fx.assertRejected("PD404", Int.MAX_VALUE)
    }

    @Test
    fun `hidden incident is a conflict for the author and unknown to others`() = withIncidentFixture { fx ->
        fx.hideIncident()

        fx.assertRejected("PD409", fx.authorId)
        fx.assertRejected("PD404", fx.newUser(Roles.CITIZEN))
    }

    @Test
    fun `incident can only be edited while reported`() = withIncidentFixture { fx ->
        for (state in listOf("TÉCNICO ATRIBUÍDO", "EM ANÁLISE", "FECHADA")) {
            fx.setState(state)
            fx.assertRejected("PD409", fx.authorId)
        }
    }

    @Test
    fun `edit waits for a concurrent state change and then is refused`() = withIncidentFixture { fx ->
        fx.bd.dataSource.connection.use { connection ->
            connection.autoCommit = false
            connection.prepareStatement(
                "UPDATE incident SET state_id = (SELECT id FROM state WHERE state = 'TÉCNICO ATRIBUÍDO') WHERE id = ?",
            ).use { statement ->
                statement.setInt(1, fx.incidentId)
                statement.executeUpdate()
            }

            coroutineScope {
                val edit = async(Dispatchers.IO) { runCatching { fx.edit(UpdateIncidentRequest(title = "Tarde demais")) } }
                withTimeout(10_000) {
                    while (fx.blockedEdits() == 0) delay(20)
                }
                connection.commit()

                val failure = assertNotNull(edit.await().exceptionOrNull())
                assertEquals("PD409", (failure as PSQLException).sqlState)
            }
        }
    }

    private suspend fun IncidentFixture.edit(
        request: UpdateIncidentRequest,
        freguesiaId: String? = null,
    ) = bd.updateIncident(incidentId, authorId, request, freguesiaId)

    private suspend fun IncidentFixture.blockedEdits(): Int = bd.executarSelect(
        "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND query LIKE '%pr_update_incident%'",
    ) { it.getInt(1) }.single()

    private suspend fun IncidentFixture.assertRejected(
        sqlState: String,
        userId: Int,
        request: UpdateIncidentRequest = UpdateIncidentRequest(title = "Título novo"),
        incidentId: Int = this.incidentId,
    ) {
        val error = assertFailsWith<PSQLException>("userId=$userId $request") {
            bd.updateIncident(incidentId, userId, request, freguesiaId = null)
        }
        assertEquals(sqlState, error.sqlState, "userId=$userId $request")
    }
}
