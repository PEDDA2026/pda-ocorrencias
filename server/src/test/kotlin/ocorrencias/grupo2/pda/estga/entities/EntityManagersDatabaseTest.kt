package ocorrencias.grupo2.pda.estga.entities

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.createMember
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import ocorrencias.grupo2.pda.estga.users.UserRoles
import org.junit.Assume.assumeTrue
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntityManagersDatabaseTest {

    @Test
    fun `entity manager can list own entity managers and create new peer who can log in`() =
        withFixture { fx ->
            // Add a technician in Entity A (must NOT appear in /entity/managers)
            fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.TECHNICIAN,
                name = "Tecnico A ${fx.unique}",
                email = "teca-${fx.unique}@pda.pt",
                passwordHash = PasswordHasher.hash("password123"),
            )

            // Add a deleted manager in Entity A (must NOT appear in /entity/managers)
            val deletedManager = fx.bd.createMember(
                entityId = fx.entityAId,
                role = UserRoles.ENTITY_MANAGER,
                name = "Gestor Apagado ${fx.unique}",
                email = "apagado-${fx.unique}@pda.pt",
                passwordHash = PasswordHasher.hash("password123"),
            )
            execUpdate(fx.bd, "UPDATE users SET is_deleted = true WHERE id = ?", deletedManager.id)

            val jwtService = JwtService(
                secret = "test-secret-entity-managers-db",
                issuer = "incidents-api",
                audience = "incidents-app",
            )
            val accountsRepo = AccountsRepository(fx.bd)
            val tokenA = jwtService.generateToken(fx.managerAId)

            testApplication {
                application {
                    module(
                        bd = fx.bd,
                        jwtService = jwtService,
                        accountsRepository = accountsRepo,
                    )
                }

                // Initial list contains only Manager A (not Manager B, not Technician A, not deleted manager)
                val initialResp = client.get("/entity/managers") { bearerAuth(tokenA) }
                assertEquals(HttpStatusCode.OK, initialResp.status)
                val initialPage = Json.decodeFromString<Page<EntityTeamMemberDto>>(initialResp.bodyAsText())
                assertEquals(listOf(fx.managerAId), initialPage.items.map { it.id })
                assertEquals(1L, initialPage.total)

                // Create a peer entity manager in Entity A
                val peerEmail = "peer-${fx.unique}@pda.pt"
                val createResp = client.post("/entity/managers") {
                    bearerAuth(tokenA)
                    contentType(ContentType.Application.Json)
                    setBody(
                        """{"name":"Nova Gestora ${fx.unique}","email":"$peerEmail","password":"password123","confirmPassword":"password123"}""",
                    )
                }
                assertEquals(HttpStatusCode.Created, createResp.status)
                val created = Json.decodeFromString<EntityMemberDto>(createResp.bodyAsText())
                assertEquals(fx.entityAId, created.entityId)
                assertEquals(UserRoles.ENTITY_MANAGER, created.role)
                assertEquals(peerEmail, created.email)

                // Search by query finds the newly created peer
                val searchResp = client.get("/entity/managers?q=Nova%20Gestora") { bearerAuth(tokenA) }
                assertEquals(HttpStatusCode.OK, searchResp.status)
                val searchPage = Json.decodeFromString<Page<EntityTeamMemberDto>>(searchResp.bodyAsText())
                assertEquals(listOf(created.id), searchPage.items.map { it.id })

                // Duplicate email (different case) returns 409 Conflict
                val duplicateResp = client.post("/entity/managers") {
                    bearerAuth(tokenA)
                    contentType(ContentType.Application.Json)
                    setBody(
                        """{"name":"Duplicada","email":"${peerEmail.uppercase()}","password":"password123","confirmPassword":"password123"}""",
                    )
                }
                assertEquals(HttpStatusCode.Conflict, duplicateResp.status)
                val err = Json.decodeFromString<ErroApi>(duplicateResp.bodyAsText())
                assertEquals("Já existe uma conta registada com este email.", err.mensagem)

                // Created peer can authenticate via /contas/sessao
                val loginResp = client.post("/contas/sessao") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"email":"$peerEmail","password":"password123"}""")
                }
                assertEquals(HttpStatusCode.OK, loginResp.status)
                val auth = Json.decodeFromString<LoginResponse>(loginResp.bodyAsText())
                assertEquals(created.id, auth.user.id)
                assertEquals(Roles.ENTITY_MANAGER, auth.user.role)
                assertFalse(auth.token.isBlank())

                // Manager B from another entity cannot see Entity A's managers
                val tokenB = jwtService.generateToken(fx.managerBId)
                val listBResp = client.get("/entity/managers") { bearerAuth(tokenB) }
                assertEquals(HttpStatusCode.OK, listBResp.status)
                val pageB = Json.decodeFromString<Page<EntityTeamMemberDto>>(listBResp.bodyAsText())
                assertEquals(listOf(fx.managerBId), pageB.items.map { it.id })
                assertTrue(pageB.items.none { it.id == created.id || it.id == fx.managerAId })
            }
        }

    private data class Fixture(
        val bd: BaseDados,
        val unique: String,
        val entityAId: Int,
        val entityBId: Int,
        val managerAId: Int,
        val managerBId: Int,
    )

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

                val entityAId = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade Gestores A $unique",
                ) { it.getInt("id") }.single()
                val entityBId = bd.executarSelect(
                    "INSERT INTO entity (name) VALUES (?) RETURNING id",
                    "Entidade Gestores B $unique",
                ) { it.getInt("id") }.single()

                val managerAId = bd.executarSelect(
                    """
                    INSERT INTO users (name, email, password, role_id, entity_id)
                    VALUES (?, ?, ?, (SELECT id FROM roles WHERE role = 'GESTOR_ENTIDADE'), ?)
                    RETURNING id
                    """.trimIndent(),
                    "Gestor A $unique",
                    "gestora-$unique@pda.pt",
                    PasswordHasher.hash("password123"),
                    entityAId,
                ) { it.getInt("id") }.single()
                val managerBId = bd.executarSelect(
                    """
                    INSERT INTO users (name, email, password, role_id, entity_id)
                    VALUES (?, ?, ?, (SELECT id FROM roles WHERE role = 'GESTOR_ENTIDADE'), ?)
                    RETURNING id
                    """.trimIndent(),
                    "Gestor B $unique",
                    "gestorb-$unique@pda.pt",
                    PasswordHasher.hash("password123"),
                    entityBId,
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
                        ),
                    )
                } finally {
                    execUpdate(bd, "DELETE FROM users WHERE entity_id IN (?, ?)", entityAId, entityBId)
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
