package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.entityIncidentCounts
import ocorrencias.grupo2.pda.estga.bd.incidentPage
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import org.junit.Assume.assumeTrue
import java.sql.ResultSet
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncidentsListingsDatabaseTest {

    private class CountingSession(private val delegate: SessaoBd) : SessaoBd {
        var calls: Int = 0
            private set

        fun reset() {
            calls = 0
        }

        override suspend fun <T> executarSelect(
            sql: String,
            vararg params: Any?,
            mapear: (ResultSet) -> T,
        ): List<T> {
            calls++
            return delegate.executarSelect(sql, *params, mapear = mapear)
        }

        override suspend fun chamarProcedure(procedure: String, vararg params: Any?) {
            calls++
            delegate.chamarProcedure(procedure, *params)
        }

        override suspend fun <T> chamarFuncao(
            funcao: String,
            vararg params: Any?,
            mapear: (ResultSet) -> T,
        ): List<T> {
            calls++
            return delegate.chamarFuncao(funcao, *params, mapear = mapear)
        }
    }

    @Test
    fun `pages of 10 and 50 make the same fixed number of DB calls`() = withFixture { fx ->
        val tag = "nplus1-${fx.unique}"
        repeat(12) { idx ->
            fx.insertIncident(
                title = "Item $tag #$idx",
                reporterId = fx.citizen1Id,
                stateId = fx.reportedStateId,
                categoryIds = listOf(fx.category1Id),
                freguesiaId = fx.freguesia1Id,
                minutesAgo = idx,
                photos = listOf("photo-$tag-$idx.jpg"),
            )
        }

        val counted = CountingSession(fx.bd)

        val page10 = counted.incidentPage(
            scope = IncidentScope.Public,
            filter = IncidentFilter(text = tag),
            page = 1,
            pageSize = 10,
        )
        val callsFor10 = counted.calls
        assertEquals(10, page10.items.size)
        assertEquals(12, page10.total)
        assertTrue(page10.hasMore)
        assertEquals(listOf("photo-$tag-0.jpg"), page10.items.first().photos)

        counted.reset()
        val lastPage = counted.incidentPage(
            scope = IncidentScope.Public,
            filter = IncidentFilter(text = tag),
            page = 2,
            pageSize = 10,
        )
        assertEquals(2, lastPage.items.size)
        assertEquals(12, lastPage.total)
        assertFalse(lastPage.hasMore)
        assertEquals(callsFor10, counted.calls)

        counted.reset()
        val page50 = counted.incidentPage(
            scope = IncidentScope.Public,
            filter = IncidentFilter(text = tag),
            page = 1,
            pageSize = 50,
        )
        val callsFor50 = counted.calls
        assertEquals(12, page50.items.size)
        assertEquals(12, page50.total)
        assertFalse(page50.hasMore)
        assertEquals(4, callsFor10, "Expected 1 listing call + 3 batch detail calls.")
        assertEquals(callsFor10, callsFor50, "Page of 10 and page of 50 must issue the same number of DB calls.")

        counted.reset()
        val emptyPage = counted.incidentPage(
            scope = IncidentScope.Public,
            filter = IncidentFilter(text = "nonexistent-$tag"),
            page = 1,
            pageSize = 10,
        )
        assertTrue(emptyPage.items.isEmpty())
        assertEquals(0, emptyPage.total)
        assertFalse(emptyPage.hasMore)
        assertEquals(1, counted.calls, "Empty page should skip batch detail calls.")
    }

    @Test
    fun `text search, combined filters, radius and distance ordering work`() = withFixture { fx ->
        val tag = "srch-${fx.unique}"
        // Base point: Aveiro campus
        val baseLat = 40.6305
        val baseLon = -8.6575

        val titleMatchNear = fx.insertIncident(
            title = "Buraco na via pública $tag",
            description = "Sem detalhes",
            reporterId = fx.citizen1Id,
            stateId = fx.reportedStateId,
            categoryIds = listOf(fx.category1Id),
            freguesiaId = fx.freguesia1Id,
            lat = 40.6310,
            lon = -8.6575,
            minutesAgo = 30,
        )
        val descMatchFar = fx.insertIncident(
            title = "Problema no passeio $tag",
            description = "Existe um grande buraco junto à passadeira",
            reporterId = fx.citizen1Id,
            stateId = fx.reportedStateId,
            categoryIds = listOf(fx.category2Id),
            freguesiaId = fx.freguesia1Id,
            lat = 40.6600,
            lon = -8.6575,
            minutesAgo = 1,
        )
        val closedIncident = fx.insertIncident(
            title = "Buraco resolvido $tag",
            description = "Fechado",
            reporterId = fx.citizen1Id,
            stateId = fx.closedStateId,
            categoryIds = listOf(fx.category1Id),
            freguesiaId = fx.freguesia1Id,
            lat = 40.6306,
            lon = -8.6575,
            minutesAgo = 0,
        )

        // Text search matches title and description (case-insensitive)
        val textPage = fx.bd.incidentPage(
            IncidentScope.Public,
            IncidentFilter(text = "buraco"),
            pageSize = 50,
        )
        val textIds = textPage.items.map { it.id }.toSet()
        assertTrue(titleMatchNear in textIds)
        assertTrue(descMatchFar in textIds)
        assertTrue(closedIncident in textIds)

        // Combined filters: text + categoryId + includeClosed = false -> only intersection
        val intersection = fx.bd.incidentPage(
            IncidentScope.Public,
            IncidentFilter(text = tag, categoryId = fx.category1Id, includeClosed = false),
            pageSize = 50,
        )
        assertEquals(listOf(titleMatchNear), intersection.items.map { it.id })

        // Radius filter excludes far point (~3.3 km away)
        val nearby = fx.bd.incidentPage(
            IncidentScope.Public,
            IncidentFilter(
                text = tag,
                lat = baseLat,
                lon = baseLon,
                radiusMeters = 500,
                includeClosed = false,
            ),
            pageSize = 50,
        )
        assertEquals(listOf(titleMatchNear), nearby.items.map { it.id })
        assertTrue(nearby.items.first().distanceMeters in 1..500)

        // DISTANCE ordering returns near before far even though far is newer
        val orderedByDistance = fx.bd.incidentPage(
            IncidentScope.Public,
            IncidentFilter(
                text = tag,
                lat = baseLat,
                lon = baseLon,
                includeClosed = false,
                order = IncidentSortOrder.DISTANCE,
            ),
            pageSize = 50,
        )
        assertEquals(listOf(titleMatchNear, descMatchFar), orderedByDistance.items.map { it.id })
    }

    @Test
    fun `hidden incidents are excluded from all listings and entity routing uses expertise and operation area`() = withFixture { fx ->
        val tag = "scope-${fx.unique}"

        // Matches entity1 via BOTH category1 & category2 AND freguesia1 (must not duplicate!)
        val entityUnassigned = fx.insertIncident(
            title = "Entidade sem tecnico $tag",
            reporterId = fx.citizen1Id,
            stateId = fx.reportedStateId,
            categoryIds = listOf(fx.category1Id, fx.category2Id),
            freguesiaId = fx.freguesia1Id,
            minutesAgo = 2,
        )
        // Matches entity1, assigned to tech1
        val entityAssignedTech1 = fx.insertIncident(
            title = "Entidade com tecnico $tag",
            reporterId = fx.citizen1Id,
            stateId = fx.assignedStateId,
            categoryIds = listOf(fx.category1Id),
            freguesiaId = fx.freguesia1Id,
            technicianIds = listOf(fx.tech1Id),
            minutesAgo = 1,
        )
        // Hidden incident matching everything (must NOT appear anywhere or in counts)
        val hiddenAll = fx.insertIncident(
            title = "Oculta $tag",
            reporterId = fx.citizen1Id,
            stateId = fx.reportedStateId,
            categoryIds = listOf(fx.category1Id),
            freguesiaId = fx.freguesia1Id,
            technicianIds = listOf(fx.tech1Id),
            isHidden = true,
            minutesAgo = 0,
        )
        // Wrong freguesia for entity1
        val wrongFreguesia = fx.insertIncident(
            title = "Outra freguesia $tag",
            reporterId = fx.citizen2Id,
            stateId = fx.reportedStateId,
            categoryIds = listOf(fx.category1Id),
            freguesiaId = fx.freguesia2Id,
            technicianIds = listOf(fx.tech2Id),
            minutesAgo = 3,
        )
        // Wrong category for entity1 (freguesia1 OK, category3 NOT in entity1 expertise)
        val wrongCategory = fx.insertIncident(
            title = "Outra categoria $tag",
            reporterId = fx.citizen2Id,
            stateId = fx.reportedStateId,
            categoryIds = listOf(fx.category3Id),
            freguesiaId = fx.freguesia1Id,
            minutesAgo = 4,
        )

        // Feed excludes hidden
        val feedIds = fx.bd.incidentPage(IncidentScope.Public, IncidentFilter(text = tag), pageSize = 50)
            .items.map { it.id }
        assertFalse(hiddenAll in feedIds)

        // Author (citizen1) sees only their visible incidents
        val citizen1Ids = fx.bd.incidentPage(IncidentScope.ReportedBy(fx.citizen1Id), pageSize = 50)
            .items.map { it.id }
        assertEquals(listOf(entityAssignedTech1, entityUnassigned), citizen1Ids)

        // Entity1 sees only (category1|category2) AND freguesia1, no duplicates, no hidden
        val entityPage = fx.bd.incidentPage(IncidentScope.ForEntity(fx.entity1Id), pageSize = 50)
        assertEquals(listOf(entityAssignedTech1, entityUnassigned), entityPage.items.map { it.id })
        assertFalse(wrongFreguesia in entityPage.items.map { it.id })
        assertFalse(wrongCategory in entityPage.items.map { it.id })
        assertFalse(hiddenAll in entityPage.items.map { it.id })

        // withoutTechnician = true -> only unassigned
        val unassignedIds = fx.bd.incidentPage(
            IncidentScope.ForEntity(fx.entity1Id),
            IncidentFilter(withoutTechnician = true),
            pageSize = 50,
        ).items.map { it.id }
        assertEquals(listOf(entityUnassigned), unassignedIds)

        // Entity counts exclude hidden and reflect exact states
        val countsByState = fx.bd.entityIncidentCounts(fx.entity1Id).associate { it.state to it.total }
        assertEquals(1L, countsByState["REPORTADA"])
        assertEquals(1L, countsByState["TÉCNICO ATRIBUÍDO"])
        assertEquals(0L, countsByState["FECHADA"])

        // Technician1 sees only their visible assigned incident
        val tech1Ids = fx.bd.incidentPage(IncidentScope.AssignedTo(fx.tech1Id), pageSize = 50)
            .items.map { it.id }
        assertEquals(listOf(entityAssignedTech1), tech1Ids)
    }

    private class Fixture(
        val bd: BaseDados,
        val unique: String,
        val entity1Id: Int,
        val citizen1Id: Int,
        val citizen2Id: Int,
        val tech1Id: Int,
        val tech2Id: Int,
        val reportedStateId: Int,
        val assignedStateId: Int,
        val closedStateId: Int,
        val category1Id: Int,
        val category2Id: Int,
        val category3Id: Int,
        val freguesia1Id: String,
        val freguesia2Id: String,
    ) {
        val createdIncidentIds = mutableListOf<Int>()

        suspend fun insertIncident(
            title: String,
            description: String = "Desc",
            reporterId: Int,
            stateId: Int,
            categoryIds: List<Int>,
            freguesiaId: String,
            lat: Double = 40.6305,
            lon: Double = -8.6575,
            isHidden: Boolean = false,
            minutesAgo: Int = 0,
            technicianIds: List<Int> = emptyList(),
            photos: List<String> = emptyList(),
        ): Int {
            val id = bd.executarSelect(
                """
                INSERT INTO incident (title, description, x, y, date, state_id, reporter_user_id, freguesia_id, is_hidden)
                VALUES (?, ?, ?, ?, now() - (? * interval '1 minute'), ?, ?, ?, ?)
                RETURNING id
                """.trimIndent(),
                title,
                description,
                lon,
                lat,
                minutesAgo,
                stateId,
                reporterId,
                freguesiaId,
                isHidden,
            ) { rs -> rs.getInt("id") }.single()
            createdIncidentIds += id

            for (catId in categoryIds) {
                execUpdate(bd, "INSERT INTO incident_category (incident_id, category_id) VALUES (?, ?)", id, catId)
            }
            for (techId in technicianIds) {
                execUpdate(bd, "INSERT INTO assignedTechnician (incident_id, assigned_technician_id) VALUES (?, ?)", id, techId)
            }
            for (photo in photos) {
                execUpdate(bd, "INSERT INTO incident_foto (incident_id, foto) VALUES (?, ?)", id, photo)
            }
            return id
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
                val states = bd.executarSelect("SELECT id, state FROM state") { rs ->
                    rs.getString("state") to rs.getInt("id")
                }.toMap()
                val categories = bd.executarSelect("SELECT id FROM category ORDER BY id LIMIT 3") { it.getInt("id") }
                assumeTrue("São necessárias pelo menos 3 categorias para o teste.", categories.size >= 3)
                val freguesias = bd.executarSelect("SELECT id FROM freguesia ORDER BY id LIMIT 2") { it.getString("id") }
                assumeTrue("São necessárias pelo menos 2 freguesias para o teste.", freguesias.size >= 2)

                val entity1Id = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade Teste $unique",
                ) { it.getInt("id") }.single()
                val citizen1Id = bd.executarSelect(
                    "INSERT INTO users (name, email, password, role_id) VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'CIDADAO')) RETURNING id",
                    "Cidadao 1 $unique",
                    "c1-$unique@pda.pt",
                ) { it.getInt("id") }.single()
                val citizen2Id = bd.executarSelect(
                    "INSERT INTO users (name, email, password, role_id) VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'CIDADAO')) RETURNING id",
                    "Cidadao 2 $unique",
                    "c2-$unique@pda.pt",
                ) { it.getInt("id") }.single()
                val tech1Id = bd.executarSelect(
                    "INSERT INTO users (name, email, password, role_id, entity_id) VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'TECNICO'), ?) RETURNING id",
                    "Tech 1 $unique",
                    "t1-$unique@pda.pt",
                    entity1Id,
                ) { it.getInt("id") }.single()
                val tech2Id = bd.executarSelect(
                    "INSERT INTO users (name, email, password, role_id, entity_id) VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'TECNICO'), ?) RETURNING id",
                    "Tech 2 $unique",
                    "t2-$unique@pda.pt",
                    entity1Id,
                ) { it.getInt("id") }.single()

                execUpdate(bd, "INSERT INTO area_expertise (entity_id, category_id) VALUES (?, ?)", entity1Id, categories[0])
                execUpdate(bd, "INSERT INTO area_expertise (entity_id, category_id) VALUES (?, ?)", entity1Id, categories[1])
                execUpdate(bd, "INSERT INTO area_operation (entity_id, freguesia_id) VALUES (?, ?)", entity1Id, freguesias[0])

                val fx = Fixture(
                    bd = bd,
                    unique = unique,
                    entity1Id = entity1Id,
                    citizen1Id = citizen1Id,
                    citizen2Id = citizen2Id,
                    tech1Id = tech1Id,
                    tech2Id = tech2Id,
                    reportedStateId = states.getValue("REPORTADA"),
                    assignedStateId = states.getValue("TÉCNICO ATRIBUÍDO"),
                    closedStateId = states.getValue("FECHADA"),
                    category1Id = categories[0],
                    category2Id = categories[1],
                    category3Id = categories[2],
                    freguesia1Id = freguesias[0],
                    freguesia2Id = freguesias[1],
                )
                try {
                    block(fx)
                } finally {
                    for (id in fx.createdIncidentIds) {
                        execUpdate(bd, "DELETE FROM incident WHERE id = ?", id)
                    }
                    execUpdate(bd, "DELETE FROM users WHERE id IN (?, ?, ?, ?)", citizen1Id, citizen2Id, tech1Id, tech2Id)
                    execUpdate(bd, "DELETE FROM entity WHERE id = ?", entity1Id)
                }
            }
        }
    }

    companion object {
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
}
