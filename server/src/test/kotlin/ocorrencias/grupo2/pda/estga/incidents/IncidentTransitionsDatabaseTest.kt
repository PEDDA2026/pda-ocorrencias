package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.deleteAccount
import ocorrencias.grupo2.pda.estga.bd.transitionIncident
import org.postgresql.util.PSQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IncidentTransitionsDatabaseTest {

    @Test
    fun `entity assigns, technician analyses and entity closes`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)

        assertEquals(fx.authorId, fx.transition(fx.managerId, ASSIGNED, fx.technicianId))
        assertEquals(ASSIGNED, fx.state())
        assertEquals(listOf(fx.technicianId), fx.technicianIds())

        assertEquals(fx.authorId, fx.transition(fx.technicianId, IN_ANALYSIS))
        assertEquals(IN_ANALYSIS, fx.state())

        assertEquals(fx.authorId, fx.transition(fx.managerId, CLOSED))
        assertEquals(CLOSED, fx.state())
        assertEquals(emptyList(), fx.authorNotifications())
    }

    @Test
    fun `only an entity the incident is routed to can take it on`() = withIncidentFixture { fx ->
        fx.assertRejected("PD403", fx.managerId, ASSIGNED, fx.technicianId)

        fx.routeTo(fx.otherEntityId)
        fx.assertRejected("PD403", fx.managerId, ASSIGNED, fx.technicianId)

        // Right freguesia, but not the category.
        fx.update(
            "INSERT INTO area_operation (entity_id, freguesia_id) SELECT ?, freguesia_id FROM incident WHERE id = ?",
            fx.entityId,
            fx.incidentId,
        )
        fx.assertRejected("PD403", fx.managerId, ASSIGNED, fx.technicianId)

        fx.transition(fx.otherManagerId, ASSIGNED, fx.otherTechnicianId)
    }

    @Test
    fun `routing is found beyond the first page of the entity listing`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        // Newer incidents with the same title come first in the listing.
        fx.update(
            "INSERT INTO incident (title, x, y, date, state_id, reporter_user_id, freguesia_id) " +
                "SELECT title, x, y, date + interval '1 hour', state_id, reporter_user_id, freguesia_id " +
                "FROM incident, generate_series(1, 60) WHERE id = ?",
            fx.incidentId,
        )
        fx.update(
            "INSERT INTO incident_category (incident_id, category_id) " +
                "SELECT i.id, ic.category_id FROM incident i, incident_category ic " +
                "WHERE ic.incident_id = ? AND i.reporter_user_id = ? ON CONFLICT DO NOTHING",
            fx.incidentId,
            fx.authorId,
        )

        fx.transition(fx.managerId, ASSIGNED, fx.technicianId)
        assertEquals(ASSIGNED, fx.state())
    }

    @Test
    fun `assigned account must be an active technician of the entity`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        val blockedId = fx.newUser(Roles.TECHNICIAN, fx.entityId)
        fx.update("UPDATE users SET is_blocked = true WHERE id = ?", blockedId)
        val deletedId = fx.newUser(Roles.TECHNICIAN, fx.entityId)
        fx.bd.deleteAccount(deletedId)

        for (technicianId in listOf(null, Int.MAX_VALUE, fx.managerId, fx.authorId, blockedId, deletedId)) {
            fx.assertRejected("PD400", fx.managerId, ASSIGNED, technicianId)
        }
        fx.assertRejected("PD403", fx.managerId, ASSIGNED, fx.otherTechnicianId)
        assertEquals(emptyList(), fx.technicianIds())
    }

    @Test
    fun `other entities and technicians cannot act after an entity took it on`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        fx.routeTo(fx.otherEntityId)
        fx.transition(fx.managerId, ASSIGNED, fx.technicianId)

        fx.assertRejected("PD403", fx.otherManagerId, ASSIGNED, fx.otherTechnicianId)
        fx.assertRejected("PD403", fx.otherManagerId, CLOSED)
        fx.assertRejected("PD403", fx.colleagueId, IN_ANALYSIS)
        fx.assertRejected("PD403", fx.otherTechnicianId, IN_ANALYSIS)
        fx.assertRejected("PD403", fx.managerId, IN_ANALYSIS)

        fx.transition(fx.technicianId, IN_ANALYSIS)
        fx.assertRejected("PD403", fx.technicianId, CLOSED)
        fx.assertRejected("PD403", fx.otherManagerId, CLOSED)
    }

    @Test
    fun `every other state change is a conflict`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        fx.assign(fx.technicianId)
        val allowed = setOf(REPORTED to ASSIGNED, ASSIGNED to IN_ANALYSIS, IN_ANALYSIS to CLOSED)

        for (from in IncidentStates.ALL) {
            fx.setState(from)
            for (to in IncidentStates.ALL) {
                if (from to to in allowed) continue
                for (userId in listOf(fx.managerId, fx.technicianId)) {
                    fx.assertRejected("PD409", userId, to, fx.technicianId)
                }
            }
        }
    }

    @Test
    fun `citizens and platform managers are rejected`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        for (userId in listOf(fx.authorId, fx.platformManagerId)) {
            fx.assertRejected("PD403", userId, ASSIGNED, fx.technicianId)
        }
    }

    @Test
    fun `hidden and unknown incidents are not found`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        fx.hideIncident()

        for (incidentId in listOf(fx.incidentId, Int.MAX_VALUE)) {
            fx.assertRejected("PD404", fx.managerId, ASSIGNED, fx.technicianId, incidentId)
        }
    }

    @Test
    fun `only one of several simultaneous entities takes the incident on`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        fx.routeTo(fx.otherEntityId)
        val requests = List(2) {
            listOf(fx.managerId to fx.technicianId, fx.otherManagerId to fx.otherTechnicianId)
        }.flatten()

        val results = coroutineScope {
            requests.map { (managerId, technicianId) ->
                async(Dispatchers.IO) { runCatching { fx.transition(managerId, ASSIGNED, technicianId) } }
            }.awaitAll()
        }

        assertEquals(1, results.count { it.isSuccess })
        // The same entity finds an illegal change; the other one is no longer allowed.
        assertEquals(
            listOf("PD403", "PD403", "PD409"),
            results.mapNotNull { (it.exceptionOrNull() as? PSQLException)?.sqlState }.sorted(),
        )
        assertEquals(1, fx.technicianIds().size)
    }

    private fun IncidentFixture.routeTo(entityId: Int) {
        update(
            "UPDATE incident SET freguesia_id = (SELECT id FROM freguesia ORDER BY id LIMIT 1) WHERE id = ?",
            incidentId,
        )
        update(
            "INSERT INTO area_operation (entity_id, freguesia_id) SELECT ?, freguesia_id FROM incident WHERE id = ?",
            entityId,
            incidentId,
        )
        update(
            "INSERT INTO area_expertise (entity_id, category_id) " +
                "SELECT ?, category_id FROM incident_category WHERE incident_id = ?",
            entityId,
            incidentId,
        )
    }

    private suspend fun IncidentFixture.state(): String = detail().state.state

    private suspend fun IncidentFixture.technicianIds(): List<Int> =
        detail().assignedTechnicians.map { it.technicianId }

    private suspend fun IncidentFixture.transition(
        userId: Int,
        state: String,
        technicianId: Int? = null,
        incidentId: Int = this.incidentId,
    ): Int = bd.transitionIncident(incidentId, userId, TransitionIncidentRequest(state, technicianId))

    private suspend fun IncidentFixture.assertRejected(
        sqlState: String,
        userId: Int,
        state: String,
        technicianId: Int? = null,
        incidentId: Int = this.incidentId,
    ) {
        val case = "userId=$userId, state=$state, technicianId=$technicianId"
        val stateBefore = state()
        val error = assertFailsWith<PSQLException>(case) { transition(userId, state, technicianId, incidentId) }
        assertEquals(sqlState, error.sqlState, case)
        assertEquals(stateBefore, state(), case)
    }

    private companion object {
        const val REPORTED = IncidentStates.REPORTED
        const val ASSIGNED = IncidentStates.ASSIGNED_TECHNICIAN
        const val IN_ANALYSIS = IncidentStates.IN_ANALYSIS
        const val CLOSED = IncidentStates.CLOSED
    }
}
