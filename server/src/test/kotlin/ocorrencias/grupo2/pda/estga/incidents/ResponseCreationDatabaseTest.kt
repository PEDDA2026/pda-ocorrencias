package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.CreatedResponse
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.bd.createResponse
import ocorrencias.grupo2.pda.estga.bd.deleteAccount
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.photoVisible
import ocorrencias.grupo2.pda.estga.photos.PhotoOperationRolledBackException
import ocorrencias.grupo2.pda.estga.repositories.DatabaseResponseCreator
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull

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
    fun `manager of the responsible entity can respond`() = withFixture { fx ->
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
        val expected = Notification(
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
    fun `first assigned technician defines the responsible entity`() = withFixture { fx ->
        // The second one has the lower user id, so ordering by user would fail the test.
        fx.assign(fx.technicianId)
        fx.assign(fx.otherTechnicianId)

        fx.assertRejected("PD403", fx.otherManagerId)
        val responderIds = listOf(fx.managerId, fx.technicianId, fx.otherTechnicianId)
        for (userId in responderIds) fx.respond(userId)

        assertEquals(responderIds, fx.detail().responses.map { it.userId })
    }

    @Test
    fun `deleted technician cannot respond but the entity stays responsible`() = withFixture { fx ->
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

    private data class Notification(
        val type: String,
        val message: String,
        val incidentId: Int,
        val isRead: Boolean,
    )

    private inner class Fixture(
        val bd: BaseDados,
        val unique: String,
        val incidentId: Int,
        val authorId: Int,
        val technicianId: Int,
        val colleagueId: Int,
        val managerId: Int,
        val otherTechnicianId: Int,
        val otherManagerId: Int,
        val platformManagerId: Int,
    ) {
        fun photo(number: Int) = "photo-$unique-$number.jpg"

        fun assign(userId: Int) = assignTechnician(bd, incidentId, userId)

        fun setState(state: String) = execUpdate(
            bd,
            "UPDATE incident SET state_id = (SELECT id FROM state WHERE state = ?) WHERE id = ?",
            state,
            incidentId,
        )

        fun hideIncident() = execUpdate(bd, "UPDATE incident SET is_hidden = true WHERE id = ?", incidentId)

        suspend fun respond(
            userId: Int,
            description: String = "Resposta",
            photos: List<String> = emptyList(),
            incidentId: Int = this.incidentId,
        ): CreatedResponse = bd.createResponse(incidentId, userId, CreateResponseRequest(description), photos)

        suspend fun detail() = assertNotNull(bd.getIncidentDetail(incidentId))

        suspend fun responseIds(): List<Int> =
            bd.executarSelect("SELECT id FROM response WHERE incident_id = ? ORDER BY id", incidentId) { it.getInt("id") }

        suspend fun storedPhotos(): List<String> =
            bd.executarSelect("SELECT foto FROM response_foto WHERE foto LIKE ?", "photo-$unique-%") { it.getString("foto") }

        suspend fun authorNotifications(): List<Notification> = bd.executarSelect(
            "SELECT type, message, incident_id, is_read FROM notification WHERE user_id = ? ORDER BY id",
            authorId,
        ) { rs ->
            Notification(
                type = rs.getString("type"),
                message = rs.getString("message"),
                incidentId = rs.getInt("incident_id"),
                isRead = rs.getBoolean("is_read"),
            )
        }

        suspend fun assertRejected(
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

    private fun withFixture(block: suspend (Fixture) -> Unit) {
        val baseConfig = runCatching { DbConfig.load() }.getOrNull()
        assumeTrue("Ficheiro .env não encontrado — a ignorar testes de integração à BD.", baseConfig != null)

        val testConfig = baseConfig!!.copy(schema = "teste")
        val reachable = runCatching {
            testConfig.openConnection().use { conn ->
                conn.createStatement().use { it.execute("CREATE SCHEMA IF NOT EXISTS teste") }
            }
            true
        }.getOrElse { false }
        assumeTrue("BD inacessível — a ignorar testes de integração.", reachable)

        BaseDados.ligar(testConfig, maximoLigacoes = 4).use { bd ->
            runBlocking {
                Migracoes.migrar(bd)
                val categoryId = bd.executarSelect("SELECT id FROM category ORDER BY id LIMIT 1") { it.getInt("id") }
                    .firstOrNull()
                assumeTrue("É necessária pelo menos 1 categoria para o teste.", categoryId != null)

                val unique = UUID.randomUUID().toString().take(8)
                val entityIds = mutableListOf<Int>()
                val userIds = mutableListOf<Int>()

                suspend fun insertEntity(): Int = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade $unique-${entityIds.size}",
                ) { it.getInt("id") }.single().also(entityIds::add)

                suspend fun insertUser(role: String, entityId: Int? = null): Int = bd.executarSelect(
                    "INSERT INTO users (name, email, password, entity_id, role_id) " +
                        "VALUES (?, ?, 'h', ?, (SELECT id FROM roles WHERE role = ?)) RETURNING id",
                    "Resposta $unique",
                    "resposta-$unique-${userIds.size}@pda.pt",
                    entityId,
                    role,
                ) { it.getInt("id") }.single().also(userIds::add)

                try {
                    val entityId = insertEntity()
                    val otherEntityId = insertEntity()
                    val authorId = insertUser(Roles.CITIZEN)
                    val otherTechnicianId = insertUser(Roles.TECHNICIAN, otherEntityId)

                    suspend fun createIncident(): Int = bd.createIncident(
                        userId = authorId,
                        request = CreateIncidentRequest(
                            title = "Ocorrência $unique",
                            x = -8.6575,
                            y = 40.6305,
                            categoryIds = listOf(categoryId!!),
                        ),
                        freguesiaId = null,
                        photos = emptyList(),
                    )

                    // Assigned first, so a rule that ignores the incident picks the wrong entity.
                    assignTechnician(bd, createIncident(), otherTechnicianId)
                    val incidentId = createIncident()
                    block(
                        Fixture(
                            bd = bd,
                            unique = unique,
                            incidentId = incidentId,
                            authorId = authorId,
                            technicianId = insertUser(Roles.TECHNICIAN, entityId),
                            colleagueId = insertUser(Roles.TECHNICIAN, entityId),
                            managerId = insertUser(Roles.ENTITY_MANAGER, entityId),
                            otherTechnicianId = otherTechnicianId,
                            otherManagerId = insertUser(Roles.ENTITY_MANAGER, otherEntityId),
                            platformManagerId = insertUser(Roles.PLATFORM_MANAGER),
                        ),
                    )
                } finally {
                    userIds.forEach { execUpdate(bd, "DELETE FROM incident WHERE reporter_user_id = ?", it) }
                    userIds.forEach { execUpdate(bd, "DELETE FROM users WHERE id = ?", it) }
                    entityIds.forEach { execUpdate(bd, "DELETE FROM entity WHERE id = ?", it) }
                }
            }
        }
    }

    private fun assignTechnician(bd: BaseDados, incidentId: Int, userId: Int) = execUpdate(
        bd,
        "INSERT INTO assignedTechnician (incident_id, assigned_technician_id) VALUES (?, ?)",
        incidentId,
        userId,
    )

    private fun execUpdate(bd: BaseDados, sql: String, vararg params: Any?) {
        bd.dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                params.forEachIndexed { index, value -> stmt.setObject(index + 1, value) }
                stmt.executeUpdate()
            }
        }
    }
}
