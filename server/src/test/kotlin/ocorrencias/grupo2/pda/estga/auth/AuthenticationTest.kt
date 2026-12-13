package ocorrencias.grupo2.pda.estga.auth

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthenticationTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-authentication",
        issuer = "incidents-api",
        audience = "incidents-app"
    )

    private val accounts = mutableMapOf(
        1 to AccountAuthData(
            accountId = 1,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = true
        ),
        2 to AccountAuthData(
            accountId = 2,
            role = Roles.TECHNICIAN,
            entityId = 10,
            isActive = true
        ),
        3 to AccountAuthData(
            accountId = 3,
            role = Roles.CITIZEN,
            entityId = null,
            isActive = false
        )
    )

    private val accountLookup = AccountAuthLookup { accountId ->
        accounts[accountId]
    }

    private fun authenticationTest(
        block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit
    ) = testApplication {

        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountLookup
            )

            routing {
                get("/test/public") {
                    call.respondText("Public")
                }

                authenticate("jwt") {
                    get("/test/protected") {
                        call.respondText("Authenticated")
                    }
                }

                authenticate("jwt", optional = true) {
                    get("/test/optional") {
                        val session = call.userOrNull()

                        call.respondText(
                            if (session == null) {
                                "Guest"
                            } else {
                                "Authenticated"
                            }
                        )
                    }
                }
            }
        }

        block()
    }

    @Test
    fun publicEndpointAllowsGuests() = authenticationTest {
        val response = client.get("/test/public")

        assertEquals(HttpStatusCode.OK, response.status)
    }

    @Test
    fun protectedEndpointRejectsMissingToken() = authenticationTest {
        val response = client.get("/test/protected")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun protectedEndpointRejectsInvalidToken() = authenticationTest {
        val response = client.get("/test/protected") {
            bearerAuth("invalid-token")
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun protectedEndpointAllowsActiveAccount() = authenticationTest {
        val response = client.get("/test/protected") {
            bearerAuth(jwtService.generateToken(1))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Authenticated", response.bodyAsText())
    }

    @Test
    fun protectedEndpointRejectsBlockedAccount() = authenticationTest {
        val response = client.get("/test/protected") {
            bearerAuth(jwtService.generateToken(3))
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)

        val error = Json.decodeFromString<ErroApi>(
            response.bodyAsText()
        )

        assertEquals("CONTA_BLOQUEADA", error.codigoErro)
    }

    @Test
    fun optionalEndpointAllowsGuests() = authenticationTest {
        val response = client.get("/test/optional")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Guest", response.bodyAsText())
    }

    @Test
    fun optionalEndpointRecognizesAuthenticatedAccount() = authenticationTest {
        val response = client.get("/test/optional") {
            bearerAuth(jwtService.generateToken(1))
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Authenticated", response.bodyAsText())
    }

    @Test
    fun optionalEndpointRejectsBlockedAccount() = authenticationTest {
        val response = client.get("/test/optional") {
            bearerAuth(jwtService.generateToken(3))
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun optionalEndpointRejectsInvalidToken() = authenticationTest {
        val response = client.get("/test/optional") {
            bearerAuth("invalid-token")
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun blockingAccountImmediatelyRevokesAccess() = authenticationTest {
        val token = jwtService.generateToken(1)

        val before = client.get("/test/protected") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.OK, before.status)

        accounts[1] = accounts.getValue(1).copy(
            isActive = false
        )

        val after = client.get("/test/protected") {
            bearerAuth(token)
        }

        assertEquals(HttpStatusCode.Forbidden, after.status)
    }
}