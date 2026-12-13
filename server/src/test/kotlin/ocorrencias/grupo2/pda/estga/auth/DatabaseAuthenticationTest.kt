package ocorrencias.grupo2.pda.estga.auth

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.junit.Assume.assumeTrue
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DatabaseAuthenticationTest {

    companion object {
        private const val PASSWORD = "IntegrationPassword123!"

        private val passwordHash =
            PasswordHasher.hash(PASSWORD)
    }

    private val jwtService = JwtService(
        secret = "test-secret-for-database-authentication",
        issuer = "incidents-api",
        audience = "incidents-app"
    )

    private data class TestAccounts(
        val citizenId: Int,
        val citizenEmail: String,
        val technicianId: Int,
        val technicianEmail: String,
        val managerId: Int,
        val managerEmail: String,
        val entityId: Int
    )

    /**
     * Loads the database configuration only when database
     * authentication integration tests are explicitly enabled.
     */
    private fun loadTestConfig(): DbConfig {

        assumeTrue(
            "Database authentication integration tests are disabled.",
            System.getenv("PDA_AUTH_DB_TESTS") == "true"
        )

        val config = DbConfig.load()

        require(
            config.url ==
                "jdbc:postgresql://127.0.0.1:5433/pda_local"
        ) {
            "Authentication integration tests require the local PDA database."
        }

        return config.copy(schema = "teste")
    }

    /**
     * Executes a database write using a prepared statement.
     */
    private fun executeUpdate(
        config: DbConfig,
        sql: String,
        vararg params: Any?
    ) {
        config.openConnection().use { connection ->

            connection.prepareStatement(sql).use { statement ->

                params.forEachIndexed { index, value ->
                    statement.setObject(index + 1, value)
                }

                statement.executeUpdate()
            }
        }
    }

    /**
     * Creates independent test accounts using unique email addresses.
     */
    private suspend fun createTestAccounts(
        bd: BaseDados
    ): TestAccounts {

        val suffix = UUID.randomUUID().toString()

        return bd.transacao {

            val entityId = executarSelect(
                """
                INSERT INTO entity (name, is_blocked)
                VALUES (?, false)
                RETURNING id
                """.trimIndent(),
                "Auth Test Entity $suffix"
            ) { rs ->
                rs.getInt("id")
            }.single()

            val citizenEmail =
                "citizen-$suffix@example.com"

            val technicianEmail =
                "technician-$suffix@example.com"

            val managerEmail =
                "manager-$suffix@example.com"

            val citizenId = executarSelect(
                """
                INSERT INTO users (
                    name,
                    email,
                    password,
                    entity_id,
                    role_id
                )
                VALUES (
                    ?, ?, ?, NULL,
                    (SELECT id FROM roles WHERE role = ?)
                )
                RETURNING id
                """.trimIndent(),
                "Integration Citizen",
                citizenEmail,
                passwordHash,
                Roles.CITIZEN
            ) { rs ->
                rs.getInt("id")
            }.single()

            val technicianId = executarSelect(
                """
                INSERT INTO users (
                    name,
                    email,
                    password,
                    entity_id,
                    role_id
                )
                VALUES (
                    ?, ?, ?, ?,
                    (SELECT id FROM roles WHERE role = ?)
                )
                RETURNING id
                """.trimIndent(),
                "Integration Technician",
                technicianEmail,
                passwordHash,
                entityId,
                Roles.TECHNICIAN
            ) { rs ->
                rs.getInt("id")
            }.single()

            val managerId = executarSelect(
                """
                INSERT INTO users (
                    name,
                    email,
                    password,
                    entity_id,
                    role_id
                )
                VALUES (
                    ?, ?, ?, ?,
                    (SELECT id FROM roles WHERE role = ?)
                )
                RETURNING id
                """.trimIndent(),
                "Integration Manager",
                managerEmail,
                passwordHash,
                entityId,
                Roles.ENTITY_MANAGER
            ) { rs ->
                rs.getInt("id")
            }.single()

            TestAccounts(
                citizenId = citizenId,
                citizenEmail = citizenEmail,
                technicianId = technicianId,
                technicianEmail = technicianEmail,
                managerId = managerId,
                managerEmail = managerEmail,
                entityId = entityId
            )
        }
    }

    /**
     * Removes only the records created by the current test.
     */
    private fun cleanup(
        config: DbConfig,
        accounts: TestAccounts
    ) {

        executeUpdate(
            config,
            """
            DELETE FROM users
            WHERE id IN (?, ?, ?)
            """.trimIndent(),
            accounts.citizenId,
            accounts.technicianId,
            accounts.managerId
        )

        executeUpdate(
            config,
            "DELETE FROM entity WHERE id = ?",
            accounts.entityId
        )
    }

    /**
     * Initializes the application with real database dependencies.
     */
    private fun databaseTest(
        block: suspend ApplicationTestBuilder.(
            DbConfig,
            TestAccounts
        ) -> Unit
    ) {

        val config = loadTestConfig()

        BaseDados.ligar(
            config,
            maximoLigacoes = 4
        ).use { bd ->

            val accounts = runBlocking {

                Migracoes.migrar(bd)

                val functionExists = bd.executarSelect(
                    """
                    SELECT to_regprocedure(
                        'fn_conta_ativa(integer)'
                    ) IS NOT NULL
                    """.trimIndent()
                ) { rs ->
                    rs.getBoolean(1)
                }.single()

                assertTrue(
                    functionExists,
                    "Required function fn_conta_ativa(integer) is missing."
                )

                createTestAccounts(bd)
            }

            try {

                testApplication {

                    application {

                        module(
                            bd = bd,
                            jwtService = jwtService,
                            accountsRepository = AccountsRepository(bd)
                        )

                        routing {

                            authenticate("jwt") {

                                get("/test/protected") {
                                    call.respondText(
                                        call.user().userId.toString()
                                    )
                                }
                            }

                            authenticate("jwt", optional = true) {

                                get("/test/optional") {
                                    call.respondText(
                                        call.userOrNull()
                                            ?.userId
                                            ?.toString()
                                            ?: "Guest"
                                    )
                                }
                            }

                            requireRole(Roles.TECHNICIAN) {

                                get("/test/technician") {
                                    call.respondText("Technician")
                                }
                            }

                            requireRole(Roles.ENTITY_MANAGER) {

                                get("/test/entity") {
                                    call.respondText("Entity manager")
                                }
                            }
                        }
                    }

                    block(config, accounts)
                }

            } finally {

                cleanup(config, accounts)
            }
        }
    }

    /**
     * Authenticates through the real HTTP login endpoint.
     */
    private suspend fun ApplicationTestBuilder.login(
        email: String
    ): LoginResponse {

        val response = client.post("/contas/sessao") {

            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = email,
                        password = PASSWORD
                    )
                )
            )
        }

        assertEquals(
            HttpStatusCode.OK,
            response.status
        )

        return Json.decodeFromString<LoginResponse>(
            response.bodyAsText()
        )
    }

    private suspend fun assertForbidden(
        response: HttpResponse,
        expectedError: String = "CONTA_BLOQUEADA"
    ) {

        assertEquals(
            HttpStatusCode.Forbidden,
            response.status
        )

        val error = Json.decodeFromString<ErroApi>(
            response.bodyAsText()
        )

        assertEquals(
            expectedError,
            error.codigoErro
        )
    }

    @Test
    fun activeAccountCanAccessProtectedEndpoint() =
        databaseTest { _, accounts ->

            val login = login(accounts.citizenEmail)

            val response = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertEquals(
                HttpStatusCode.OK,
                response.status
            )

            assertEquals(
                accounts.citizenId.toString(),
                response.bodyAsText()
            )
        }

    @Test
    fun missingTokenIsRejected() =
        databaseTest { _, _ ->

            val response = client.get("/test/protected")

            assertEquals(
                HttpStatusCode.Unauthorized,
                response.status
            )
        }

    @Test
    fun invalidTokenIsRejected() =
        databaseTest { _, _ ->

            val response = client.get("/test/protected") {
                bearerAuth("invalid-token")
            }

            assertEquals(
                HttpStatusCode.Unauthorized,
                response.status
            )
        }

    @Test
    fun blockingAccountImmediatelyRevokesAccess() =
        databaseTest { config, accounts ->

            val login = login(accounts.citizenEmail)

            val before = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertEquals(HttpStatusCode.OK, before.status)

            executeUpdate(
                config,
                "UPDATE users SET is_blocked = true WHERE id = ?",
                accounts.citizenId
            )

            val after = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertForbidden(after)
        }

    @Test
    fun deletingAccountImmediatelyRevokesAccess() =
        databaseTest { config, accounts ->

            val login = login(accounts.citizenEmail)

            val before = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertEquals(HttpStatusCode.OK, before.status)

            executeUpdate(
                config,
                "UPDATE users SET is_deleted = true WHERE id = ?",
                accounts.citizenId
            )

            val after = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertForbidden(after)
        }

    @Test
    fun blockingEntityImmediatelyRevokesMemberAccess() =
        databaseTest { config, accounts ->

            val technician = login(accounts.technicianEmail)
            val manager = login(accounts.managerEmail)

            val technicianBefore =
                client.get("/test/technician") {
                    bearerAuth(technician.token)
                }

            val managerBefore =
                client.get("/test/entity") {
                    bearerAuth(manager.token)
                }

            assertEquals(
                HttpStatusCode.OK,
                technicianBefore.status
            )

            assertEquals(
                HttpStatusCode.OK,
                managerBefore.status
            )

            executeUpdate(
                config,
                "UPDATE entity SET is_blocked = true WHERE id = ?",
                accounts.entityId
            )

            val technicianAfter =
                client.get("/test/technician") {
                    bearerAuth(technician.token)
                }

            val managerAfter =
                client.get("/test/entity") {
                    bearerAuth(manager.token)
                }

            assertForbidden(technicianAfter)
            assertForbidden(managerAfter)
        }

    @Test
    fun optionalAuthenticationRejectsBlockedAccount() =
        databaseTest { config, accounts ->

            val login = login(accounts.citizenEmail)

            val before = client.get("/test/optional") {
                bearerAuth(login.token)
            }

            assertEquals(HttpStatusCode.OK, before.status)

            executeUpdate(
                config,
                "UPDATE users SET is_blocked = true WHERE id = ?",
                accounts.citizenId
            )

            val after = client.get("/test/optional") {
                bearerAuth(login.token)
            }

            assertForbidden(after)

            val guest = client.get("/test/optional")

            assertEquals(HttpStatusCode.OK, guest.status)
            assertEquals("Guest", guest.bodyAsText())
        }

    @Test
    fun roleChangesTakeEffectImmediately() =
        databaseTest { config, accounts ->

            val login = login(accounts.technicianEmail)

            val before = client.get("/test/technician") {
                bearerAuth(login.token)
            }

            assertEquals(HttpStatusCode.OK, before.status)

            executeUpdate(
                config,
                """
                UPDATE users
                SET role_id = (
                    SELECT id FROM roles WHERE role = ?
                )
                WHERE id = ?
                """.trimIndent(),
                Roles.ENTITY_MANAGER,
                accounts.technicianId
            )

            val previousRole =
                client.get("/test/technician") {
                    bearerAuth(login.token)
                }

            assertForbidden(
                previousRole,
                "ACESSO_NEGADO"
            )

            val newRole = client.get("/test/entity") {
                bearerAuth(login.token)
            }

            assertEquals(
                HttpStatusCode.OK,
                newRole.status
            )
        }

    @Test
    fun restoringAccountRestoresAccess() =
        databaseTest { config, accounts ->

            val login = login(accounts.citizenEmail)

            executeUpdate(
                config,
                "UPDATE users SET is_blocked = true WHERE id = ?",
                accounts.citizenId
            )

            val blocked = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertForbidden(blocked)

            executeUpdate(
                config,
                "UPDATE users SET is_blocked = false WHERE id = ?",
                accounts.citizenId
            )

            val restored = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertEquals(
                HttpStatusCode.OK,
                restored.status
            )
        }

    @Test
    fun blockingEntityDoesNotAffectUnrelatedCitizen() =
        databaseTest { config, accounts ->

            val login = login(accounts.citizenEmail)

            executeUpdate(
                config,
                "UPDATE entity SET is_blocked = true WHERE id = ?",
                accounts.entityId
            )

            val response = client.get("/test/protected") {
                bearerAuth(login.token)
            }

            assertEquals(
                HttpStatusCode.OK,
                response.status
            )
        }
}
