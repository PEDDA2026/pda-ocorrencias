package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.bd.CreatedResponse
import ocorrencias.grupo2.pda.estga.bd.createResponse
import ocorrencias.grupo2.pda.estga.bd.deleteAccount
import ocorrencias.grupo2.pda.estga.bd.photoVisible
import ocorrencias.grupo2.pda.estga.photos.PhotoOperationRolledBackException
import ocorrencias.grupo2.pda.estga.repositories.DatabaseResponseCreator
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ResponseCreationDatabaseTest {

    @Test
    fun `assigned technician response is stored trimmed and reports the incident author`() = withFixture { fx ->
        fx.assign(fx.technicianId)

        val created = fx.respond(fx.technicianId, "  Equipa a caminho  ")

        assertEquals(fx.authorId, created.incidentAuthorId)
        val response = fx.detail().responses.single()
        assertEquals(created.id, response.id)
        assertEquals("Equipa a caminho", response.description)
        assertEquals(fx.technicianId, response.userId)
        assertEquals(emptyList(), response.photos)
    }

    @Test
    fun `manager of an entity with an assigned technician can respond`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val photos = listOf(fx.photo(2), fx.photo(1))

        val created = fx.respond(fx.managerId, photos = photos)

        assertEquals(fx.authorId, created.incidentAuthorId)
        val response = fx.detail().responses.single()
        assertEquals(fx.managerId, response.userId)
        assertEquals(photos, response.photos)
        assertEquals(1, fx.authorNotifications().size)
    }

    @Test
    fun `each response notifies the author and none changes the incident state`() = withFixture { fx ->
        fx.assign(fx.technicianId)

        val ids = listOf("REPORTADA", "TÉCNICO ATRIBUÍDO", "EM ANÁLISE").map { state ->
            fx.setState(state)
            val id = fx.respond(fx.technicianId).id
            assertEquals(state, fx.detail().state.state)
            id
        }

        assertEquals(ids, fx.detail().responses.map { it.id })
        val expected = IncidentFixture.Notification(
            type = "INCIDENT_RESPONSE",
            message = "A sua ocorrência recebeu uma resposta.",
            incidentId = fx.incidentId,
            isRead = false,
        )
        assertEquals(List(3) { expected }, fx.authorNotifications())
    }

    @Test
    fun `accounts without responsibility for the incident are rejected`() = withFixture { fx ->
        fx.assign(fx.technicianId)

        val outsiderIds =
            listOf(fx.colleagueId, fx.otherTechnicianId, fx.otherManagerId, fx.authorId, fx.platformManagerId)
        for (userId in outsiderIds) fx.assertRejected("PD403", userId)
    }

    @Test
    fun `incident nobody took on is rejected`() = withFixture { fx ->
        fx.assertRejected("PD409", fx.managerId)
        fx.assertRejected("PD403", fx.technicianId)
        fx.assertRejected("PD403", fx.authorId)
    }

    @Test
    fun `closed incident is a conflict only for those who could respond`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        fx.setState("FECHADA")

        fx.assertRejected("PD409", fx.technicianId)
        fx.assertRejected("PD409", fx.managerId)
        fx.assertRejected("PD403", fx.colleagueId)
        fx.assertRejected("PD403", fx.otherManagerId)
    }

    @Test
    fun `hidden and unknown incidents are not found`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        fx.hideIncident()

        fx.assertRejected("PD404", fx.technicianId)
        fx.assertRejected("PD404", fx.managerId)
        fx.assertRejected("PD404", fx.technicianId, incidentId = Int.MAX_VALUE)
    }

    @Test
    fun `blank text and seven photos are rejected`() = withFixture { fx ->
        fx.assign(fx.technicianId)

        fx.assertRejected("PD400", fx.technicianId, description = "")
        fx.assertRejected("PD400", fx.technicianId, description = " \n\t ")
        fx.assertRejected("PD400", fx.technicianId, photos = (1..7).map { fx.photo(it) })
    }

    @Test
    fun `every entity with an assigned technician can respond`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        fx.assertRejected("PD403", fx.otherManagerId)

        fx.assign(fx.otherTechnicianId)
        val responderIds = listOf(fx.managerId, fx.otherManagerId, fx.technicianId, fx.otherTechnicianId)
        for (userId in responderIds) fx.respond(userId)

        val responses = fx.detail().responses
        assertEquals(responderIds, responses.map { it.userId })
        val entityName = fx.entityName(fx.entityId)
        val otherEntityName = fx.entityName(fx.otherEntityId)
        assertEquals(
            listOf(entityName, otherEntityName, entityName, otherEntityName),
            responses.map { it.entityName },
        )
    }

    @Test
    fun `response keeps its entity after the technician deletes the account`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val created = fx.respond(fx.technicianId)

        fx.bd.deleteAccount(fx.technicianId)

        val response = fx.detail().responses.single()
        assertEquals(created.id, response.id)
        assertEquals("Utilizador apagado", response.userName)
        assertEquals(fx.entityName(fx.entityId), response.entityName)
    }

    @Test
    fun `deleted technician cannot respond but the entity still can`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        fx.bd.deleteAccount(fx.technicianId)

        fx.assertRejected("PD404", fx.technicianId)
        fx.respond(fx.managerId)

        assertEquals(fx.managerId, fx.detail().responses.single().userId)
    }

    @Test
    fun `deleted author still gets the response but no notification`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        fx.bd.deleteAccount(fx.authorId)

        val created = fx.respond(fx.technicianId)

        assertEquals(fx.authorId, created.incidentAuthorId)
        assertEquals(listOf(created.id), fx.responseIds())
        assertEquals(emptyList(), fx.authorNotifications())
    }

    @Test
    fun `six photos keep the order they were sent in`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        // Not alphabetical, so sorting by name would fail the test.
        val photos = listOf(4, 1, 6, 3, 5, 2).map { fx.photo(it) }

        fx.respond(fx.technicianId, photos = photos)

        assertEquals(photos, fx.detail().responses.single().photos)
    }

    @Test
    fun `failure after the response insert leaves nothing behind`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val usedPhoto = fx.photo(1)
        val existing = fx.respond(fx.technicianId, photos = listOf(usedPhoto))
        val photos = listOf(fx.photo(2), usedPhoto)

        val reported = assertFailsWith<PhotoOperationRolledBackException> {
            DatabaseResponseCreator(fx.bd)
                .create(fx.incidentId, fx.technicianId, CreateResponseRequest("Resposta"), photos)
        }

        assertEquals("23505", assertIs<PSQLException>(reported.cause).sqlState)
        assertEquals(listOf(existing.id), fx.responseIds())
        assertEquals(listOf(usedPhoto), fx.storedPhotos())
        assertEquals(1, fx.authorNotifications().size)
    }

    @Test
    fun `response photo is public until the incident is hidden`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val photo = fx.photo(1)
        fx.respond(fx.technicianId, photos = listOf(photo))

        assertEquals(true, fx.bd.photoVisible(photo, userId = null))

        fx.hideIncident()
        assertEquals(false, fx.bd.photoVisible(photo, userId = null))
        assertEquals(false, fx.bd.photoVisible(photo, fx.technicianId))
        assertEquals(true, fx.bd.photoVisible(photo, fx.authorId))
    }

    @Test
    fun `repeated response returns the same id and notifies once`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val clientId = UUID.randomUUID().toString()
        val first = fx.respond(fx.technicianId, photos = listOf(fx.photo(1)), clientId = clientId)

        // Closed in the meantime: the submission had already been accepted.
        fx.setState("FECHADA")
        val second = fx.respond(fx.technicianId, photos = listOf(fx.photo(2)), clientId = clientId)

        assertEquals(CreatedResponse(first.id, fx.authorId), first)
        assertEquals(CreatedResponse(first.id, fx.authorId, isRepeated = true), second)
        assertEquals(listOf(first.id), fx.responseIds())
        assertEquals(listOf(fx.photo(1)), fx.storedPhotos())
        assertEquals(1, fx.authorNotifications().size)

        assertEquals("PD403", assertFailsWith<PSQLException> { fx.respond(fx.colleagueId, clientId = clientId) }.sqlState)
        assertEquals("PD409", assertFailsWith<PSQLException> { fx.respond(fx.technicianId) }.sqlState)
    }

    @Test
    fun `simultaneous responses with the same id create one`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val clientId = UUID.randomUUID().toString()

        val created = coroutineScope {
            (1..8).map { async { fx.respond(fx.technicianId, photos = listOf(fx.photo(it)), clientId = clientId) } }
                .awaitAll()
        }

        assertEquals(1, created.count { !it.isRepeated })
        assertEquals(created.map { it.id }.distinct(), fx.responseIds())
        assertEquals(1, fx.storedPhotos().size)
        assertEquals(1, fx.authorNotifications().size)
    }

    @Test
    fun `response id used on another incident is a conflict`() = withFixture { fx ->
        fx.assign(fx.technicianId)
        val clientId = UUID.randomUUID().toString()
        val first = fx.respond(fx.technicianId, clientId = clientId)
        val otherIncidentId = fx.newIncident()
        fx.update(
            "INSERT INTO assignedTechnician (incident_id, assigned_technician_id) VALUES (?, ?)",
            otherIncidentId,
            fx.technicianId,
        )

        val error = assertFailsWith<PSQLException> {
            fx.respond(fx.technicianId, incidentId = otherIncidentId, clientId = clientId)
        }

        assertEquals("PD409", error.sqlState)
        assertEquals(listOf(first.id), fx.responseIds())
    }

    private fun withFixture(block: suspend (IncidentFixture) -> Unit) = withIncidentFixture(block)

    private suspend fun IncidentFixture.respond(
        userId: Int,
        description: String = "Resposta",
        photos: List<String> = emptyList(),
        incidentId: Int = this.incidentId,
        clientId: String? = null,
    ): CreatedResponse = bd.createResponse(incidentId, userId, CreateResponseRequest(description, clientId), photos)

    private suspend fun IncidentFixture.responseIds(): List<Int> =
        bd.executarSelect("SELECT id FROM response WHERE incident_id = ? ORDER BY id", incidentId) { it.getInt("id") }

    private suspend fun IncidentFixture.entityName(id: Int): String =
        bd.executarSelect("SELECT name FROM entity WHERE id = ?", id) { it.getString("name") }.single()

    private suspend fun IncidentFixture.storedPhotos(): List<String> =
        bd.executarSelect("SELECT foto FROM response_foto WHERE foto LIKE ?", "photo-$unique-%") { it.getString("foto") }

    private suspend fun IncidentFixture.assertRejected(
        sqlState: String,
        userId: Int,
        description: String = "Resposta",
        photos: List<String> = emptyList(),
        incidentId: Int = this.incidentId,
    ) {
        val error = assertFailsWith<PSQLException>("userId=$userId") {
            respond(userId, description, photos, incidentId)
        }
        assertEquals(sqlState, error.sqlState, "userId=$userId")
        assertEquals(emptyList(), responseIds())
        assertEquals(emptyList(), authorNotifications())
    }
}
