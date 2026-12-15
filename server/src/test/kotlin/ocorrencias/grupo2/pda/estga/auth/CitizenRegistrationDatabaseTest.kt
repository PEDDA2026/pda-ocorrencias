package ocorrencias.grupo2.pda.estga.auth

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.registerUser
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CitizenRegistrationDatabaseTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-citizen-registration",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    @Test
    fun registerCitizenReturnsCreatedWithWorkingSessionAndAllowsLogin() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val email = "registo.${UUID.randomUUID()}@example.pt"
        val password = "SecurePassword123!"

        try {
            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                    routing {
                        authenticate("jwt") {
                            get("/test/protected") {
                                call.respondText("${call.user().userId}:${call.user().role}")
                            }
                        }
                    }
                }

                val registerResponse = client.post("/contas") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            RegisterRequest(
                                name = "Cidadão Teste",
                                email = email.uppercase(),
                                password = password,
                            )
                        )
                    )
                }

                assertEquals(HttpStatusCode.Created, registerResponse.status)
                val registered = Json.decodeFromString<LoginResponse>(registerResponse.bodyAsText())
                assertTrue(registered.token.isNotBlank())
                assertEquals("Cidadão Teste", registered.user.name)
                assertEquals(email.lowercase(), registered.user.email)
                assertEquals(Roles.CITIZEN, registered.user.role)

                val protectedResponse = client.get("/test/protected") {
                    bearerAuth(registered.token)
                }
                assertEquals(HttpStatusCode.OK, protectedResponse.status)
                assertEquals("${registered.user.id}:${Roles.CITIZEN}", protectedResponse.bodyAsText())

                val loginResponse = client.post("/contas/sessao") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            LoginRequest(
                                email = email,
                                password = password,
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.OK, loginResponse.status)
                val loggedIn = Json.decodeFromString<LoginResponse>(loginResponse.bodyAsText())
                assertEquals(registered.user.id, loggedIn.user.id)
            }
        } finally {
            deleteUserByEmail(config, email)
        }
    }

    @Test
    fun duplicateEmailWithDifferentCaseRaisesPD409AndHttpConflict() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val suffix = UUID.randomUUID()
        val upperEmail = "A.$suffix@x.pt"
        val lowerEmail = "a.$suffix@x.pt"
        val password = "SecurePassword123!"

        try {
            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                }

                val first = client.post("/contas") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            RegisterRequest(
                                name = "Primeiro",
                                email = upperEmail,
                                password = password,
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.Created, first.status)

                val duplicateHttp = client.post("/contas") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            RegisterRequest(
                                name = "Segundo",
                                email = lowerEmail,
                                password = password,
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.Conflict, duplicateHttp.status)
            }

            val sqlError = assertFailsWith<PSQLException> {
                bd.registerUser(
                    name = "Direto",
                    email = upperEmail,
                    passwordHash = PasswordHasher.hash(password),
                )
            }
            assertEquals("PD409", sqlError.sqlState)
        } finally {
            deleteUserByEmail(config, lowerEmail)
        }
    }

    @Test
    fun shortPasswordReturnsBadRequestWithoutPersistingUser() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val email = "curta.${UUID.randomUUID()}@example.pt"

        try {
            testApplication {
                application {
                    module(
                        versaoEsquema = 1,
                        bd = bd,
                        jwtService = jwtService,
                        accountsRepository = AccountsRepository(bd),
                    )
                }

                val response = client.post("/contas") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            RegisterRequest(
                                name = "Curta",
                                email = email,
                                password = "1234567",
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.BadRequest, response.status)
            }

            val count = bd.executarSelect(
                "SELECT COUNT(*) FROM users WHERE lower(email) = ?",
                email.lowercase(),
            ) { rs -> rs.getInt(1) }.single()
            assertEquals(0, count)
        } finally {
            deleteUserByEmail(config, email)
        }
    }

    @Test
    fun prRegisterUserRejectsInvalidNameAndEmailWithPD400() = withTestDb { bd, _ ->
        Migracoes.migrar(bd)
        val hash = PasswordHasher.hash("SecurePassword123!")

        val blankNameError = assertFailsWith<PSQLException> {
            bd.registerUser(
                name = "   ",
                email = "valido.${UUID.randomUUID()}@example.pt",
                passwordHash = hash,
            )
        }
        assertEquals("PD400", blankNameError.sqlState)

        val invalidEmailError = assertFailsWith<PSQLException> {
            bd.registerUser(
                name = "Nome Válido",
                email = "email-sem-arroba",
                passwordHash = hash,
            )
        }
        assertEquals("PD400", invalidEmailError.sqlState)

        val blankEmailError = assertFailsWith<PSQLException> {
            bd.registerUser(
                name = "Nome Válido",
                email = "   ",
                passwordHash = hash,
            )
        }
        assertEquals("PD400", blankEmailError.sqlState)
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

    private fun withTestDb(block: suspend (BaseDados, DbConfig) -> Unit) {
        val config = loadAvailableTestConfig()
        BaseDados.ligar(config, maximoLigacoes = 4).use { bd ->
            runBlocking {
                block(bd, config)
            }
        }
    }

    private fun deleteUserByEmail(config: DbConfig, email: String) {
        config.openConnection().use { conn ->
            conn.prepareStatement("DELETE FROM users WHERE lower(email) = ?").use { stmt ->
                stmt.setString(1, email.lowercase())
                stmt.executeUpdate()
            }
        }
    }
}
