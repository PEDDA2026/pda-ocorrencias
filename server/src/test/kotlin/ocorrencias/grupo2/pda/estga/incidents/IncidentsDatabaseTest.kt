package ocorrencias.grupo2.pda.estga.incidents

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.junit.Assume.assumeTrue
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IncidentsDatabaseTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-incidents-db",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    @Test
    fun `incidents feed returns visible incidents in descending order and excludes hidden ones`() = withTestDb { bd ->
        Migracoes.migrar(bd)

        val unique = UUID.randomUUID().toString().take(8)
        val email = "feed-test-$unique@pda.pt"
        val olderTitle = "Ocorrência antiga $unique"
        val newerTitle = "Ocorrência recente $unique"
        val hiddenTitle = "Ocorrência oculta $unique"

        val userId = bd.executarSelect(
            """
            INSERT INTO users (name, email, password, role_id)
            VALUES (?, ?, 'hash-placeholder', (SELECT id FROM roles WHERE role = 'CIDADAO'))
            RETURNING id
            """.trimIndent(),
            "Teste Feed $unique",
            email,
        ) { rs -> rs.getInt("id") }.single()

        val stateId = bd.executarSelect(
            "SELECT id FROM state WHERE state = 'REPORTADA' LIMIT 1"
        ) { rs -> rs.getInt("id") }.single()

        val category = bd.executarSelect(
            "SELECT id, category FROM category ORDER BY id LIMIT 1"
        ) { rs -> rs.getInt("id") to rs.getString("category") }.single()

        val freguesiaId = bd.executarSelect(
            "SELECT id FROM freguesia ORDER BY id LIMIT 1"
        ) { rs -> rs.getString("id") }.single()

        val createdIncidentIds = mutableListOf<Int>()
        try {
            val olderId = bd.executarSelect(
                """
                INSERT INTO incident (title, description, x, y, date, state_id, reporter_user_id, freguesia_id, is_hidden)
                VALUES (?, 'Desc antiga', -8.6594, 40.6332, now() - interval '2 hours', ?, ?, ?, false)
                RETURNING id
                """.trimIndent(),
                olderTitle,
                stateId,
                userId,
                freguesiaId,
            ) { rs -> rs.getInt("id") }.single()
            createdIncidentIds += olderId

            val newerId = bd.executarSelect(
                """
                INSERT INTO incident (title, description, x, y, date, state_id, reporter_user_id, freguesia_id, is_hidden)
                VALUES (?, 'Desc recente', -8.6552, 40.6318, now() - interval '5 minutes', ?, ?, ?, false)
                RETURNING id
                """.trimIndent(),
                newerTitle,
                stateId,
                userId,
                freguesiaId,
            ) { rs -> rs.getInt("id") }.single()
            createdIncidentIds += newerId

            val hiddenId = bd.executarSelect(
                """
                INSERT INTO incident (title, description, x, y, date, state_id, reporter_user_id, freguesia_id, is_hidden)
                VALUES (?, 'Desc oculta', -8.6538, 40.6349, now(), ?, ?, ?, true)
                RETURNING id
                """.trimIndent(),
                hiddenTitle,
                stateId,
                userId,
                freguesiaId,
            ) { rs -> rs.getInt("id") }.single()
            createdIncidentIds += hiddenId

            execUpdate(
                bd,
                "INSERT INTO incident_category (incident_id, category_id) VALUES (?, ?)",
                newerId,
                category.first,
            )
            execUpdate(
                bd,
                "INSERT INTO valid (incident_id, user_id) VALUES (?, ?)",
                newerId,
                userId,
            )
            execUpdate(
                bd,
                "INSERT INTO interaction (incident_id, user_id) VALUES (?, ?)",
                newerId,
                userId,
            )

            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                }

                val response = client.get("/incidents?pageSize=50")
                assertEquals(HttpStatusCode.OK, response.status)
                val incidents = Json.decodeFromString<Page<IncidentSummaryDto>>(response.bodyAsText()).items

                assertFalse(incidents.any { it.id == hiddenId }, "Ocorrências ocultas não devem aparecer no feed.")

                val newerIdx = incidents.indexOfFirst { it.id == newerId }
                val olderIdx = incidents.indexOfFirst { it.id == olderId }
                assertTrue(newerIdx >= 0 && olderIdx >= 0, "As duas ocorrências visíveis devem aparecer no feed.")
                assertTrue(newerIdx < olderIdx, "O feed deve estar ordenado por data descendente.")

                val newer = incidents[newerIdx]
                assertEquals(newerTitle, newer.title)
                assertEquals(category.second, newer.category)
                assertEquals("REPORTADA", newer.state.state)
                assertNotNull(newer.state.textColor)
                assertNotNull(newer.state.bgColor)
                assertEquals(1, newer.validationsCount)
                assertEquals(1, newer.interactionsCount)
                assertTrue(newer.freguesiaName.isNotBlank())
                assertTrue(newer.concelhoName.isNotBlank())
                assertTrue(newer.dateIso8601.endsWith("Z"))
            }
        } finally {
            for (incidentId in createdIncidentIds) {
                execUpdate(bd, "DELETE FROM incident WHERE id = ?", incidentId)
            }
            execUpdate(bd, "DELETE FROM users WHERE id = ?", userId)
        }
    }

    @Test
    fun `hidden incident detail is only returned to the author and the platform manager`() = withIncidentFixture { fx ->
        val insiders = listOf(fx.authorId, fx.platformManagerId)
        // The assigned technician and the responsible entity are outsiders too.
        fx.assign(fx.technicianId)
        val outsiders = listOf(null, fx.newUser(Roles.CITIZEN), fx.technicianId, fx.managerId, fx.otherManagerId)

        for (userId in insiders + outsiders) {
            assertEquals(fx.incidentId, fx.bd.getIncidentDetail(fx.incidentId, userId)?.id, "userId=$userId")
        }

        fx.hideIncident()

        for (userId in insiders) {
            assertEquals(true, fx.bd.getIncidentDetail(fx.incidentId, userId)?.isHidden, "userId=$userId")
        }
        for (userId in outsiders) {
            assertNull(fx.bd.getIncidentDetail(fx.incidentId, userId), "userId=$userId")
        }
    }

    @Test
    fun `incident detail lists all forwarded active entities matching category and freguesia plus those with technicians`() =
        withTestDb { bd ->
            Migracoes.migrar(bd)

            val unique = UUID.randomUUID().toString().take(8)
            val stateId = bd.executarSelect(
                "SELECT id FROM state WHERE state = 'REPORTADA' LIMIT 1",
            ) { rs -> rs.getInt("id") }.single()
            val categoryId = bd.executarSelect(
                "SELECT id FROM category ORDER BY id LIMIT 1",
            ) { rs -> rs.getInt("id") }.single()
            val freguesiaId = bd.executarSelect(
                "SELECT id FROM freguesia ORDER BY id LIMIT 1",
            ) { rs -> rs.getString("id") }.single()

            val createdEntityIds = mutableListOf<Int>()
            val createdUserIds = mutableListOf<Int>()
            var incidentId: Int? = null

            try {
                suspend fun createEntity(name: String, blocked: Boolean = false): Int = bd.executarSelect(
                    "INSERT INTO entity (name, is_blocked) VALUES (?, ?) RETURNING id",
                    name,
                    blocked,
                ) { rs -> rs.getInt("id") }.single().also(createdEntityIds::add)

                val authorId = bd.executarSelect(
                    """
                    INSERT INTO users (name, email, password, role_id)
                    VALUES (?, ?, 'hash-placeholder', (SELECT id FROM roles WHERE role = 'CIDADAO'))
                    RETURNING id
                    """.trimIndent(),
                    "Autor Encaminhamento $unique",
                    "encaminhamento-autor-$unique@pda.pt",
                ) { rs -> rs.getInt("id") }.single().also(createdUserIds::add)

                val nameB = "Entidade B $unique"
                val nameA = "Entidade A $unique"
                val nameOnlyArea = "Entidade Só Área $unique"
                val nameBlocked = "Entidade Bloqueada $unique"

                val entityB = createEntity(nameB)
                val entityA = createEntity(nameA)
                val entityOnlyArea = createEntity(nameOnlyArea)
                val entityBlocked = createEntity(nameBlocked, blocked = true)

                for (entityId in listOf(entityA, entityB, entityBlocked)) {
                    execUpdate(bd, "INSERT INTO area_expertise (entity_id, category_id) VALUES (?, ?)", entityId, categoryId)
                    execUpdate(bd, "INSERT INTO area_operation (entity_id, freguesia_id) VALUES (?, ?)", entityId, freguesiaId)
                }
                execUpdate(bd, "INSERT INTO area_operation (entity_id, freguesia_id) VALUES (?, ?)", entityOnlyArea, freguesiaId)

                incidentId = bd.executarSelect(
                    """
                    INSERT INTO incident (title, description, x, y, date, state_id, reporter_user_id, freguesia_id, is_hidden)
                    VALUES (?, 'Desc', -8.6594, 40.6332, now(), ?, ?, ?, false)
                    RETURNING id
                    """.trimIndent(),
                    "Ocorrência encaminhada $unique",
                    stateId,
                    authorId,
                    freguesiaId,
                ) { rs -> rs.getInt("id") }.single()
                execUpdate(bd, "INSERT INTO incident_category (incident_id, category_id) VALUES (?, ?)", incidentId, categoryId)

                val detailBefore = assertNotNull(bd.getIncidentDetail(incidentId, authorId))
                assertTrue(nameA in detailBefore.forwardedEntities)
                assertTrue(nameB in detailBefore.forwardedEntities)
                assertFalse(nameOnlyArea in detailBefore.forwardedEntities)
                assertFalse(nameBlocked in detailBefore.forwardedEntities)
                assertTrue(
                    detailBefore.forwardedEntities.indexOf(nameA) < detailBefore.forwardedEntities.indexOf(nameB),
                    "Entidades encaminhadas devem vir ordenadas por nome.",
                )

                // HTTP GET /incidents/{id} exposes the same forwardedEntities list.
                testApplication {
                    application {
                        module(
                            versaoEsquema = 1,
                            bd = bd,
                            jwtService = jwtService,
                            accountsRepository = AccountsRepository(bd),
                        )
                    }
                    val response = client.get("/incidents/$incidentId")
                    assertEquals(HttpStatusCode.OK, response.status)
                    val dto = Json.decodeFromString<IncidentDetailDto>(response.bodyAsText())
                    assertEquals(detailBefore.forwardedEntities, dto.forwardedEntities)
                }

                // Every entity with a technician on the incident is also listed, once each, even without its area.
                val nameNoScope = "Entidade Vizinha $unique"
                val entityNoScope = createEntity(nameNoScope)
                listOf(entityOnlyArea, entityNoScope, entityNoScope, entityA).forEachIndexed { index, entityId ->
                    val techId = bd.executarSelect(
                        """
                        INSERT INTO users (name, email, password, entity_id, role_id)
                        VALUES (?, ?, 'hash-placeholder', ?, (SELECT id FROM roles WHERE role = 'TECNICO'))
                        RETURNING id
                        """.trimIndent(),
                        "Técnico $unique",
                        "encaminhamento-tec-$unique-$index@pda.pt",
                        entityId,
                    ) { rs -> rs.getInt("id") }.single().also(createdUserIds::add)
                    execUpdate(
                        bd,
                        "INSERT INTO assignedTechnician (incident_id, assigned_technician_id) VALUES (?, ?)",
                        incidentId,
                        techId,
                    )
                }

                val detailAfter = assertNotNull(bd.getIncidentDetail(incidentId, authorId))
                assertEquals(
                    listOf(nameA, nameB, nameOnlyArea, nameNoScope),
                    detailAfter.forwardedEntities.filter { unique in it },
                )
            } finally {
                incidentId?.let { execUpdate(bd, "DELETE FROM incident WHERE id = ?", it) }
                createdUserIds.forEach { execUpdate(bd, "DELETE FROM users WHERE id = ?", it) }
                createdEntityIds.forEach { execUpdate(bd, "DELETE FROM entity WHERE id = ?", it) }
            }
        }

    private fun execUpdate(bd: BaseDados, sql: String, vararg params: Any?) {
        bd.dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                params.forEachIndexed { index, value ->
                    stmt.setObject(index + 1, value)
                }
                stmt.executeUpdate()
            }
        }
    }

    private fun loadAvailableTestConfig(): DbConfig {
        val baseConfig = runCatching { DbConfig.load() }.getOrNull()
        assumeTrue("Ficheiro .env não encontrado — a ignorar testes de integração à BD.", baseConfig != null)

        val testConfig = baseConfig!!.copy(schema = "teste")
        val reachable = runCatching {
            testConfig.openConnection().use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.execute("CREATE SCHEMA IF NOT EXISTS teste")
                }
            }
            true
        }.getOrElse { false }
        assumeTrue("BD inacessível — a ignorar testes de integração.", reachable)
        return testConfig
    }

    private fun withTestDb(block: suspend (BaseDados) -> Unit) {
        val config = loadAvailableTestConfig()
        BaseDados.ligar(config, maximoLigacoes = 4).use { bd ->
            runBlocking {
                block(bd)
            }
        }
    }
}
