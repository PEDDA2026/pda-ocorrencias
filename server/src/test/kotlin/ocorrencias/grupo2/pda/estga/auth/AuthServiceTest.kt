package ocorrencias.grupo2.pda.estga.auth

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.bd.LoginAccount
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.CitizenRegistrar
import ocorrencias.grupo2.pda.estga.repositories.LoginAccountLookup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AuthServiceTest {

    companion object {
        private const val PASSWORD = "SecurePassword123!"

        private val passwordHash =
            PasswordHasher.hash(PASSWORD)
    }

    private val jwtService = JwtService(
        secret = "test-secret-for-login",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val loginAccounts = mapOf(
        "citizen@example.com" to LoginAccount(
            id = 1,
            name = "Test Citizen",
            email = "citizen@example.com",
            passwordHash = passwordHash,
        ),
        "technician@example.com" to LoginAccount(
            id = 2,
            name = "Test Technician",
            email = "technician@example.com",
            passwordHash = passwordHash,
        ),
        "blocked@example.com" to LoginAccount(
            id = 3,
            name = "Blocked User",
            email = "blocked@example.com",
            passwordHash = passwordHash,
        ),
    )

    private val accounts = mutableMapOf(
        1 to AccountAuthData(
            accountId = 1,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = true,
        ),
        2 to AccountAuthData(
            accountId = 2,
            role = Roles.TECHNICIAN,
            entityId = 10,
            isActive = true,
        ),
        3 to AccountAuthData(
            accountId = 3,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = false,
        ),
    )

    private var lastRegisteredHash: String? = null
    private var registerCalls = 0

    private val authService = AuthService(
        loginAccountLookup = LoginAccountLookup { email ->
            loginAccounts[email]
        },
        accountsRepository = AccountAuthLookup { accountId ->
            accounts[accountId]
        },
        jwtService = jwtService,
        citizenRegistrar = CitizenRegistrar { name, email, hash ->
            registerCalls++
            lastRegisteredHash = hash
            AuthUserResponse(
                id = 42,
                name = name,
                email = email,
                role = Roles.CITIZEN,
            )
        },
    )

    @Test
    fun validCredentialsReturnToken() = runBlocking {
        val response = authService.login(
            email = "citizen@example.com",
            password = PASSWORD,
        )

        assertTrue(response.token.isNotBlank())
        assertEquals("Bearer", response.tokenType)
        assertEquals(3600L, response.expiresIn)
        assertEquals(1, response.user.id)
        assertEquals("Test Citizen", response.user.name)
        assertEquals("citizen@example.com", response.user.email)
        assertEquals(Roles.CITIZEN, response.user.role)
    }

    @Test
    fun generatedTokenContainsCorrectIdentity() = runBlocking {
        val response = authService.login(
            email = "citizen@example.com",
            password = PASSWORD,
        )

        val decodedToken =
            jwtService.verifier.verify(response.token)

        assertEquals("1", decodedToken.subject)
    }

    @Test
    fun incorrectPasswordIsRejected() = runBlocking {
        assertFailsWith<InvalidCredentialsException> {
            authService.login(
                email = "citizen@example.com",
                password = "wrong-password",
            )
        }

        Unit
    }

    @Test
    fun unknownEmailIsRejected() = runBlocking {
        assertFailsWith<InvalidCredentialsException> {
            authService.login(
                email = "unknown@example.com",
                password = PASSWORD,
            )
        }

        Unit
    }

    @Test
    fun blockedAccountIsRejected() = runBlocking {
        assertFailsWith<AccountBlockedException> {
            authService.login(
                email = "blocked@example.com",
                password = PASSWORD,
            )
        }

        Unit
    }

    @Test
    fun blockedAccountWithIncorrectPasswordReturnsInvalidCredentials() =
        runBlocking {
            assertFailsWith<InvalidCredentialsException> {
                authService.login(
                    email = "blocked@example.com",
                    password = "wrong-password",
                )
            }

            Unit
        }

    @Test
    fun emailIsNormalizedBeforeLookup() = runBlocking {
        val response = authService.login(
            email = "  CITIZEN@EXAMPLE.COM  ",
            password = PASSWORD,
        )

        assertEquals(1, response.user.id)
    }

    @Test
    fun technicianReceivesCorrectRole() = runBlocking {
        val response = authService.login(
            email = "technician@example.com",
            password = PASSWORD,
        )

        assertEquals(Roles.TECHNICIAN, response.user.role)
    }

    @Test
    fun missingAuthorizationDataPreventsLogin() = runBlocking {
        accounts.remove(1)

        assertFailsWith<AccountBlockedException> {
            authService.login(
                email = "citizen@example.com",
                password = PASSWORD,
            )
        }

        Unit
    }

    @Test
    fun newlyBlockedAccountCannotLogin() = runBlocking {
        accounts[1] = accounts.getValue(1).copy(
            isActive = false
        )

        assertFailsWith<AccountBlockedException> {
            authService.login(
                email = "citizen@example.com",
                password = PASSWORD,
            )
        }

        Unit
    }

    @Test
    fun registerHashesPasswordAndIssuesJwt() = runBlocking {
        val response = authService.register(
            name = "  João Costa  ",
            email = "  Joao@Example.PT ",
            password = PASSWORD,
        )

        assertEquals(1, registerCalls)
        assertNotEquals(PASSWORD, lastRegisteredHash)
        assertTrue(PasswordHasher.verify(PASSWORD, lastRegisteredHash!!))
        assertEquals(42, response.user.id)
        assertEquals("João Costa", response.user.name)
        assertEquals("joao@example.pt", response.user.email)
        assertEquals(Roles.CITIZEN, response.user.role)
        assertEquals("42", jwtService.verifier.verify(response.token).subject)
    }

    @Test
    fun registerRejectsShortPasswordBeforeCallingDatabase() = runBlocking {
        val error = assertFailsWith<ErroNegocio> {
            authService.register(
                name = "João Costa",
                email = "joao@example.pt",
                password = "short",
            )
        }

        assertEquals(HttpStatusCode.BadRequest, error.codigoHttp)
        assertEquals(0, registerCalls)
    }

    @Test
    fun registerRejectsPasswordOver72BytesBeforeCallingDatabase() = runBlocking {
        val error = assertFailsWith<ErroNegocio> {
            authService.register(
                name = "João Costa",
                email = "joao@example.pt",
                password = "a".repeat(73),
            )
        }

        assertEquals(HttpStatusCode.BadRequest, error.codigoHttp)
        assertEquals(0, registerCalls)
    }
}