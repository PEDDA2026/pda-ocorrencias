package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.setInteraction
import ocorrencias.grupo2.pda.estga.bd.validateIncident
import org.postgresql.util.PSQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IncidentVotesDatabaseTest {

    @Test
    fun `two citizens nearby validate and the detail shows both`() = withIncidentFixture { fx ->
        assertEquals(1, fx.validate(fx.newUser(Roles.CITIZEN)))
        assertEquals(2, fx.validate(fx.newUser(Roles.CITIZEN)))

        val detail = fx.detail()
        assertEquals(2, detail.validationsCount)
        assertEquals("REPORTADA", detail.state.state)
    }

    @Test
    fun `own, repeated and already invalidated incidents are conflicts`() = withIncidentFixture { fx ->
        fx.assertValidationRejected("PD409", fx.authorId)

        val citizenId = fx.newUser(Roles.CITIZEN)
        fx.validate(citizenId)
        fx.assertValidationRejected("PD409", citizenId, total = 1)

        val opponentId = fx.newUser(Roles.CITIZEN)
        fx.update("INSERT INTO invalid (incident_id, user_id) VALUES (?, ?)", fx.incidentId, opponentId)
        fx.assertValidationRejected("PD409", opponentId, total = 1)
    }

    @Test
    fun `only reported incidents can be validated`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)
        for (state in listOf("TÉCNICO ATRIBUÍDO", "EM ANÁLISE", "FECHADA")) {
            fx.setState(state)
            fx.assertValidationRejected("PD409", citizenId)
        }
    }

    @Test
    fun `the smallest radius among the categories is the limit`() = withIncidentFixture { fx ->
        val radii = fx.bd.executarSelect(
            "SELECT min(radius) AS smallest, max(radius) AS largest FROM category",
        ) { it.getInt("smallest") to it.getInt("largest") }.single()
        fx.update("DELETE FROM incident_category WHERE incident_id = ?", fx.incidentId)
        for (radius in listOf(radii.second, radii.first)) {
            fx.update(
                "INSERT INTO incident_category (incident_id, category_id) " +
                    "SELECT ?, id FROM category WHERE radius = ? ORDER BY id LIMIT 1",
                fx.incidentId,
                radius,
            )
        }
        val citizenId = fx.newUser(Roles.CITIZEN)

        fx.assertValidationRejected("PD403", citizenId, metersAway = radii.first * 1.01)
        assertEquals(1, fx.validate(citizenId, metersAway = radii.first * 0.99))
    }

    @Test
    fun `invalid coordinates are rejected`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)
        val positions = listOf(
            ValidateIncidentRequest(x = 181.0, y = 40.0),
            ValidateIncidentRequest(x = -8.0, y = -91.0),
            ValidateIncidentRequest(x = Double.NaN, y = 40.0),
            ValidateIncidentRequest(x = -8.0, y = Double.POSITIVE_INFINITY),
        )
        for (position in positions) {
            val error = assertFailsWith<PSQLException>("$position") {
                fx.bd.validateIncident(fx.incidentId, citizenId, position)
            }
            assertEquals("PD400", error.sqlState, "$position")
        }
    }

    @Test
    fun `interaction is idempotent, has no radius and works in any state`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)
        val otherCitizenId = fx.newUser(Roles.CITIZEN)
        fx.setState("FECHADA")

        assertEquals(0, fx.interact(citizenId, false))
        assertEquals(1, fx.interact(citizenId, true))
        assertEquals(1, fx.interact(citizenId, true))
        assertEquals(2, fx.interact(otherCitizenId, true))
        assertEquals(2, fx.detail().interactionsCount)
        assertEquals(1, fx.interact(citizenId, false))
        assertEquals(1, fx.interact(citizenId, false))
    }

    @Test
    fun `author cannot mark the own incident as relevant`() = withIncidentFixture { fx ->
        for (isRelevant in listOf(true, false)) fx.assertInteractionRejected("PD409", fx.authorId, isRelevant)
    }

    @Test
    fun `only citizens give an opinion`() = withIncidentFixture { fx ->
        for (userId in listOf(fx.technicianId, fx.managerId, fx.platformManagerId)) {
            fx.assertValidationRejected("PD403", userId)
            fx.assertInteractionRejected("PD403", userId, isRelevant = true)
        }
    }

    @Test
    fun `hidden and unknown incidents are not found`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)
        fx.hideIncident()

        for (incidentId in listOf(fx.incidentId, Int.MAX_VALUE)) {
            fx.assertValidationRejected("PD404", citizenId, incidentId = incidentId)
            for (isRelevant in listOf(true, false)) {
                fx.assertInteractionRejected("PD404", citizenId, isRelevant, incidentId)
            }
        }
    }

    @Test
    fun `simultaneous validations of the same citizen count once`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)

        val results = coroutineScope {
            List(4) { async(Dispatchers.IO) { runCatching { fx.validate(citizenId) } } }.awaitAll()
        }

        assertEquals(1, results.count { it.isSuccess })
        assertEquals(
            List(3) { "PD409" },
            results.mapNotNull { (it.exceptionOrNull() as? PSQLException)?.sqlState },
        )
        assertEquals(1, fx.detail().validationsCount)
    }

    /** Moves the person north of the incident. */
    private suspend fun IncidentFixture.validate(
        userId: Int,
        metersAway: Double = 0.0,
        incidentId: Int = this.incidentId,
    ): Int {
        val incident = detail()
        val position = ValidateIncidentRequest(x = incident.x, y = incident.y + metersAway / METERS_PER_DEGREE)
        return bd.validateIncident(incidentId, userId, position)
    }

    private suspend fun IncidentFixture.interact(
        userId: Int,
        isRelevant: Boolean,
        incidentId: Int = this.incidentId,
    ): Int = bd.setInteraction(incidentId, userId, isRelevant)

    private suspend fun IncidentFixture.assertValidationRejected(
        sqlState: String,
        userId: Int,
        metersAway: Double = 0.0,
        incidentId: Int = this.incidentId,
        total: Int = 0,
    ) {
        val error = assertFailsWith<PSQLException>("userId=$userId") { validate(userId, metersAway, incidentId) }
        assertEquals(sqlState, error.sqlState, "userId=$userId")
        assertEquals(total, detail().validationsCount)
    }

    private suspend fun IncidentFixture.assertInteractionRejected(
        sqlState: String,
        userId: Int,
        isRelevant: Boolean,
        incidentId: Int = this.incidentId,
    ) {
        val error = assertFailsWith<PSQLException>("userId=$userId") { interact(userId, isRelevant, incidentId) }
        assertEquals(sqlState, error.sqlState, "userId=$userId")
        assertEquals(0, detail().interactionsCount)
    }

    private companion object {
        const val METERS_PER_DEGREE = 111_194.93
    }
}
