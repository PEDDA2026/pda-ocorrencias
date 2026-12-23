package ocorrencias.grupo2.pda.estga.incidents

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.FalseReportThreshold
import ocorrencias.grupo2.pda.estga.api.InvalidationsCountDto
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.invalidateIncident
import ocorrencias.grupo2.pda.estga.bd.setInteraction
import ocorrencias.grupo2.pda.estga.bd.validateIncident
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.postgresql.util.PSQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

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
    fun `incident detail reports per-user valid, invalid and interaction flags from database`() = withIncidentFixture { fx ->
        val validator = fx.newUser(Roles.CITIZEN)
        val invalidator = fx.newUser(Roles.CITIZEN)

        fx.validate(validator)
        fx.interact(validator, true)
        fx.invalidate(invalidator)

        val validatorView = assertNotNull(fx.bd.getIncidentDetail(fx.incidentId, validator))
        assertTrue(validatorView.userValidated)
        assertFalse(validatorView.userInvalidated)
        assertTrue(validatorView.userInteracted)

        val invalidatorView = assertNotNull(fx.bd.getIncidentDetail(fx.incidentId, invalidator))
        assertFalse(invalidatorView.userValidated)
        assertTrue(invalidatorView.userInvalidated)
        assertFalse(invalidatorView.userInteracted)

        val visitorView = assertNotNull(fx.bd.getIncidentDetail(fx.incidentId, null))
        assertFalse(visitorView.userValidated)
        assertFalse(visitorView.userInvalidated)
        assertFalse(visitorView.userInteracted)
    }

    @Test
    fun `two citizens nearby invalidate and the detail shows both without changing state`() = withIncidentFixture { fx ->
        assertEquals(1, fx.invalidate(fx.newUser(Roles.CITIZEN)))
        assertEquals(2, fx.invalidate(fx.newUser(Roles.CITIZEN)))

        val detail = fx.detail()
        assertEquals(2, detail.invalidationsCount)
        assertEquals("REPORTADA", detail.state.state)
        assertFalse(detail.isHidden)
    }

    @Test
    fun `own, repeated and already invalidated incidents are conflicts`() = withIncidentFixture { fx ->
        fx.assertValidationRejected("PD409", fx.authorId)

        val citizenId = fx.newUser(Roles.CITIZEN)
        fx.validate(citizenId)
        fx.assertValidationRejected("PD409", citizenId, total = 1)

        val opponentId = fx.newUser(Roles.CITIZEN)
        fx.invalidate(opponentId)
        fx.assertValidationRejected("PD409", opponentId, total = 1)
    }

    @Test
    fun `own, repeated and already validated incidents cannot be invalidated`() = withIncidentFixture { fx ->
        fx.assertInvalidationRejected("PD409", fx.authorId)

        val citizenId = fx.newUser(Roles.CITIZEN)
        fx.invalidate(citizenId)
        fx.assertInvalidationRejected("PD409", citizenId, total = 1)

        val validatorId = fx.newUser(Roles.CITIZEN)
        fx.validate(validatorId)
        fx.assertInvalidationRejected("PD409", validatorId, total = 1)
    }

    @Test
    fun `only reported incidents can be validated or invalidated`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)
        for (state in listOf("TÉCNICO ATRIBUÍDO", "EM ANÁLISE", "FECHADA")) {
            fx.setState(state)
            fx.assertValidationRejected("PD409", citizenId)
            fx.assertInvalidationRejected("PD409", citizenId)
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
        val validatorId = fx.newUser(Roles.CITIZEN)
        val invalidatorId = fx.newUser(Roles.CITIZEN)

        fx.assertValidationRejected("PD403", validatorId, metersAway = radii.first * 1.01)
        assertEquals(1, fx.validate(validatorId, metersAway = radii.first * 0.99))

        fx.assertInvalidationRejected("PD403", invalidatorId, metersAway = radii.first * 1.01)
        assertEquals(1, fx.invalidate(invalidatorId, metersAway = radii.first * 0.99))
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
            val valError = assertFailsWith<PSQLException>("validate $position") {
                fx.bd.validateIncident(fx.incidentId, citizenId, position)
            }
            assertEquals("PD400", valError.sqlState, "validate $position")

            val invError = assertFailsWith<PSQLException>("invalidate $position") {
                fx.bd.invalidateIncident(fx.incidentId, citizenId, position)
            }
            assertEquals("PD400", invError.sqlState, "invalidate $position")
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
            fx.assertInvalidationRejected("PD403", userId)
            fx.assertInteractionRejected("PD403", userId, isRelevant = true)
        }
    }

    @Test
    fun `hidden and unknown incidents are not found`() = withIncidentFixture { fx ->
        val citizenId = fx.newUser(Roles.CITIZEN)
        fx.hideIncident()

        for (incidentId in listOf(fx.incidentId, Int.MAX_VALUE)) {
            fx.assertValidationRejected("PD404", citizenId, incidentId = incidentId)
            fx.assertInvalidationRejected("PD404", citizenId, incidentId = incidentId)
            for (isRelevant in listOf(true, false)) {
                fx.assertInteractionRejected("PD404", citizenId, isRelevant, incidentId)
            }
        }
    }

    @Test
    fun `simultaneous votes of the same citizen count once`() = withIncidentFixture { fx ->
        val validatorId = fx.newUser(Roles.CITIZEN)
        val validationResults = coroutineScope {
            List(4) { async(Dispatchers.IO) { runCatching { fx.validate(validatorId) } } }.awaitAll()
        }
        assertEquals(1, validationResults.count { it.isSuccess })
        assertEquals(
            List(3) { "PD409" },
            validationResults.mapNotNull { (it.exceptionOrNull() as? PSQLException)?.sqlState },
        )
        assertEquals(1, fx.detail().validationsCount)

        val invalidatorId = fx.newUser(Roles.CITIZEN)
        val invalidationResults = coroutineScope {
            List(4) { async(Dispatchers.IO) { runCatching { fx.invalidate(invalidatorId) } } }.awaitAll()
        }
        assertEquals(1, invalidationResults.count { it.isSuccess })
        assertEquals(
            List(3) { "PD409" },
            invalidationResults.mapNotNull { (it.exceptionOrNull() as? PSQLException)?.sqlState },
        )
        assertEquals(1, fx.detail().invalidationsCount)

        val mixedCitizenId = fx.newUser(Roles.CITIZEN)
        val mixedResults = coroutineScope {
            listOf(
                async(Dispatchers.IO) { runCatching { fx.validate(mixedCitizenId) } },
                async(Dispatchers.IO) { runCatching { fx.invalidate(mixedCitizenId) } },
            ).awaitAll()
        }
        assertEquals(1, mixedResults.count { it.isSuccess })
        assertEquals(
            listOf("PD409"),
            mixedResults.mapNotNull { (it.exceptionOrNull() as? PSQLException)?.sqlState },
        )
    }

    @Test
    fun `crossing the false report threshold flags the incident for management without changing state`() =
        withIncidentFixture { fx ->
            val jwtService = JwtService(
                secret = "integration-secret-invalidations",
                issuer = "incidents-api",
                audience = "incidents-app",
            )
            val incident = fx.detail()
            val nearBody = Json.encodeToString(ValidateIncidentRequest(x = incident.x, y = incident.y))
            val farBody = Json.encodeToString(ValidateIncidentRequest(x = incident.x, y = incident.y + 1.0))

            val citizen1 = fx.newUser(Roles.CITIZEN)
            val citizen2 = fx.newUser(Roles.CITIZEN)
            val citizen3 = fx.newUser(Roles.CITIZEN)

            testApplication {
                application {
                    module(
                        bd = fx.bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(fx.bd),
                        falseReportThreshold = FalseReportThreshold.DEFAULT,
                    )
                }

                assertEquals(
                    HttpStatusCode.Conflict,
                    client.post("/incidents/${fx.incidentId}/invalidations") {
                        bearerAuth(jwtService.generateToken(fx.authorId))
                        contentType(ContentType.Application.Json)
                        setBody(nearBody)
                    }.status,
                )
                assertEquals(
                    HttpStatusCode.Forbidden,
                    client.post("/incidents/${fx.incidentId}/invalidations") {
                        bearerAuth(jwtService.generateToken(citizen1))
                        contentType(ContentType.Application.Json)
                        setBody(farBody)
                    }.status,
                )

                repeat(8) { fx.validate(fx.newUser(Roles.CITIZEN)) }

                val firstInv = client.post("/incidents/${fx.incidentId}/invalidations") {
                    bearerAuth(jwtService.generateToken(citizen1))
                    contentType(ContentType.Application.Json)
                    setBody(nearBody)
                }
                assertEquals(HttpStatusCode.Created, firstInv.status)
                assertEquals(
                    InvalidationsCountDto(1),
                    Json.decodeFromString<InvalidationsCountDto>(firstInv.bodyAsText()),
                )

                assertEquals(
                    HttpStatusCode.Conflict,
                    client.post("/incidents/${fx.incidentId}/invalidations") {
                        bearerAuth(jwtService.generateToken(citizen1))
                        contentType(ContentType.Application.Json)
                        setBody(nearBody)
                    }.status,
                )
                assertEquals(
                    HttpStatusCode.Conflict,
                    client.post("/incidents/${fx.incidentId}/validations") {
                        bearerAuth(jwtService.generateToken(citizen1))
                        contentType(ContentType.Application.Json)
                        setBody(nearBody)
                    }.status,
                )

                val atNineVotes = client.get("/management/incidents?q=${fx.unique}&flagged=true") {
                    bearerAuth(jwtService.generateToken(fx.platformManagerId))
                }
                assertEquals(HttpStatusCode.OK, atNineVotes.status)
                assertEquals(0L, Json.decodeFromString<Page<ManagedIncidentDto>>(atNineVotes.bodyAsText()).total)

                fx.validate(fx.newUser(Roles.CITIZEN))
                val atTenPercent = client.get("/management/incidents?q=${fx.unique}&flagged=true") {
                    bearerAuth(jwtService.generateToken(fx.platformManagerId))
                }
                assertEquals(HttpStatusCode.OK, atTenPercent.status)
                assertEquals(0L, Json.decodeFromString<Page<ManagedIncidentDto>>(atTenPercent.bodyAsText()).total)

                val secondInv = client.post("/incidents/${fx.incidentId}/invalidations") {
                    bearerAuth(jwtService.generateToken(citizen2))
                    contentType(ContentType.Application.Json)
                    setBody(nearBody)
                }
                assertEquals(HttpStatusCode.Created, secondInv.status)
                assertEquals(
                    InvalidationsCountDto(2),
                    Json.decodeFromString<InvalidationsCountDto>(secondInv.bodyAsText()),
                )
                val belowTwentyPercent = client.get("/management/incidents?q=${fx.unique}&flagged=true") {
                    bearerAuth(jwtService.generateToken(fx.platformManagerId))
                }
                assertEquals(HttpStatusCode.OK, belowTwentyPercent.status)
                assertEquals(0L, Json.decodeFromString<Page<ManagedIncidentDto>>(belowTwentyPercent.bodyAsText()).total)

                val thirdInv = client.post("/incidents/${fx.incidentId}/invalidations") {
                    bearerAuth(jwtService.generateToken(citizen3))
                    contentType(ContentType.Application.Json)
                    setBody(nearBody)
                }
                assertEquals(HttpStatusCode.Created, thirdInv.status)
                assertEquals(
                    InvalidationsCountDto(3),
                    Json.decodeFromString<InvalidationsCountDto>(thirdInv.bodyAsText()),
                )

                val afterThreshold = client.get("/management/incidents?q=${fx.unique}&flagged=true") {
                    bearerAuth(jwtService.generateToken(fx.platformManagerId))
                }
                assertEquals(HttpStatusCode.OK, afterThreshold.status)
                val flaggedPage = Json.decodeFromString<Page<ManagedIncidentDto>>(afterThreshold.bodyAsText())
                val flagged = flaggedPage.items.single()
                assertEquals(fx.incidentId, flagged.incident.id)
                assertEquals(3, flagged.invalidationsCount)
                assertTrue(flagged.isPossibleFalseReport)
                assertEquals("REPORTADA", flagged.incident.state.state)
                assertFalse(flagged.incident.isHidden)

                fx.hideIncident()
                val citizen4 = fx.newUser(Roles.CITIZEN)
                assertEquals(
                    HttpStatusCode.NotFound,
                    client.post("/incidents/${fx.incidentId}/invalidations") {
                        bearerAuth(jwtService.generateToken(citizen4))
                        contentType(ContentType.Application.Json)
                        setBody(nearBody)
                    }.status,
                )
            }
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

    /** Moves the person north of the incident. */
    private suspend fun IncidentFixture.invalidate(
        userId: Int,
        metersAway: Double = 0.0,
        incidentId: Int = this.incidentId,
    ): Int {
        val incident = detail()
        val position = ValidateIncidentRequest(x = incident.x, y = incident.y + metersAway / METERS_PER_DEGREE)
        return bd.invalidateIncident(incidentId, userId, position)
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

    private suspend fun IncidentFixture.assertInvalidationRejected(
        sqlState: String,
        userId: Int,
        metersAway: Double = 0.0,
        incidentId: Int = this.incidentId,
        total: Int = 0,
    ) {
        val error = assertFailsWith<PSQLException>("userId=$userId") { invalidate(userId, metersAway, incidentId) }
        assertEquals(sqlState, error.sqlState, "userId=$userId")
        assertEquals(total, detail().invalidationsCount)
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
