package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import org.junit.Assume.assumeTrue
import java.util.UUID
import kotlin.test.assertNotNull

/** An incident reported by [authorId], two entities and their accounts, all removed at the end of the test. */
internal class IncidentFixture(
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
    val entityId: Int,
    val otherEntityId: Int,
    private val insertUser: suspend (String, Int?) -> Int,
    private val insertIncident: suspend () -> Int,
) {
    data class Notification(
        val type: String,
        val message: String,
        val incidentId: Int,
        val isRead: Boolean,
    )

    suspend fun newUser(role: String, entityId: Int? = null): Int = insertUser(role, entityId)

    suspend fun newIncident(): Int = insertIncident()

    fun update(sql: String, vararg params: Any?) = execUpdate(bd, sql, *params)

    fun photo(number: Int) = "photo-$unique-$number.jpg"

    fun assign(userId: Int) = assignTechnician(bd, incidentId, userId)

    fun setState(state: String) = execUpdate(
        bd,
        "UPDATE incident SET state_id = (SELECT id FROM state WHERE state = ?) WHERE id = ?",
        state,
        incidentId,
    )

    fun hideIncident() = execUpdate(bd, "UPDATE incident SET is_hidden = true WHERE id = ?", incidentId)

    suspend fun detail() = assertNotNull(bd.getIncidentDetail(incidentId, authorId))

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
}

internal fun withIncidentFixture(block: suspend (IncidentFixture) -> Unit) {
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
                ).id

                // Assigned first, so a rule that ignores the incident picks the wrong entity.
                assignTechnician(bd, createIncident(), otherTechnicianId)
                val incidentId = createIncident()
                block(
                    IncidentFixture(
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
                        entityId = entityId,
                        otherEntityId = otherEntityId,
                        insertUser = ::insertUser,
                        insertIncident = ::createIncident,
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
