package ocorrencias.grupo2.pda.estga.routes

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
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.bd.LoginAccount
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.CitizenRegistrar
import ocorrencias.grupo2.pda.estga.repositories.LoginAccountLookup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthRoutesTest {

    companion object {
        private const val PASSWORD = "SecurePassword123!"

        private val passwordHash =
            PasswordHasher.hash(PASSWORD)
    }

    private val jwtService = JwtService(
        secret = "test-secret-for-login-routes",
        issuer = "incidents-api",
        audience = "incidents-app",
    )

    private val loginAccounts = mutableMapOf(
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

    private var nextUserId = 100
    private var registrarCalls = 0

    private val accountLookup = AccountAuthLookup { accountId ->
        accounts[accountId]
    }

    private val citizenRegistrar = CitizenRegistrar { name, email, hash ->
        registrarCalls++
        val normalizedEmail = email.trim().lowercase()
        if (loginAccounts.containsKey(normalizedEmail)) {
            throw ErroNegocio(
                HttpStatusCode.Conflict,
                "Já existe uma conta registada com este email.",
            )
        }
        val id = nextUserId++
        loginAccounts[normalizedEmail] = LoginAccount(
            id = id,
            name = name,
            email = normalizedEmail,
            passwordHash = hash,
        )
        accounts[id] = AccountAuthData(
            accountId = id,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = true,
        )
        AuthUserResponse(
            id = id,
            name = name,
            email = normalizedEmail,
            role = Roles.CITIZEN,
        )
    }

    private val authService = AuthService(
        loginAccountLookup = LoginAccountLookup { email ->
            loginAccounts[email]
        },
        accountsRepository = accountLookup,
        jwtService = jwtService,
        citizenRegistrar = citizenRegistrar,
    )

    private fun loginTest(
        block: suspend ApplicationTestBuilder.() -> Unit
    ) = testApplication {
        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountLookup,
            )

            routing {
                authRoutes(authService)

                authenticate("jwt") {
                    get("/test/protected") {
                        call.respondText(
                            call.user().userId.toString()
                        )
                    }
                }

                requireRole(Roles.TECHNICIAN) {
                    get("/test/technician") {
                        call.respondText("Technician")
                    }
                }
            }
        }

        block()
    }

    @Test
    fun validCredentialsReturnToken() = loginTest {
        val response = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "citizen@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.OK, response.status)

        val login = Json.decodeFromString<LoginResponse>(
            response.bodyAsText()
        )

        assertTrue(login.token.isNotBlank())
        assertEquals(1, login.user.id)
        assertEquals(Roles.CITIZEN, login.user.role)
        assertEquals(3600L, login.expiresIn)
    }

    @Test
    fun incorrectPasswordReturnsUnauthorized() = loginTest {
        val response = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "citizen@example.com",
                        password = "wrong-password",
                    )
                )
            )
        }

        assertEquals(
            HttpStatusCode.Unauthorized,
            response.status
        )

        val error = Json.decodeFromString<ErroApi>(
            response.bodyAsText()
        )

        assertEquals(
            "CREDENCIAIS_INVALIDAS",
            error.codigoErro
        )
    }

    @Test
    fun unknownEmailReturnsUnauthorized() = loginTest {
        val response = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "unknown@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(
            HttpStatusCode.Unauthorized,
            response.status
        )

        val error = Json.decodeFromString<ErroApi>(
            response.bodyAsText()
        )

        assertEquals(
            "CREDENCIAIS_INVALIDAS",
            error.codigoErro
        )
    }

    @Test
    fun blockedAccountReturnsForbidden() = loginTest {
        val response = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "blocked@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(
            HttpStatusCode.Forbidden,
            response.status
        )

        val error = Json.decodeFromString<ErroApi>(
            response.bodyAsText()
        )

        assertEquals(
            "CONTA_BLOQUEADA",
            error.codigoErro
        )
    }

    @Test
    fun emptyCredentialsAreRejected() = loginTest {
        val response = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "",
                        password = "",
                    )
                )
            )
        }

        assertEquals(
            HttpStatusCode.Unauthorized,
            response.status
        )
    }

    @Test
    fun issuedTokenCanAccessProtectedEndpoint() = loginTest {
        val loginResponse = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "citizen@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.OK, loginResponse.status)

        val login = Json.decodeFromString<LoginResponse>(
            loginResponse.bodyAsText()
        )

        val response = client.get("/test/protected") {
            bearerAuth(login.token)
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("1", response.bodyAsText())
    }

    @Test
    fun citizenTokenCannotAccessTechnicianEndpoint() = loginTest {
        val loginResponse = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "citizen@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.OK, loginResponse.status)

        val login = Json.decodeFromString<LoginResponse>(
            loginResponse.bodyAsText()
        )

        val response = client.get("/test/technician") {
            bearerAuth(login.token)
        }

        assertEquals(
            HttpStatusCode.Forbidden,
            response.status
        )
    }

    @Test
    fun technicianTokenCanAccessTechnicianEndpoint() = loginTest {
        val loginResponse = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "technician@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.OK, loginResponse.status)

        val login = Json.decodeFromString<LoginResponse>(
            loginResponse.bodyAsText()
        )

        val response = client.get("/test/technician") {
            bearerAuth(login.token)
        }

        assertEquals(HttpStatusCode.OK, response.status)
    }

    @Test
    fun blockingAccountAfterLoginRevokesAccess() = loginTest {
        val loginResponse = client.post("/contas/sessao") {
            contentType(ContentType.Application.Json)

            setBody(
                Json.encodeToString(
                    LoginRequest(
                        email = "citizen@example.com",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.OK, loginResponse.status)

        val login = Json.decodeFromString<LoginResponse>(
            loginResponse.bodyAsText()
        )

        val before = client.get("/test/protected") {
            bearerAuth(login.token)
        }

        assertEquals(HttpStatusCode.OK, before.status)

        accounts[1] = accounts.getValue(1).copy(
            isActive = false
        )

        val after = client.get("/test/protected") {
            bearerAuth(login.token)
        }

        assertEquals(HttpStatusCode.Forbidden, after.status)

        val error = Json.decodeFromString<ErroApi>(
            after.bodyAsText()
        )

        assertEquals("CONTA_BLOQUEADA", error.codigoErro)
    }

    @Test
    fun registerCitizenReturnsCreatedWithSessionToken() = loginTest {
        val response = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    RegisterRequest(
                        name = "  Ana Silva  ",
                        email = "  Ana.Silva@Example.PT  ",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.Created, response.status)

        val registration = Json.decodeFromString<LoginResponse>(
            response.bodyAsText()
        )

        assertTrue(registration.token.isNotBlank())
        assertEquals("Bearer", registration.tokenType)
        assertEquals(3600L, registration.expiresIn)
        assertEquals("Ana Silva", registration.user.name)
        assertEquals("ana.silva@example.pt", registration.user.email)
        assertEquals(Roles.CITIZEN, registration.user.role)
        assertEquals(1, registrarCalls)

        val protectedResponse = client.get("/test/protected") {
            bearerAuth(registration.token)
        }

        assertEquals(HttpStatusCode.OK, protectedResponse.status)
        assertEquals(
            registration.user.id.toString(),
            protectedResponse.bodyAsText(),
        )
    }

    @Test
    fun registerDuplicateEmailCaseInsensitiveReturnsConflict() = loginTest {
        val first = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    RegisterRequest(
                        name = "Primeiro",
                        email = "A@x.pt",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.Created, first.status)

        val second = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    RegisterRequest(
                        name = "Segundo",
                        email = "a@x.pt",
                        password = PASSWORD,
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.Conflict, second.status)
    }

    @Test
    fun registerShortPasswordReturnsBadRequestWithoutCallingProcedure() = loginTest {
        val response = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    RegisterRequest(
                        name = "Ana Silva",
                        email = "curta@x.pt",
                        password = "1234567",
                    )
                )
            )
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(0, registrarCalls)
    }

    @Test
    fun registerInvalidNameOrEmailReturnsBadRequestWithoutCallingProcedure() = loginTest {
        val blankName = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    RegisterRequest(
                        name = "   ",
                        email = "valido@x.pt",
                        password = PASSWORD,
                    )
                )
            )
        }
        assertEquals(HttpStatusCode.BadRequest, blankName.status)

        val invalidEmail = client.post("/contas") {
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    RegisterRequest(
                        name = "Ana Silva",
                        email = "email-invalido",
                        password = PASSWORD,
                    )
                )
            )
        }
        assertEquals(HttpStatusCode.BadRequest, invalidEmail.status)
        assertEquals(0, registrarCalls)
    }
}