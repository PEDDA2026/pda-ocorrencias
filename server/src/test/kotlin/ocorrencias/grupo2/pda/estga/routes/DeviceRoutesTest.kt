package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import ocorrencias.grupo2.pda.estga.auth.JwtService
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.module
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthData
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.DeviceRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceRoutesTest {

    private val jwtService = JwtService("test-secret-for-device-routes", "incidents-api", "incidents-app")

    /** Contas 1 e 2 ativas, 3 bloqueada. */
    private val accounts = AccountAuthLookup { id ->
        AccountAuthData(id, Roles.CITIZEN, entityId = null, isActive = id != 3)
    }

    private val saved = mutableMapOf<String, Int>()
    private val devices = object : DeviceRepository {
        override suspend fun save(installationId: String, userId: Int) { saved[installationId] = userId }
        override suspend fun delete(installationId: String, userId: Int) { saved.remove(installationId, userId) }
        override suspend fun deleteInvalid(installationId: String) = error("não usado pelas rotas")
        override suspend fun findByUsers(userIds: Collection<Int>) = error("não usado pelas rotas")
    }

    private fun deviceTest(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application {
            module(jwtService = jwtService, accountsRepository = accounts, devices = devices)
        }
        block()
    }

    private suspend fun ApplicationTestBuilder.register(userId: Int?, body: String): HttpResponse =
        client.put("/contas/eu/dispositivo") {
            userId?.let { bearerAuth(jwtService.generateToken(it)) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    @Test
    fun `device is registered to the account in the token`() = deviceTest {
        assertEquals(HttpStatusCode.NoContent, register(1, """{"installationId":"fid-1"}""").status)
        assertEquals(mapOf("fid-1" to 1), saved.toMap())
    }

    @Test
    fun `no session or blocked account is rejected`() = deviceTest {
        assertEquals(HttpStatusCode.Unauthorized, register(null, """{"installationId":"fid-1"}""").status)
        assertEquals(HttpStatusCode.Forbidden, register(3, """{"installationId":"fid-1"}""").status)
        assertEquals(HttpStatusCode.Unauthorized, client.delete("/contas/eu/dispositivo/fid-1").status)
        assertEquals(emptyMap(), saved.toMap())
    }

    @Test
    fun `invalid ids are rejected`() = deviceTest {
        listOf("""{"installationId":"  "}""", """{"installationId":"${"x".repeat(256)}"}""", "{}").forEach {
            assertEquals(HttpStatusCode.BadRequest, register(1, it).status, it)
        }
    }

    @Test
    fun `only the owner deletes the device`() = deviceTest {
        register(1, """{"installationId":"fid-1"}""")

        client.delete("/contas/eu/dispositivo/fid-1") { bearerAuth(jwtService.generateToken(2)) }
        assertEquals(mapOf("fid-1" to 1), saved.toMap())

        val response = client.delete("/contas/eu/dispositivo/fid-1") { bearerAuth(jwtService.generateToken(1)) }
        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(emptyMap(), saved.toMap())
    }
}
