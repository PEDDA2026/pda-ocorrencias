package ocorrencias.grupo2.pda.estga.auth

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthorizationTest {

    private val jwtService = JwtService(
        secret = "test-secret-for-authorization",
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
            role = Roles.ENTITY_MANAGER,
            entityId = 10,
            isActive = true
        ),
        4 to AccountAuthData(
            accountId = 4,
            role = Roles.PLATFORM_MANAGER,
            entityId = null,
            isActive = true
        ),
        5 to AccountAuthData(
            accountId = 5,
            role = Roles.TECHNICIAN,
            entityId = 10,
            isActive = false
        )
    )

    private val accountLookup = AccountAuthLookup { accountId ->
        accounts[accountId]
    }

    private fun authorizationTest(
        block: suspend ApplicationTestBuilder.() -> Unit
    ) = testApplication {

        application {
            module(
                jwtService = jwtService,
                accountsRepository = accountLookup
            )

            routing {

                requireRole(Roles.CITIZEN) {
                    get("/test/citizen") {
                        call.respondText("Citizen")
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

                requireRole(Roles.PLATFORM_MANAGER) {
                    get("/test/platform") {
                        call.respondText("Platform manager")
                    }
                }

                requireRole(
                    Roles.TECHNICIAN,
                    Roles.ENTITY_MANAGER
                ) {
                    get("/test/multiple-roles") {
                        call.respondText("Authorized")
                    }
                }
            }
        }

        block()
    }

    @Test
    fun correctRolesAreAllowed() = authorizationTest {

        val routes = mapOf(
            1 to "/test/citizen",
            2 to "/test/technician",
            3 to "/test/entity",
            4 to "/test/platform"
        )

        for ((accountId, path) in routes) {

            val response = client.get(path) {
                bearerAuth(jwtService.generateToken(accountId))
            }

            assertEquals(
                HttpStatusCode.OK,
                response.status,
                "Account $accountId should access $path"
            )
        }
    }

    @Test
    fun incorrectRolesAreRejected() = authorizationTest {

        val routes = mapOf(
            1 to "/test/citizen",
            2 to "/test/technician",
            3 to "/test/entity",
            4 to "/test/platform"
        )

        for (accountId in 1..4) {

            for ((allowedAccountId, path) in routes) {

                if (accountId == allowedAccountId) continue

                val response = client.get(path) {
                    bearerAuth(
                        jwtService.generateToken(accountId)
                    )
                }

                assertEquals(
                    HttpStatusCode.Forbidden,
                    response.status,
                    "Account $accountId should not access $path"
                )
            }
        }
    }

    @Test
    fun guestsAreRejected() = authorizationTest {

        val paths = listOf(
            "/test/citizen",
            "/test/technician",
            "/test/entity",
            "/test/platform",
            "/test/multiple-roles"
        )

        for (path in paths) {

            val response = client.get(path)

            assertEquals(
                HttpStatusCode.Unauthorized,
                response.status
            )
        }
    }

    @Test
    fun blockedAccountIsRejectedDespiteCorrectRole() =
        authorizationTest {

            val response = client.get("/test/technician") {
                bearerAuth(jwtService.generateToken(5))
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
    fun multipleAllowedRolesAreSupported() =
        authorizationTest {

            for (accountId in listOf(2, 3)) {

                val response = client.get("/test/multiple-roles") {
                    bearerAuth(
                        jwtService.generateToken(accountId)
                    )
                }

                assertEquals(
                    HttpStatusCode.OK,
                    response.status
                )
            }

            for (accountId in listOf(1, 4)) {

                val response = client.get("/test/multiple-roles") {
                    bearerAuth(
                        jwtService.generateToken(accountId)
                    )
                }

                assertEquals(
                    HttpStatusCode.Forbidden,
                    response.status
                )
            }
        }

    @Test
    fun roleChangesTakeEffectImmediately() =
        authorizationTest {

            val token = jwtService.generateToken(2)

            val before = client.get("/test/technician") {
                bearerAuth(token)
            }

            assertEquals(
                HttpStatusCode.OK,
                before.status
            )

            accounts[2] = accounts.getValue(2).copy(
                role = Roles.ENTITY_MANAGER
            )

            val after = client.get("/test/technician") {
                bearerAuth(token)
            }

            assertEquals(
                HttpStatusCode.Forbidden,
                after.status
            )

            val newRoleResponse = client.get("/test/entity") {
                bearerAuth(token)
            }

            assertEquals(
                HttpStatusCode.OK,
                newRoleResponse.status
            )
        }
}