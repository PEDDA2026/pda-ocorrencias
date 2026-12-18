package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class IncidentCreationDatabaseTest {

    @Test
    fun `incident without photos is stored with every field and a trimmed title`() = withFixture { fx ->
        val id = fx.bd.createIncident(
            userId = fx.citizenId,
            request = CreateIncidentRequest(
                title = "  Buraco na via  ",
                description = "Junto à passadeira",
                x = -8.6575,
                y = 40.6305,
                categoryIds = listOf(fx.category1Id, fx.category2Id),
            ),
            freguesiaId = fx.freguesiaId,
            photos = emptyList(),
        )

        val detail = assertNotNull(fx.bd.getIncidentDetail(id))
        assertEquals("Buraco na via", detail.title)
        assertEquals("Junto à passadeira", detail.description)
        assertEquals(-8.6575, detail.x)
        assertEquals(40.6305, detail.y)
        assertEquals("REPORTADA", detail.state.state)
        assertEquals(fx.citizenId, detail.reporterId)
        assertEquals(fx.freguesiaId, detail.freguesia?.id)
        assertEquals(listOf(fx.category1Id, fx.category2Id), detail.categories.map { it.id }.sorted())
        assertEquals(emptyList(), detail.photos)
    }

    @Test
    fun `six photos keep the order they were sent in`() = withFixture { fx ->
        // Not alphabetical, so sorting by name would fail the test.
        val photos = listOf(4, 1, 6, 3, 5, 2).map { fx.photo(it) }

        val id = fx.bd.createIncident(fx.citizenId, fx.request(), fx.freguesiaId, photos)

        assertEquals(photos, fx.bd.getIncidentDetail(id)?.photos)
    }

    @Test
    fun `point outside every freguesia is accepted`() = withFixture { fx ->
        val id = fx.bd.createIncident(fx.citizenId, fx.request(), freguesiaId = null, photos = emptyList())

        assertNull(assertNotNull(fx.bd.getIncidentDetail(id)).freguesia)
    }

    @Test
    fun `repeated category is stored once`() = withFixture { fx ->
        val request = fx.request(categoryIds = listOf(fx.category1Id, fx.category1Id))

        val id = fx.bd.createIncident(fx.citizenId, request, fx.freguesiaId, emptyList())

        assertEquals(listOf(fx.category1Id), fx.bd.getIncidentDetail(id)?.categories?.map { it.id })
    }

    @Test
    fun `technician cannot create an incident`() = withFixture { fx ->
        fx.assertRejected("PD403", userId = fx.technicianId)
    }

    @Test
    fun `incident without categories is rejected`() = withFixture { fx ->
        fx.assertRejected("PD400", request = fx.request(categoryIds = emptyList()))
    }

    @Test
    fun `unknown category next to a valid one is rejected`() = withFixture { fx ->
        fx.assertRejected("PD400", request = fx.request(categoryIds = listOf(fx.category1Id, Int.MAX_VALUE)))
    }

    @Test
    fun `seven photos are rejected`() = withFixture { fx ->
        fx.assertRejected("PD400", photos = (1..7).map { fx.photo(it) })
    }

    @Test
    fun `failure after the incident insert leaves nothing behind`() = withFixture { fx ->
        val usedPhoto = fx.photo(1)
        val existingId = fx.bd.createIncident(fx.citizenId, fx.request(), fx.freguesiaId, listOf(usedPhoto))

        val error = assertFailsWith<PSQLException> {
            fx.bd.createIncident(fx.citizenId, fx.request(), fx.freguesiaId, listOf(fx.photo(2), usedPhoto))
        }

        assertEquals("23505", error.sqlState)
        assertEquals(listOf(existingId), fx.incidentIdsOf(fx.citizenId))
        val categoryOwners = fx.bd.executarSelect(
            """
            SELECT ic.incident_id
              FROM incident_category ic
              INNER JOIN incident i ON i.id = ic.incident_id
             WHERE i.reporter_user_id = ?
            """.trimIndent(),
            fx.citizenId,
        ) { rs -> rs.getInt("incident_id") }
        assertEquals(listOf(existingId), categoryOwners)
    }

    private class Fixture(
        val bd: BaseDados,
        val unique: String,
        val citizenId: Int,
        val technicianId: Int,
        val category1Id: Int,
        val category2Id: Int,
        val freguesiaId: String,
    ) {
        fun photo(number: Int) = "photo-$unique-$number.jpg"

        fun request(categoryIds: List<Int> = listOf(category1Id)) = CreateIncidentRequest(
            title = "Ocorrência $unique",
            x = -8.6575,
            y = 40.6305,
            categoryIds = categoryIds,
        )

        suspend fun incidentIdsOf(userId: Int): List<Int> =
            bd.executarSelect("SELECT id FROM incident WHERE reporter_user_id = ?", userId) { rs -> rs.getInt("id") }

        suspend fun assertRejected(
            sqlState: String,
            userId: Int = citizenId,
            request: CreateIncidentRequest = request(),
            photos: List<String> = emptyList(),
        ) {
            val error = assertFailsWith<PSQLException> {
                bd.createIncident(userId, request, freguesiaId, photos)
            }
            assertEquals(sqlState, error.sqlState)
            assertEquals(emptyList(), incidentIdsOf(userId))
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
                val unique = UUID.randomUUID().toString().take(8)
                val categories = bd.executarSelect("SELECT id FROM category ORDER BY id LIMIT 2") { it.getInt("id") }
                assumeTrue("São necessárias pelo menos 2 categorias para o teste.", categories.size >= 2)
                val freguesias = bd.executarSelect("SELECT id FROM freguesia ORDER BY id LIMIT 1") { it.getString("id") }
                assumeTrue("É necessária pelo menos 1 freguesia para o teste.", freguesias.isNotEmpty())

                val entityId = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade Teste $unique",
                ) { it.getInt("id") }.single()
                val citizenId = bd.executarSelect(
                    "INSERT INTO users (name, email, password, role_id) VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'CIDADAO')) RETURNING id",
                    "Cidadao $unique",
                    "c-$unique@pda.pt",
                ) { it.getInt("id") }.single()
                val technicianId = bd.executarSelect(
                    "INSERT INTO users (name, email, password, role_id, entity_id) VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'TECNICO'), ?) RETURNING id",
                    "Tech $unique",
                    "t-$unique@pda.pt",
                    entityId,
                ) { it.getInt("id") }.single()

                try {
                    block(
                        Fixture(
                            bd = bd,
                            unique = unique,
                            citizenId = citizenId,
                            technicianId = technicianId,
                            category1Id = categories[0],
                            category2Id = categories[1],
                            freguesiaId = freguesias[0],
                        ),
                    )
                } finally {
                    execUpdate(bd, "DELETE FROM incident WHERE reporter_user_id IN (?, ?)", citizenId, technicianId)
                    execUpdate(bd, "DELETE FROM users WHERE id IN (?, ?)", citizenId, technicianId)
                    execUpdate(bd, "DELETE FROM entity WHERE id = ?", entityId)
                }
            }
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
}
