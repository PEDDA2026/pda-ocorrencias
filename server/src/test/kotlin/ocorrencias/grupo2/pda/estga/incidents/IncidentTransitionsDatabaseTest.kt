package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.createResponse
import ocorrencias.grupo2.pda.estga.bd.deleteAccount
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.transitionIncident
import ocorrencias.grupo2.pda.estga.bd.unassignTechnician
import org.postgresql.util.PSQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IncidentTransitionsDatabaseTest {

    @Test
    fun `entity assigns multiple technicians, technician toggles analysis, entity closes`() =
        withIncidentFixture { fx ->
            fx.routeTo(fx.entityId)

            // Manager cannot manually set EM ANÁLISE or REPORTADA
            fx.assertRejected("PD403", fx.managerId, IN_ANALYSIS)
            fx.assertRejected("PD409", fx.managerId, REPORTED)

            // Assign first technician -> TÉCNICO ATRIBUÍDO
            assertEquals(fx.authorId, fx.transition(fx.managerId, ASSIGNED, fx.technicianId))
            assertEquals(ASSIGNED, fx.state())
            assertEquals(listOf(fx.technicianId), fx.technicianIds())

            // Assign second technician from the same entity
            assertEquals(fx.authorId, fx.transition(fx.managerId, ASSIGNED, fx.colleagueId))
            assertEquals(ASSIGNED, fx.state())
            assertEquals(setOf(fx.technicianId, fx.colleagueId), fx.technicianIds().toSet())

            // Duplicate assignment of same technician while already ASSIGNED is conflict
            fx.assertRejected("PD409", fx.managerId, ASSIGNED, fx.technicianId)

            // Manager still cannot manually set REPORTADA or EM ANÁLISE
            fx.assertRejected("PD409", fx.managerId, REPORTED)
            fx.assertRejected("PD403", fx.managerId, IN_ANALYSIS)

            // Assigned technician toggles freely between ASSIGNED and IN_ANALYSIS only
            assertEquals(fx.authorId, fx.transition(fx.technicianId, IN_ANALYSIS))
            assertEquals(IN_ANALYSIS, fx.state())

            assertEquals(fx.authorId, fx.transition(fx.colleagueId, ASSIGNED))
            assertEquals(ASSIGNED, fx.state())

            assertEquals(fx.authorId, fx.transition(fx.technicianId, IN_ANALYSIS))
            assertEquals(IN_ANALYSIS, fx.state())

            // Technician can never close, revert to REPORTED, or pass technicianId
            fx.assertRejected("PD403", fx.technicianId, CLOSED)
            fx.assertRejected("PD403", fx.technicianId, REPORTED)
            fx.assertRejected("PD403", fx.technicianId, ASSIGNED, fx.colleagueId)

            // Entity manager closes; once closed, neither technician nor manager can reopen or unassign
            assertEquals(fx.authorId, fx.transition(fx.managerId, CLOSED))
            assertEquals(CLOSED, fx.state())
            fx.assertRejected("PD409", fx.technicianId, IN_ANALYSIS)
            fx.assertRejected("PD409", fx.technicianId, ASSIGNED)
            fx.assertRejected("PD409", fx.managerId, CLOSED)
            fx.assertRejected("PD409", fx.managerId, ASSIGNED, fx.technicianId)
            fx.assertRejected("PD409", fx.managerId, REPORTED)
            assertFailsWith<PSQLException> {
                fx.bd.unassignTechnician(fx.incidentId, fx.managerId, fx.technicianId)
            }.also { assertEquals("PD409", it.sqlState) }
            assertEquals(emptyList(), fx.authorNotifications())
        }

    @Test
    fun `entity manager can close directly from reported or assigned`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)

        assertEquals(fx.authorId, fx.transition(fx.managerId, CLOSED))
        assertEquals(CLOSED, fx.state())
        assertEquals(emptyList(), fx.technicianIds())
    }

    @Test
    fun `unassigning one of two technicians keeps state, unassigning the last reverts to reported`() =
        withIncidentFixture { fx ->
            fx.routeTo(fx.entityId)
            fx.transition(fx.managerId, ASSIGNED, fx.technicianId)
            fx.transition(fx.managerId, ASSIGNED, fx.colleagueId)
            fx.transition(fx.technicianId, IN_ANALYSIS)

            // Technicians and other entity managers cannot unassign
            assertFailsWith<PSQLException> {
                fx.bd.unassignTechnician(fx.incidentId, fx.technicianId, fx.colleagueId)
            }.also { assertEquals("PD403", it.sqlState) }
            assertFailsWith<PSQLException> {
                fx.bd.unassignTechnician(fx.incidentId, fx.otherManagerId, fx.colleagueId)
            }.also { assertEquals("PD403", it.sqlState) }

            // Removing one technician while another remains preserves EM ANÁLISE
            val firstRemoval = fx.bd.unassignTechnician(fx.incidentId, fx.managerId, fx.colleagueId)
            assertEquals(fx.authorId, firstRemoval.authorId)
            assertFalse(firstRemoval.revertedToReported)
            assertEquals(IN_ANALYSIS, fx.state())
            assertEquals(listOf(fx.technicianId), fx.technicianIds())

            // Removing the last remaining technician reverts state to REPORTADA
            val lastRemoval = fx.bd.unassignTechnician(fx.incidentId, fx.managerId, fx.technicianId)
            assertEquals(fx.authorId, lastRemoval.authorId)
            assertTrue(lastRemoval.revertedToReported)
            assertEquals(REPORTED, fx.state())
            assertEquals(emptyList(), fx.technicianIds())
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
    fun `state weights grow along the path of an incident`() = withIncidentFixture { fx ->
        assertEquals(
            listOf(REPORTED, ASSIGNED, IN_ANALYSIS, CLOSED),
            fx.bd.executarSelect("SELECT state FROM state ORDER BY weight") { it.getString("state") },
        )
    }

    @Test
    fun `another entity joins without moving the state back and then can respond and close`() =
        withIncidentFixture { fx ->
            fx.routeTo(fx.entityId)
            fx.routeTo(fx.otherEntityId)
            fx.transition(fx.managerId, ASSIGNED, fx.technicianId)
            fx.transition(fx.technicianId, IN_ANALYSIS)

            // Without a technician of its own the other entity can neither close nor respond.
            fx.assertRejected("PD403", fx.otherManagerId, CLOSED)
            assertEquals("PD403", assertFailsWith<PSQLException> { fx.respond(fx.otherManagerId) }.sqlState)
            fx.assertRejected("PD403", fx.otherTechnicianId, ASSIGNED)
            fx.assertRejected("PD403", fx.colleagueId, ASSIGNED)

            assertEquals(fx.authorId, fx.transition(fx.otherManagerId, ASSIGNED, fx.otherTechnicianId))
            assertEquals(IN_ANALYSIS, fx.state())
            assertEquals(setOf(fx.technicianId, fx.otherTechnicianId), fx.technicianIds().toSet())
            fx.assertRejected("PD409", fx.otherManagerId, ASSIGNED, fx.otherTechnicianId)
            fx.assertRejected("PD409", fx.otherTechnicianId, IN_ANALYSIS)

            fx.respond(fx.otherManagerId)
            assertEquals(IN_ANALYSIS, fx.state())
            fx.transition(fx.otherManagerId, CLOSED)
            assertEquals(CLOSED, fx.state())
        }

    @Test
    fun `an entity with a technician assigns more after losing its area`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        fx.transition(fx.managerId, ASSIGNED, fx.technicianId)
        fx.update("DELETE FROM area_operation WHERE entity_id = ?", fx.entityId)

        fx.transition(fx.managerId, ASSIGNED, fx.colleagueId)

        assertEquals(setOf(fx.technicianId, fx.colleagueId), fx.technicianIds().toSet())
    }

    @Test
    fun `an entity the incident is not routed to cannot join another one`() = withIncidentFixture { fx ->
        fx.routeTo(fx.entityId)
        fx.transition(fx.managerId, ASSIGNED, fx.technicianId)

        fx.assertRejected("PD403", fx.otherManagerId, ASSIGNED, fx.otherTechnicianId)
        fx.assertRejected("PD403", fx.otherManagerId, CLOSED)
        assertEquals(listOf(fx.technicianId), fx.technicianIds())
    }

    @Test
    fun `closing by one entity closes for all`() = withIncidentFixture { fx ->
        fx.takeOnByBoth()

        fx.transition(fx.managerId, CLOSED)

        fx.assertRejected("PD409", fx.otherManagerId, CLOSED)
        fx.assertRejected("PD409", fx.otherManagerId, ASSIGNED, fx.otherTechnicianId)
        fx.assertRejected("PD409", fx.otherTechnicianId, IN_ANALYSIS)
        assertEquals("PD409", assertFailsWith<PSQLException> { fx.respond(fx.otherManagerId) }.sqlState)
    }

    @Test
    fun `technician only goes back while no other entity has technicians`() = withIncidentFixture { fx ->
        fx.takeOnByBoth()
        fx.transition(fx.technicianId, IN_ANALYSIS)

        fx.assertRejected("PD409", fx.technicianId, ASSIGNED)
        fx.assertRejected("PD409", fx.otherTechnicianId, ASSIGNED)

        fx.bd.unassignTechnician(fx.incidentId, fx.otherManagerId, fx.otherTechnicianId)
        fx.transition(fx.technicianId, ASSIGNED)
        assertEquals(ASSIGNED, fx.state())
    }

    @Test
    fun `each entity removes only its technicians and the state stays while any is left`() =
        withIncidentFixture { fx ->
            fx.takeOnByBoth()
            fx.transition(fx.technicianId, IN_ANALYSIS)

            assertFailsWith<PSQLException> {
                fx.bd.unassignTechnician(fx.incidentId, fx.managerId, fx.otherTechnicianId)
            }.also { assertEquals("PD403", it.sqlState) }
            assertFailsWith<PSQLException> {
                fx.bd.unassignTechnician(fx.incidentId, fx.managerId, fx.colleagueId)
            }.also { assertEquals("PD404", it.sqlState) }

            assertFalse(fx.bd.unassignTechnician(fx.incidentId, fx.managerId, fx.technicianId).revertedToReported)
            assertEquals(IN_ANALYSIS, fx.state())
            assertEquals(listOf(fx.otherTechnicianId), fx.technicianIds())
            fx.assertRejected("PD403", fx.managerId, CLOSED)

            assertTrue(
                fx.bd.unassignTechnician(fx.incidentId, fx.otherManagerId, fx.otherTechnicianId).revertedToReported,
            )
            assertEquals(REPORTED, fx.state())
        }

    @Test
    fun `detail names the entity of each technician and marks those of the viewer`() = withIncidentFixture { fx ->
        fx.takeOnByBoth()

        val ownByViewer = listOf(fx.managerId, fx.otherManagerId, fx.authorId, null).map { viewerId ->
            assertNotNull(fx.bd.getIncidentDetail(fx.incidentId, viewerId))
                .assignedTechnicians.filter { it.isOwnEntity }.map { it.technicianId }
        }

        assertEquals(
            listOf(listOf(fx.technicianId), listOf(fx.otherTechnicianId), emptyList(), emptyList()),
            ownByViewer,
        )
        assertEquals(
            mapOf(
                fx.technicianId to "Entidade ${fx.unique}-0",
                fx.otherTechnicianId to "Entidade ${fx.unique}-1",
            ),
            fx.detail().assignedTechnicians.associate { it.technicianId to it.entityName },
        )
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
    fun `simultaneous entities all take the incident on, once per technician`() = withIncidentFixture { fx ->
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

        assertEquals(2, results.count { it.isSuccess })
        assertEquals(
            listOf("PD409", "PD409"),
            results.mapNotNull { (it.exceptionOrNull() as? PSQLException)?.sqlState },
        )
        assertEquals(listOf(fx.technicianId, fx.otherTechnicianId).sorted(), fx.technicianIds().sorted())
        assertEquals(ASSIGNED, fx.state())
    }

    private suspend fun IncidentFixture.takeOnByBoth() {
        routeTo(entityId)
        routeTo(otherEntityId)
        transition(managerId, ASSIGNED, technicianId)
        transition(otherManagerId, ASSIGNED, otherTechnicianId)
    }

    private suspend fun IncidentFixture.respond(userId: Int) =
        bd.createResponse(incidentId, userId, CreateResponseRequest("Resposta"), emptyList())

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
