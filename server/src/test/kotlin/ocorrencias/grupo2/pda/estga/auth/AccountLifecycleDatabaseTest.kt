package ocorrencias.grupo2.pda.estga.auth

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.ChangePasswordRequest
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.api.UpdateProfileRequest
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.saveDevice
import ocorrencias.grupo2.pda.estga.bd.updateProfile
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import org.junit.Assume.assumeTrue
import org.postgresql.util.PSQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountLifecycleDatabaseTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-account-lifecycle",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    @Test
    fun profileReadUpdateAndDuplicateEmailPD409() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val suffix = UUID.randomUUID()
        val emailA = "perfil.a.$suffix@example.pt"
        val updatedEmailA = "perfil.a.novo.$suffix@example.pt"
        val emailB = "perfil.b.$suffix@example.pt"
        val password = "SecurePassword123!"
        val createdIds = mutableListOf<Int>()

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

                val regA = register(client, "Utilizador A", emailA, password)
                val regB = register(client, "Utilizador B", emailB, password)
                createdIds += listOf(regA.user.id, regB.user.id)

                val getRes = client.get("/contas/eu") { bearerAuth(regA.token) }
                assertEquals(HttpStatusCode.OK, getRes.status)
                val profileA = Json.decodeFromString<AuthUserResponse>(getRes.bodyAsText())
                assertEquals("Utilizador A", profileA.name)
                assertEquals(emailA, profileA.email)

                val patchRes = client.patch("/contas/eu") {
                    bearerAuth(regA.token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            UpdateProfileRequest(
                                name = "Utilizador A Editado",
                                email = updatedEmailA.uppercase(),
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.OK, patchRes.status)
                val updated = Json.decodeFromString<AuthUserResponse>(patchRes.bodyAsText())
                assertEquals("Utilizador A Editado", updated.name)
                assertEquals(updatedEmailA, updated.email)

                // Keeping own email with different case succeeds
                val sameEmailRes = client.patch("/contas/eu") {
                    bearerAuth(regA.token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            UpdateProfileRequest(
                                name = "Utilizador A Final",
                                email = updatedEmailA.uppercase(),
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.OK, sameEmailRes.status)

                // Changing to B's email returns 409
                val conflictRes = client.patch("/contas/eu") {
                    bearerAuth(regA.token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            UpdateProfileRequest(
                                name = "Utilizador A Final",
                                email = emailB.uppercase(),
                            )
                        )
                    )
                }
                assertEquals(HttpStatusCode.Conflict, conflictRes.status)

                // Direct DB call raises PD409
                val sqlError = assertFailsWith<PSQLException> {
                    bd.updateProfile(regA.user.id, "Utilizador A", emailB.uppercase())
                }
                assertEquals("PD409", sqlError.sqlState)
            }
        } finally {
            cleanupUsers(config, createdIds)
        }
    }

    @Test
    fun changePasswordValidatesCurrentAndLengthAndUpdatesLogin() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val email = "password.${UUID.randomUUID()}@example.pt"
        val oldPassword = "OldPassword123!"
        val newPassword = "NewPassword456!"
        val createdIds = mutableListOf<Int>()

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

                val reg = register(client, "Troca Pass", email, oldPassword)
                createdIds += reg.user.id

                // Wrong current password → 403
                val wrongCurrent = client.put("/contas/eu/password") {
                    bearerAuth(reg.token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            ChangePasswordRequest("Errada123!", newPassword)
                        )
                    )
                }
                assertEquals(HttpStatusCode.Forbidden, wrongCurrent.status)

                // Short new password → 400
                val shortNew = client.put("/contas/eu/password") {
                    bearerAuth(reg.token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            ChangePasswordRequest(oldPassword, "1234567")
                        )
                    )
                }
                assertEquals(HttpStatusCode.BadRequest, shortNew.status)

                // Valid password change → 204
                val ok = client.put("/contas/eu/password") {
                    bearerAuth(reg.token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            ChangePasswordRequest(oldPassword, newPassword)
                        )
                    )
                }
                assertEquals(HttpStatusCode.NoContent, ok.status)

                // Old password no longer works
                val oldLogin = client.post("/contas/sessao") {
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(LoginRequest(email, oldPassword)))
                }
                assertEquals(HttpStatusCode.Unauthorized, oldLogin.status)

                // New password works
                val newLogin = client.post("/contas/sessao") {
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(LoginRequest(email, newPassword)))
                }
                assertEquals(HttpStatusCode.OK, newLogin.status)
            }
        } finally {
            cleanupUsers(config, createdIds)
        }
    }

    @Test
    fun deleteAccountAnonymizesKeepsIncidentsAndDeletesAlertsAndDevices() = withTestDb { bd, config ->
        Migracoes.migrar(bd)
        val suffix = UUID.randomUUID()
        val email = "apagar.$suffix@example.pt"
        val password = "DeletePassword123!"
        val createdIds = mutableListOf<Int>()
        var incidentId: Int? = null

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

                val reg = register(client, "Cidadão A Apagar", email, password)
                val userId = reg.user.id
                createdIds += userId

                // Seed an alert area, a push device, and an incident authored by this user
                val freguesiaId = bd.executarSelect(
                    "SELECT id FROM freguesia ORDER BY id LIMIT 1"
                ) { rs -> rs.getString(1) }.single()

                val stateId = bd.executarSelect(
                    "SELECT id FROM state WHERE state = 'REPORTADA'"
                ) { rs -> rs.getInt(1) }.single()

                config.openConnection().use { conn ->
                    conn.prepareStatement(
                        "INSERT INTO notification_place (user_id, freguesia) VALUES (?, ?)"
                    ).use { stmt ->
                        stmt.setInt(1, userId)
                        stmt.setString(2, freguesiaId)
                        stmt.executeUpdate()
                    }
                    conn.prepareStatement(
                        "INSERT INTO notification (user_id, message) VALUES (?, ?)"
                    ).use { stmt ->
                        stmt.setInt(1, userId)
                        stmt.setString(2, "Notificação teste RGPD $suffix")
                        stmt.executeUpdate()
                    }
                }

                bd.saveDevice("install-delete-test-$suffix", userId)

                incidentId = bd.executarSelect(
                    """
                    INSERT INTO incident (title, description, x, y, state_id, reporter_user_id, freguesia_id)
                    VALUES (?, ?, -8.44, 40.57, ?, ?, ?)
                    RETURNING id
                    """.trimIndent(),
                    "Buraco teste RGPD $suffix",
                    "Descrição teste",
                    stateId,
                    userId,
                    freguesiaId,
                ) { rs -> rs.getInt(1) }.single()

                // Delete account
                val deleteRes = client.delete("/contas/eu") {
                    bearerAuth(reg.token)
                }
                assertEquals(HttpStatusCode.NoContent, deleteRes.status)

                // Verify user row is anonymized with NULL password and is_deleted = true
                val userRow = bd.executarSelect(
                    "SELECT name, email, password, is_deleted FROM users WHERE id = ?",
                    userId,
                ) { rs ->
                    listOf(
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("password"),
                        rs.getBoolean("is_deleted"),
                    )
                }.single()

                assertEquals("Utilizador apagado", userRow[0])
                assertEquals("apagado-$userId@pda.invalid", userRow[1])
                assertNull(userRow[2])
                assertEquals(true, userRow[3])

                // Still-valid JWT is rejected with 403 CONTA_BLOQUEADA (fn_conta_ativa)
                val tokenAfterDelete = client.get("/contas/eu") {
                    bearerAuth(reg.token)
                }
                assertEquals(HttpStatusCode.Forbidden, tokenAfterDelete.status)
                val err = Json.decodeFromString<ErroApi>(tokenAfterDelete.bodyAsText())
                assertEquals("CONTA_BLOQUEADA", err.codigoErro)

                // Login with original email or anonymized email fails with 401 (never 500)
                val loginOriginal = client.post("/contas/sessao") {
                    contentType(ContentType.Application.Json)
                    setBody(Json.encodeToString(LoginRequest(email, password)))
                }
                assertEquals(HttpStatusCode.Unauthorized, loginOriginal.status)

                val loginAnonymized = client.post("/contas/sessao") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        Json.encodeToString(
                            LoginRequest("apagado-$userId@pda.invalid", password)
                        )
                    )
                }
                assertEquals(HttpStatusCode.Unauthorized, loginAnonymized.status)

                // Incident remains visible with author "Utilizador apagado"
                val incidentAuthor = bd.executarSelect(
                    """
                    SELECT u.name
                    FROM incident i
                    INNER JOIN users u ON u.id = i.reporter_user_id
                    WHERE i.id = ?
                    """.trimIndent(),
                    incidentId,
                ) { rs -> rs.getString(1) }.single()
                assertEquals("Utilizador apagado", incidentAuthor)

                // Alert areas, notifications, and push devices were removed in the same transaction
                val remainingAlerts = bd.executarSelect(
                    "SELECT COUNT(*) FROM notification_place WHERE user_id = ?",
                    userId,
                ) { rs -> rs.getInt(1) }.single()
                assertEquals(0, remainingAlerts)

                val remainingNotifications = bd.executarSelect(
                    "SELECT COUNT(*) FROM notification WHERE user_id = ?",
                    userId,
                ) { rs -> rs.getInt(1) }.single()
                assertEquals(0, remainingNotifications)

                val remainingDevices = bd.executarSelect(
                    "SELECT COUNT(*) FROM device WHERE user_id = ?",
                    userId,
                ) { rs -> rs.getInt(1) }.single()
                assertEquals(0, remainingDevices)
            }
        } finally {
            incidentId?.let { id ->
                config.openConnection().use { conn ->
                    conn.prepareStatement("DELETE FROM incident WHERE id = ?").use { stmt ->
                        stmt.setInt(1, id)
                        stmt.executeUpdate()
                    }
                }
            }
            cleanupUsers(config, createdIds)
        }
    }

    private suspend fun register(
        client: io.ktor.client.HttpClient,
        name: String,
        email: String,
        password: String,
    ): LoginResponse {
        val response = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(RegisterRequest(name, email, password)))
        }
        assertEquals(HttpStatusCode.Created, response.status)
        val body = Json.decodeFromString<LoginResponse>(response.bodyAsText())
        assertTrue(body.token.isNotBlank())
        return body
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

    private fun cleanupUsers(config: DbConfig, userIds: List<Int>) {
        if (userIds.isEmpty()) return
        config.openConnection().use { conn ->
            conn.prepareStatement("DELETE FROM users WHERE id = ?").use { stmt ->
                for (id in userIds) {
                    stmt.setInt(1, id)
                    stmt.executeUpdate()
                }
            }
        }
    }
}
