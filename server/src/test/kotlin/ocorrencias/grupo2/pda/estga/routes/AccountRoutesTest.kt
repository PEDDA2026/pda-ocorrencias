package ocorrencias.grupo2.pda.estga.routes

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
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.ChangePasswordRequest
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.UpdateProfileRequest
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.bd.LoginAccount
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.AccountProfileRepository
import ocorrencias.grupo2.pda.estga.repositories.LoginAccountLookup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountRoutesTest {

    companion object {
        private const val INITIAL_PASSWORD = "InitialPassword123!"
        private val initialHash = PasswordHasher.hash(INITIAL_PASSWORD)
    }

    private data class FakeUser(
        val id: Int,
        var name: String,
        var email: String,
        val role: String,
        var passwordHash: String?,
        var isDeleted: Boolean = false,
    )

    private val jwtService = JwtService(
        secret = "test-secret-for-account-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val users = mutableMapOf(
        1 to FakeUser(
            id = 1,
            name = "Maria Silva",
            email = "maria@example.pt",
            role = Roles.CITIZEN,
            passwordHash = initialHash,
        ),
        2 to FakeUser(
            id = 2,
            name = "Carlos Gestor",
            email = "carlos@example.pt",
            role = Roles.ENTITY_MANAGER,
            passwordHash = initialHash,
        ),
    )

    private var updateProfileCalls = 0
    private var getPasswordHashCalls = 0
    private var changePasswordCalls = 0
    private var deleteAccountCalls = 0

    private val accountAuthLookup = AccountAuthLookup { userId ->
        users[userId]?.let { user ->
            AccountAuthData(
                accountId = user.id,
                role = user.role,
                entityId = null,
                isActive = !user.isDeleted,
            )
        }
    }

    private val repository = object : AccountProfileRepository {
        override suspend fun getProfile(userId: Int): AuthUserResponse? =
            users[userId]?.takeIf { !it.isDeleted }?.let {
                AuthUserResponse(it.id, it.name, it.email, it.role)
            }

        override suspend fun getPasswordHash(userId: Int): String? {
            getPasswordHashCalls++
            return users[userId]?.takeIf { !it.isDeleted }?.passwordHash
        }

        override suspend fun updateProfile(
            userId: Int,
            name: String,
            email: String,
        ): AuthUserResponse {
            updateProfileCalls++
            val user = users[userId]?.takeIf { !it.isDeleted }
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Conta não encontrada.")

            val normalizedEmail = email.trim().lowercase()
            if (users.values.any { it.id != userId && it.email.equals(normalizedEmail, ignoreCase = true) }) {
                throw ErroNegocio(HttpStatusCode.Conflict, "Já existe uma conta registada com este email.")
            }

            user.name = name
            user.email = normalizedEmail
            return AuthUserResponse(user.id, user.name, user.email, user.role)
        }

        override suspend fun changePassword(userId: Int, passwordHash: String) {
            changePasswordCalls++
            val user = users[userId]?.takeIf { !it.isDeleted }
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Conta não encontrada.")
            user.passwordHash = passwordHash
        }

        override suspend fun deleteAccount(userId: Int) {
            deleteAccountCalls++
            val user = users[userId]?.takeIf { !it.isDeleted }
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Conta não encontrada.")
            user.name = "Utilizador apagado"
            user.email = "apagado-$userId@pda.invalid"
            user.passwordHash = null
            user.isDeleted = true
        }
    }

    private val authService = AuthService(
        loginAccountLookup = LoginAccountLookup { email ->
            users.values.firstOrNull { it.email.equals(email, ignoreCase = true) }?.let {
                LoginAccount(it.id, it.name, it.email, it.passwordHash)
            }
        },
        accountsRepository = accountAuthLookup,
        jwtService = jwtService,
    )

    private fun accountTest(
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountAuthLookup,
                accountProfileRepository = repository,
            )
            routing {
                authRoutes(authService)
            }
        }
        block()
    }

    @Test
    fun unauthenticatedRequestsAreRejected() = accountTest {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/contas/eu").status)
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.patch("/contas/eu") {
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(UpdateProfileRequest("Novo", "novo@example.pt")))
            }.status,
        )
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.put("/contas/eu/password") {
                contentType(ContentType.Application.Json)
                setBody(Json.encodeToString(ChangePasswordRequest(INITIAL_PASSWORD, "NovaPassword123!")))
            }.status,
        )
        assertEquals(HttpStatusCode.Unauthorized, client.delete("/contas/eu").status)
    }

    @Test
    fun getProfileReturnsAuthenticatedUser() = accountTest {
        val token = jwtService.generateToken(1)

        val response = client.get("/contas/eu") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val profile = Json.decodeFromString<AuthUserResponse>(response.bodyAsText())
        assertEquals(1, profile.id)
        assertEquals("Maria Silva", profile.name)
        assertEquals("maria@example.pt", profile.email)
        assertEquals(Roles.CITIZEN, profile.role)
    }

    @Test
    fun updateProfileNormalizesAndPersistsChanges() = accountTest {
        val token = jwtService.generateToken(1)

        val response = client.patch("/contas/eu") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    UpdateProfileRequest(
                        name = "  Maria Nova  ",
                        email = "  Maria.Nova@Example.PT ",
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val updated = Json.decodeFromString<AuthUserResponse>(response.bodyAsText())
        assertEquals("Maria Nova", updated.name)
        assertEquals("maria.nova@example.pt", updated.email)
        assertEquals(1, updateProfileCalls)
    }

    @Test
    fun updateProfileToAnotherUsersEmailReturnsConflict() = accountTest {
        val token = jwtService.generateToken(1)

        val response = client.patch("/contas/eu") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    UpdateProfileRequest(
                        name = "Maria Silva",
                        email = "CARLOS@EXAMPLE.PT",
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.Conflict, response.status)
    }

    @Test
    fun updateProfileWithInvalidDataReturnsBadRequestWithoutCallingRepository() = accountTest {
        val token = jwtService.generateToken(1)

        val invalidEmail = client.patch("/contas/eu") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(UpdateProfileRequest("Maria", "invalido")))
        }
        assertEquals(HttpStatusCode.BadRequest, invalidEmail.status)

        val blankName = client.patch("/contas/eu") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(UpdateProfileRequest("   ", "maria@example.pt")))
        }
        assertEquals(HttpStatusCode.BadRequest, blankName.status)
        assertEquals(0, updateProfileCalls)
    }

    @Test
    fun changePasswordSucceedsWhenCurrentPasswordMatches() = accountTest {
        val token = jwtService.generateToken(1)
        val newPassword = "NovaPasswordSegura123!"

        val response = client.put("/contas/eu/password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    ChangePasswordRequest(
                        currentPassword = INITIAL_PASSWORD,
                        newPassword = newPassword,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(1, changePasswordCalls)
        val updatedHash = users.getValue(1).passwordHash
        assertNotNull(updatedHash)
        assertTrue(PasswordHasher.verify(newPassword, updatedHash))
    }

    @Test
    fun changePasswordWithWrongCurrentPasswordReturnsForbiddenWithoutUpdating() = accountTest {
        val token = jwtService.generateToken(1)

        val response = client.put("/contas/eu/password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    ChangePasswordRequest(
                        currentPassword = "WrongPassword123!",
                        newPassword = "NovaPassword123!",
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals(0, changePasswordCalls)
    }

    @Test
    fun changePasswordWithShortNewPasswordReturnsBadRequestWithoutCallingRepository() = accountTest {
        val token = jwtService.generateToken(1)

        val response = client.put("/contas/eu/password") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    ChangePasswordRequest(
                        currentPassword = INITIAL_PASSWORD,
                        newPassword = "1234567",
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(0, getPasswordHashCalls)
        assertEquals(0, changePasswordCalls)
    }

    @Test
    fun deleteAccountAnonymizesRevokesTokenAndPreventsLogin() = accountTest {
        val token = jwtService.generateToken(1)

        val deleteResponse = client.delete("/contas/eu") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.NoContent, deleteResponse.status)
        assertEquals(1, deleteAccountCalls)
        assertEquals("Utilizador apagado", users.getValue(1).name)
        assertEquals("apagado-1@pda.invalid", users.getValue(1).email)
        assertNull(users.getValue(1).passwordHash)
        assertTrue(users.getValue(1).isDeleted)

        // Token still valid cryptographically is now rejected with 403 CONTA_BLOQUEADA
        val afterDelete = client.get("/contas/eu") {
            bearerAuth(token)
        }
        assertEquals(HttpStatusCode.Forbidden, afterDelete.status)
        val forbiddenError = Json.decodeFromString<ErroApi>(afterDelete.bodyAsText())
        assertEquals("CONTA_BLOQUEADA", forbiddenError.codigoErro)

        // Login with old email returns generic 401
        val loginOldEmail = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(LoginRequest("maria@example.pt", INITIAL_PASSWORD)))
        }
        assertEquals(HttpStatusCode.Unauthorized, loginOldEmail.status)

        // Login with anonymized email (passwordHash = null) also returns generic 401, never 500
        val loginAnonymized = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(LoginRequest("apagado-1@pda.invalid", INITIAL_PASSWORD)))
        }
        assertEquals(HttpStatusCode.Unauthorized, loginAnonymized.status)
    }
}
