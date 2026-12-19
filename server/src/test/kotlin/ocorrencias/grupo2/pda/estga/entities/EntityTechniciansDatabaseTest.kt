package ocorrencias.grupo2.pda.estga.entities

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateTechnicianRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.UpdateTechnicianRequest
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.createIncident
import ocorrencias.grupo2.pda.estga.bd.createMember
import ocorrencias.grupo2.pda.estga.bd.editMember
import ocorrencias.grupo2.pda.estga.bd.entityTechnicians
import ocorrencias.grupo2.pda.estga.bd.getTechnicianDetail
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import ocorrencias.grupo2.pda.estga.users.UserRoles
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntityTechniciansDatabaseTest {

    @Test
    fun `creating technician and assigning open or closed incidents updates availability and counts`() =
        withFixture { fx ->
            val tech1 = fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                name = "Ana Silva",
                email = "ana-${fx.unique}@entidade-a.pt",
                passwordHash = "hash-1",
            )
            val tech2 = fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                name = "Bruno Costa",
                email = "bruno-${fx.unique}@entidade-a.pt",
                passwordHash = "hash-2",
            )

            // Both start available
            val initial = fx.bd.entityTechnicians(fx.entityAId)
            assertEquals(2L, initial.counts.total)
            assertEquals(2L, initial.counts.available)
            assertEquals(0L, initial.counts.inField)
            assertEquals(listOf(tech1.id, tech2.id), initial.page.items.map { it.id })
            assertTrue(initial.page.items.all { !it.inField && it.assignedCount == 0 && it.openCount == 0 })

            // Assign incident in 'TÉCNICO ATRIBUÍDO' -> tech1 becomes inField
            val incidentId = fx.createIncident(title = "Poste partido ${fx.unique}")
            fx.assignIncident(incidentId, tech1.id, stateName = "TÉCNICO ATRIBUÍDO")

            val afterAssign = fx.bd.entityTechnicians(fx.entityAId)
            assertEquals(2L, afterAssign.counts.total)
            assertEquals(1L, afterAssign.counts.available)
            assertEquals(1L, afterAssign.counts.inField)

            val tech1Summary = afterAssign.page.items.first { it.id == tech1.id }
            assertTrue(tech1Summary.inField)
            assertEquals(1, tech1Summary.assignedCount)
            assertEquals(1, tech1Summary.openCount)

            // Availability filters preserve entity-wide counts
            val onlyAvailable = fx.bd.entityTechnicians(
                entityId = fx.entityAId,
                filter = TechnicianAvailabilityFilter.AVAILABLE,
            )
            assertEquals(listOf(tech2.id), onlyAvailable.page.items.map { it.id })
            assertEquals(1L, onlyAvailable.page.total)
            assertEquals(2L, onlyAvailable.counts.total)
            assertEquals(1L, onlyAvailable.counts.available)
            assertEquals(1L, onlyAvailable.counts.inField)

            val onlyInField = fx.bd.entityTechnicians(
                entityId = fx.entityAId,
                filter = TechnicianAvailabilityFilter.IN_FIELD,
            )
            assertEquals(listOf(tech1.id), onlyInField.page.items.map { it.id })
            assertEquals(1L, onlyInField.page.total)
            assertEquals(2L, onlyInField.counts.total)

            // Move to 'EM ANÁLISE' -> still inField
            fx.setIncidentState(incidentId, "EM ANÁLISE")
            val whileInAnalysis = fx.bd.entityTechnicians(
                entityId = fx.entityAId,
                filter = TechnicianAvailabilityFilter.IN_FIELD,
            )
            assertEquals(listOf(tech1.id), whileInAnalysis.page.items.map { it.id })

            // Move to 'FECHADA' -> returns to available, assignedCount stays 1, openCount becomes 0
            fx.setIncidentState(incidentId, "FECHADA")
            val afterClose = fx.bd.entityTechnicians(fx.entityAId)
            assertEquals(2L, afterClose.counts.total)
            assertEquals(2L, afterClose.counts.available)
            assertEquals(0L, afterClose.counts.inField)

            val tech1Closed = afterClose.page.items.first { it.id == tech1.id }
            assertFalse(tech1Closed.inField)
            assertEquals(1, tech1Closed.assignedCount)
            assertEquals(0, tech1Closed.openCount)

            // Filter with 0 matching technicians still returns accurate entity counts
            val emptyInField = fx.bd.entityTechnicians(
                entityId = fx.entityAId,
                filter = TechnicianAvailabilityFilter.IN_FIELD,
            )
            assertEquals(emptyList(), emptyInField.page.items)
            assertEquals(0L, emptyInField.page.total)
            assertFalse(emptyInField.page.hasMore)
            assertEquals(2L, emptyInField.counts.total)
            assertEquals(2L, emptyInField.counts.available)
            assertEquals(0L, emptyInField.counts.inField)
        }

    @Test
    fun `search by name or email escapes wildcards and paginates`() = withFixture { fx ->
        val tech1 = fx.bd.createMember(
            entityId = fx.entityAId,
            role = UserRoles.TECHNICIAN,
            name = "Carlos 100% Campo",
            email = "carlos-${fx.unique}@entidade-a.pt",
            passwordHash = "h",
        )
        val tech2 = fx.bd.createMember(
            entityId = fx.entityAId,
            role = UserRoles.TECHNICIAN,
            name = "Diana Mendes",
            email = "diana.especial-${fx.unique}@entidade-a.pt",
            passwordHash = "h",
        )

        val byName = fx.bd.entityTechnicians(fx.entityAId, text = "100%")
        assertEquals(listOf(tech1.id), byName.page.items.map { it.id })
        assertEquals(2L, byName.counts.total)

        val byEmail = fx.bd.entityTechnicians(fx.entityAId, text = "diana.especial")
        assertEquals(listOf(tech2.id), byEmail.page.items.map { it.id })

        val page1 = fx.bd.entityTechnicians(fx.entityAId, page = 1, pageSize = 1)
        assertEquals(listOf(tech1.id), page1.page.items.map { it.id })
        assertEquals(2L, page1.page.total)
        assertTrue(page1.page.hasMore)

        val page2 = fx.bd.entityTechnicians(fx.entityAId, page = 2, pageSize = 1)
        assertEquals(listOf(tech2.id), page2.page.items.map { it.id })
        assertEquals(2L, page2.page.total)
        assertFalse(page2.page.hasMore)
    }

    @Test
    fun `technician detail returns assigned incidents and citizen responses excluding hidden incidents`() =
        withFixture { fx ->
            val tech = fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                name = "Eva Técnica",
                email = "eva-${fx.unique}@entidade-a.pt",
                passwordHash = "h",
            )

            val closedIncident = fx.createIncident(title = "Ocorrência fechada ${fx.unique}")
            fx.assignIncident(closedIncident, tech.id, stateName = "FECHADA")

            val openIncident = fx.createIncident(title = "Ocorrência aberta ${fx.unique}")
            fx.assignIncident(openIncident, tech.id, stateName = "EM ANÁLISE")

            val hiddenIncident = fx.createIncident(title = "Ocorrência oculta ${fx.unique}")
            fx.assignIncident(hiddenIncident, tech.id, stateName = "TÉCNICO ATRIBUÍDO")
            fx.hideIncident(hiddenIncident)

            val visiblePhotos = listOf("resp-z-${fx.unique}.jpg", "resp-a-${fx.unique}.jpg")
            val visibleResponseId = fx.addResponse(
                incidentId = openIncident,
                userId = tech.id,
                description = "Equipa a intervir no local.",
                photos = visiblePhotos,
            )
            fx.addResponse(
                incidentId = hiddenIncident,
                userId = tech.id,
                description = "Resposta numa ocorrência oculta.",
                photos = emptyList(),
            )

            val detail = assertNotNull(fx.bd.getTechnicianDetail(fx.entityAId, tech.id))
            assertEquals(tech.id, detail.id)
            assertTrue(detail.inField)
            assertEquals(2, detail.assignedCount)
            assertEquals(1, detail.openCount)

            // Open incident appears before closed; hidden incident is excluded
            assertEquals(listOf(openIncident, closedIncident), detail.assignedIncidents.map { it.id })
            assertEquals("EM ANÁLISE", detail.assignedIncidents[0].state.state)
            assertEquals("FECHADA", detail.assignedIncidents[1].state.state)

            // Only response on visible incident is returned, linked to its incident, with photos in insertion order
            assertEquals(1, detail.responses.size)
            val response = detail.responses.single()
            assertEquals(visibleResponseId, response.id)
            assertEquals(openIncident, response.incidentId)
            assertEquals("Ocorrência aberta ${fx.unique}", response.incidentTitle)
            assertEquals("Equipa a intervir no local.", response.description)
            assertEquals(visiblePhotos, response.photos)
        }

    @Test
    fun `cross-entity isolation blocks viewing and editing another entity technicians`() = withFixture { fx ->
        val techA = fx.bd.createMember(
            entityId = fx.entityAId,
            role = UserRoles.TECHNICIAN,
            name = "Técnico A",
            email = "techa-${fx.unique}@entidade-a.pt",
            passwordHash = "h",
        )

        val entityBList = fx.bd.entityTechnicians(fx.entityBId)
        assertTrue(entityBList.page.items.none { it.id == techA.id })
        assertEquals(0L, entityBList.counts.total)

        assertNull(fx.bd.getTechnicianDetail(fx.entityBId, techA.id))

        val error = assertFailsWith<PSQLException> {
            fx.bd.editMember(
                entityId = fx.entityBId,
                role = UserRoles.TECHNICIAN,
                memberId = techA.id,
                name = "Tentativa Invasão",
                email = null,
                passwordHash = null,
            )
        }
        assertEquals("PD404", error.sqlState)
    }

    @Test
    fun `editing or viewing an entity manager via technician role is rejected`() = withFixture { fx ->
        assertNull(fx.bd.getTechnicianDetail(fx.entityAId, fx.managerAId))

        val error = assertFailsWith<PSQLException> {
            fx.bd.editMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                memberId = fx.managerAId,
                name = "Alterar Gestor",
                email = null,
                passwordHash = null,
            )
        }
        assertEquals("PD404", error.sqlState)
    }

    @Test
    fun `duplicate email on create or edit is rejected with PD409`() = withFixture { fx ->
        val tech1 = fx.bd.createMember(
            entityId = fx.entityAId,
            role = UserRoles.TECHNICIAN,
            name = "Tech 1",
            email = "dup1-${fx.unique}@entidade-a.pt",
            passwordHash = "h",
        )
        val tech2 = fx.bd.createMember(
            entityId = fx.entityAId,
            role = UserRoles.TECHNICIAN,
            name = "Tech 2",
            email = "dup2-${fx.unique}@entidade-a.pt",
            passwordHash = "h",
        )

        val createDup = assertFailsWith<PSQLException> {
            fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                name = "Tech 3",
                email = "DUP1-${fx.unique}@ENTIDADE-A.PT",
                passwordHash = "h",
            )
        }
        assertEquals("PD409", createDup.sqlState)

        val editDup = assertFailsWith<PSQLException> {
            fx.bd.editMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                memberId = tech2.id,
                name = null,
                email = "DUP1-${fx.unique}@ENTIDADE-A.PT",
                passwordHash = null,
            )
        }
        assertEquals("PD409", editDup.sqlState)

        // Keeping own email succeeds
        val selfEdit = fx.bd.editMember(
            entityId = fx.entityAId,
            role = UserRoles.TECHNICIAN,
            memberId = tech1.id,
            name = "Tech 1 Atualizado",
            email = tech1.email,
            passwordHash = null,
        )
        assertEquals("Tech 1 Atualizado", selfEdit.name)
    }

    @Test
    fun `pr_create_member and pr_edit_member also support GESTOR_ENTIDADE and reject invalid roles`() =
        withFixture { fx ->
            val newManager = fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.ENTITY_MANAGER,
                name = "Gestor Novo",
                email = "gestor-novo-${fx.unique}@entidade-a.pt",
                passwordHash = "h",
            )
            assertEquals(UserRoles.ENTITY_MANAGER, newManager.role)
            assertEquals(fx.entityAId, newManager.entityId)

            val editedManager = fx.bd.editMember(
                entityId = fx.entityAId,
                role = UserRoles.ENTITY_MANAGER,
                memberId = newManager.id,
                name = "Gestor Editado",
                email = null,
                passwordHash = null,
            )
            assertEquals("Gestor Editado", editedManager.name)

            val invalidRole = assertFailsWith<PSQLException> {
                fx.bd.createMember(
                    entityId = fx.entityAId,
                    role = UserRoles.CITIZEN,
                    name = "Cidadao",
                    email = "cid-${fx.unique}@pda.pt",
                    passwordHash = "h",
                )
            }
            assertEquals("PD400", invalidRole.sqlState)

            val missingEntity = assertFailsWith<PSQLException> {
                fx.bd.createMember(
                    entityId = Int.MAX_VALUE,
                    role = UserRoles.TECHNICIAN,
                    name = "Sem Entidade",
                    email = "noent-${fx.unique}@pda.pt",
                    passwordHash = "h",
                )
            }
            assertEquals("PD404", missingEntity.sqlState)
        }

    @Test
    fun `end-to-end HTTP flow against database verifies CRUD, availability, isolation and errors`() =
        withFixture { fx ->
            val jwtService = JwtService(
                secret = "integration-secret-entity-technicians",
                issuer = "incidents-api",
                audience = "incidents-app",
            )
            val managerAToken = jwtService.generateToken(fx.managerAId)
            val managerBToken = jwtService.generateToken(fx.managerBId)

            testApplication {
                application {
                    module(
                        bd = fx.bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(fx.bd),
                    )
                }

                // 1. Manager A creates a technician
                val createResp = client.post("/entity/technicians") {
                    bearerAuth(managerAToken)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            CreateTechnicianRequest(
                                name = "Filipe Terreno",
                                email = "filipe-${fx.unique}@entidade-a.pt",
                                password = "PasswordSegura1!",
                                confirmPassword = "PasswordSegura1!",
                            ),
                        ),
                    )
                }
                assertEquals(HttpStatusCode.Created, createResp.status)
                val created = Json.decodeFromString<EntityMemberDto>(createResp.bodyAsText())
                assertEquals(UserRoles.TECHNICIAN, created.role)
                assertEquals(fx.entityAId, created.entityId)

                // Verify password stored as valid BCrypt hash
                val storedHash = fx.bd.executarSelect(
                    "SELECT password FROM users WHERE id = ?",
                    created.id,
                ) { it.getString("password") }.single()
                assertTrue(PasswordHasher.verify("PasswordSegura1!", storedHash))

                // 2. Duplicate email -> 409
                val dupResp = client.post("/entity/technicians") {
                    bearerAuth(managerAToken)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            CreateTechnicianRequest(
                                name = "Outro",
                                email = "FILIPE-${fx.unique}@ENTIDADE-A.PT",
                                password = "PasswordSegura1!",
                                confirmPassword = "PasswordSegura1!",
                            ),
                        ),
                    )
                }
                assertEquals(HttpStatusCode.Conflict, dupResp.status)

                // 3. Assign incident -> technician appears as inField in list & detail
                val incidentId = fx.createIncident(title = "Fuga de água ${fx.unique}")
                fx.assignIncident(incidentId, created.id, stateName = "TÉCNICO ATRIBUÍDO")

                val listResp = client.get("/entity/technicians?filter=IN_FIELD") {
                    bearerAuth(managerAToken)
                }
                assertEquals(HttpStatusCode.OK, listResp.status)
                val listed = Json.decodeFromString<EntityTechniciansPageDto>(listResp.bodyAsText())
                assertEquals(listOf(created.id), listed.page.items.map { it.id })
                assertEquals(1L, listed.counts.total)
                assertEquals(0L, listed.counts.available)
                assertEquals(1L, listed.counts.inField)

                val detailResp = client.get("/entity/technicians/${created.id}") {
                    bearerAuth(managerAToken)
                }
                assertEquals(HttpStatusCode.OK, detailResp.status)
                val detail = Json.decodeFromString<EntityTechnicianDetailDto>(detailResp.bodyAsText())
                assertTrue(detail.inField)
                assertEquals(listOf(incidentId), detail.assignedIncidents.map { it.id })

                // 4. Manager A edits technician
                val editResp = client.patch("/entity/technicians/${created.id}") {
                    bearerAuth(managerAToken)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            UpdateTechnicianRequest(name = "Filipe Atualizado"),
                        ),
                    )
                }
                assertEquals(HttpStatusCode.OK, editResp.status)
                assertEquals(
                    "Filipe Atualizado",
                    Json.decodeFromString<EntityMemberDto>(editResp.bodyAsText()).name,
                )

                // 5. Manager B cannot view or edit Entity A's technician -> 404
                assertEquals(
                    HttpStatusCode.NotFound,
                    client.get("/entity/technicians/${created.id}") { bearerAuth(managerBToken) }.status,
                )
                assertEquals(
                    HttpStatusCode.NotFound,
                    client.patch("/entity/technicians/${created.id}") {
                        bearerAuth(managerBToken)
                        contentType(ContentType.Application.Json)
                        setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Bloqueado")))
                    }.status,
                )

                // 6. Manager A cannot edit another ENTITY_MANAGER via technician route -> 404
                assertEquals(
                    HttpStatusCode.NotFound,
                    client.patch("/entity/technicians/${fx.managerAId}") {
                        bearerAuth(managerAToken)
                        contentType(ContentType.Application.Json)
                        setBody(Json.encodeToString(UpdateTechnicianRequest(name = "Bloqueado")))
                    }.status,
                )

                // 7. Technician cannot access entity manager routes -> 403
                val techToken = jwtService.generateToken(created.id)
                assertEquals(
                    HttpStatusCode.Forbidden,
                    client.get("/entity/technicians") { bearerAuth(techToken) }.status,
                )
            }
        }

    private class Fixture(
        val bd: BaseDados,
        val unique: String,
        val entityAId: Int,
        val entityBId: Int,
        val managerAId: Int,
        val managerBId: Int,
        val citizenId: Int,
        val categoryId: Int,
        val freguesiaId: String,
    ) {
        suspend fun createIncident(title: String): Int =
            bd.createIncident(
                userId = citizenId,
                request = CreateIncidentRequest(
                    title = title,
                    description = "Descrição de teste",
                    x = -8.6575,
                    y = 40.6305,
                    categoryIds = listOf(categoryId),
                ),
                freguesiaId = freguesiaId,
                photos = emptyList(),
            ).id

        fun assignIncident(incidentId: Int, technicianId: Int, stateName: String) {
            execUpdate(
                bd,
                "INSERT INTO assignedTechnician (incident_id, assigned_technician_id) VALUES (?, ?)",
                incidentId,
                technicianId,
            )
            setIncidentState(incidentId, stateName)
        }

        fun setIncidentState(incidentId: Int, stateName: String) {
            execUpdate(
                bd,
                "UPDATE incident SET state_id = (SELECT id FROM state WHERE state = ?) WHERE id = ?",
                stateName,
                incidentId,
            )
        }

        fun hideIncident(incidentId: Int) {
            execUpdate(bd, "UPDATE incident SET is_hidden = true WHERE id = ?", incidentId)
        }

        suspend fun addResponse(
            incidentId: Int,
            userId: Int,
            description: String,
            photos: List<String>,
        ): Int {
            val responseId = bd.executarSelect(
                "INSERT INTO response (incident_id, user_id, description) VALUES (?, ?, ?) RETURNING id",
                incidentId,
                userId,
                description,
            ) { it.getInt("id") }.single()

            for (photo in photos) {
                execUpdate(
                    bd,
                    "INSERT INTO response_foto (response_id, foto) VALUES (?, ?)",
                    responseId,
                    photo,
                )
            }
            return responseId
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
                val categories = bd.executarSelect("SELECT id FROM category ORDER BY id LIMIT 1") { it.getInt("id") }
                assumeTrue("É necessária pelo menos 1 categoria para o teste.", categories.isNotEmpty())
                val freguesias = bd.executarSelect("SELECT id FROM freguesia ORDER BY id LIMIT 1") { it.getString("id") }
                assumeTrue("É necessária pelo menos 1 freguesia para o teste.", freguesias.isNotEmpty())

                val entityAId = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade A $unique",
                ) { it.getInt("id") }.single()
                val entityBId = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade B $unique",
                ) { it.getInt("id") }.single()

                val managerAId = bd.executarSelect(
                    """
                    INSERT INTO users (name, email, password, role_id, entity_id)
                    VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'GESTOR_ENTIDADE'), ?)
                    RETURNING id
                    """.trimIndent(),
                    "Gestor A $unique",
                    "gestora-$unique@pda.pt",
                    entityAId,
                ) { it.getInt("id") }.single()
                val managerBId = bd.executarSelect(
                    """
                    INSERT INTO users (name, email, password, role_id, entity_id)
                    VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'GESTOR_ENTIDADE'), ?)
                    RETURNING id
                    """.trimIndent(),
                    "Gestor B $unique",
                    "gestorb-$unique@pda.pt",
                    entityBId,
                ) { it.getInt("id") }.single()
                val citizenId = bd.executarSelect(
                    """
                    INSERT INTO users (name, email, password, role_id)
                    VALUES (?, ?, 'h', (SELECT id FROM roles WHERE role = 'CIDADAO'))
                    RETURNING id
                    """.trimIndent(),
                    "Cidadao $unique",
                    "cidadao-$unique@pda.pt",
                ) { it.getInt("id") }.single()

                try {
                    block(
                        Fixture(
                            bd = bd,
                            unique = unique,
                            entityAId = entityAId,
                            entityBId = entityBId,
                            managerAId = managerAId,
                            managerBId = managerBId,
                            citizenId = citizenId,
                            categoryId = categories[0],
                            freguesiaId = freguesias[0],
                        ),
                    )
                } finally {
                    execUpdate(bd, "DELETE FROM incident WHERE reporter_user_id = ?", citizenId)
                    execUpdate(
                        bd,
                        "DELETE FROM users WHERE id = ? OR entity_id IN (?, ?)",
                        citizenId,
                        entityAId,
                        entityBId,
                    )
                    execUpdate(bd, "DELETE FROM entity WHERE id IN (?, ?)", entityAId, entityBId)
                }
            }
        }
    }

    private companion object {
        fun execUpdate(bd: BaseDados, sql: String, vararg params: Any?) {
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
