package ocorrencias.grupo2.pda.estga.api

import com.sun.net.httpserver.HttpServer
import io.ktor.client.request.get
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ApiClientSessionTest {
    @Test
    fun onlySessionRejectionsSignOutTheAuthenticatedUser() = runBlocking {
        val user = AuthUserResponse(1, "Utilizador", "teste@example.com", "CIDADAO")
        val session = Session("token-de-teste", user)
        val store = InMemorySessionStore()
        val headers = ConcurrentLinkedQueue<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val responses = mapOf(
            "/forbidden" to (403 to "ACESSO_NEGADO"),
            "/blocked" to (403 to "CONTA_BLOQUEADA"),
            "/expired" to (401 to "AUTENTICACAO_NECESSARIA"),
        )
        for ((path, response) in responses) {
            server.createContext(path) { exchange ->
                exchange.use {
                    headers.add(exchange.requestHeaders.getFirst("Authorization").orEmpty())
                    val (status, code) = response
                    val body = """{"codigo":$status,"mensagem":"Recusado","codigoErro":"$code"}""".encodeToByteArray()
                    exchange.responseHeaders.set("Content-Type", "application/json")
                    exchange.sendResponseHeaders(status, body.size.toLong())
                    exchange.responseBody.write(body)
                }
            }
        }
        server.start()
        val client = ApiClient("http://127.0.0.1:${server.address.port}", store)

        try {
            store.save(session)
            assertIs<AppResult.Rejected>(client.request<Unit> { get("forbidden") })
            assertEquals(session, store.read())
            assertIs<AppResult.Rejected>(client.request<Unit> { get("blocked") })
            assertNull(store.read())
            assertIs<AppResult.Rejected>(client.request<Unit> { get("forbidden") })
            store.save(session)
            assertIs<AppResult.Rejected>(client.request<Unit> { get("expired") })
            assertNull(store.read())
            assertEquals(listOf("Bearer token-de-teste", "Bearer token-de-teste", "", "Bearer token-de-teste"), headers.toList())
        } finally {
            client.close()
            server.stop(0)
        }
    }
}
