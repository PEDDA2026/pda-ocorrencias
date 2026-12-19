package ocorrencias.grupo2.pda.estga.management

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.Application
import io.ktor.server.testing.runTestApplication
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.incidents.IncidentFixture
import ocorrencias.grupo2.pda.estga.incidents.withIncidentFixture
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository
import kotlin.test.assertEquals

internal const val CITIZEN_ID = 1
internal const val TECHNICIAN_ID = 2
internal const val ENTITY_MANAGER_ID = 3
internal const val PLATFORM_MANAGER_ID = 4
internal const val TEST_PASSWORD = "password-segura"

private val testJwtService = JwtService(
    secret = "test-secret-for-management-routes",
    issuer = "incidents-api",
    audience = "incidents-app",
)

private val testAccounts = AccountAuthLookup { id ->
    when (id) {
        CITIZEN_ID -> AccountAuthData(id, Roles.CITIZEN, null, true)
        TECHNICIAN_ID -> AccountAuthData(id, Roles.TECHNICIAN, 10, true)
        ENTITY_MANAGER_ID -> AccountAuthData(id, Roles.ENTITY_MANAGER, 10, true)
        PLATFORM_MANAGER_ID -> AccountAuthData(id, Roles.PLATFORM_MANAGER, null, true)
        else -> null
    }
}

/** Sends requests as [defaultUserId]; a null user sends no token. */
internal class ManagementClient(private val client: HttpClient, private val defaultUserId: Int) {
    suspend fun send(
        method: HttpMethod,
        path: String,
        body: String? = null,
        userId: Int? = defaultUserId,
    ): HttpResponse = client.request(path) {
        this.method = method
        if (userId != null) bearerAuth(testJwtService.generateToken(userId))
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    suspend fun get(path: String, userId: Int? = defaultUserId) = send(HttpMethod.Get, path, userId = userId)
    suspend fun post(path: String, body: String? = null) = send(HttpMethod.Post, path, body)
    suspend fun put(path: String, body: String) = send(HttpMethod.Put, path, body)
    suspend fun delete(path: String) = send(HttpMethod.Delete, path)

    suspend fun login(email: String, password: String = TEST_PASSWORD): HttpResponse =
        send(HttpMethod.Post, "/contas/sessao", """{"email":"$email","password":"$password"}""", userId = null)

    /** No session gives 401 and every role but the platform manager gives 403. */
    suspend fun assertOnlyPlatformManagers(vararg routes: Pair<HttpMethod, String>) {
        for ((method, path) in routes) {
            assertEquals(HttpStatusCode.Unauthorized, send(method, path, "{}", null).status, "$method $path")
            for (userId in listOf(CITIZEN_ID, TECHNICIAN_ID, ENTITY_MANAGER_ID)) {
                assertEquals(HttpStatusCode.Forbidden, send(method, path, "{}", userId).status, "$method $path $userId")
            }
        }
    }
}

internal suspend inline fun <reified T> HttpResponse.decode(status: HttpStatusCode = HttpStatusCode.OK): T {
    val body = bodyAsText()
    assertEquals(status, this.status, body)
    return Json.decodeFromString(body)
}

internal suspend fun HttpResponse.assertError(status: HttpStatusCode, message: String? = null, context: String? = null) {
    val error = decode<ErroApi>(status)
    if (message != null) assertEquals(message, error.mensagem, context)
}

/** Routes with fake repositories, without a database. */
internal fun managementRoutesTest(
    configure: Application.(JwtService, AccountAuthLookup) -> Unit,
    block: suspend ManagementClient.() -> Unit,
) = testApplication {
    application { configure(testJwtService, testAccounts) }
    ManagementClient(client, PLATFORM_MANAGER_ID).block()
}

/** The whole server on the test database, called as the platform manager of the [incidents] fixture. */
internal class ManagementFixture(
    val incidents: IncidentFixture,
    val api: ManagementClient,
    val pushes: List<PushEvent>,
) {
    val bd = incidents.bd
    val unique = incidents.unique

    /** Everything named with [unique] in these formats is removed at the end of the test. */
    fun email(name: String) = "$name-$unique@gestao.pt"
    fun categoryName(suffix: String) = "Categoria $unique $suffix"
    fun entityName(suffix: String) = "Gerida $unique $suffix"

    fun accountJson(name: String, email: String = email(name), extra: String = "") =
        """{"name":"$name","email":"$email","password":"$TEST_PASSWORD","confirmPassword":"$TEST_PASSWORD"$extra}"""

    /** Gives a fixture account, which has no valid hash, the password [TEST_PASSWORD]. */
    fun enableLogin(userId: Int) =
        incidents.update("UPDATE users SET password = ? WHERE id = ?", PasswordHasher.hash(TEST_PASSWORD), userId)

    suspend fun emailOf(userId: Int): String =
        bd.executarSelect("SELECT email FROM users WHERE id = ?", userId) { it.getString(1) }.single()
}

internal fun withManagementFixture(block: suspend (ManagementFixture) -> Unit) = withIncidentFixture { incidents ->
    val pushes = mutableListOf<PushEvent>()
    try {
        runTestApplication {
            application {
                module(
                    bd = incidents.bd,
                    jwtService = testJwtService,
                    accountsRepository = AccountsRepository(incidents.bd),
                    publishPush = { pushes += it },
                )
            }
            block(ManagementFixture(incidents, ManagementClient(client, incidents.platformManagerId), pushes))
        }
    } finally {
        incidents.update("DELETE FROM users WHERE email LIKE ?", "%-${incidents.unique}@gestao.pt")
        incidents.update("DELETE FROM entity WHERE name LIKE ?", "Gerida ${incidents.unique} %")
        incidents.update("DELETE FROM category WHERE category LIKE ?", "Categoria ${incidents.unique} %")
    }
}

internal suspend fun HttpResponse.user() = decode<LoginResponse>().user
