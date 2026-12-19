package ocorrencias.grupo2.pda.estga.api

import com.sun.net.httpserver.Headers
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

internal class RecordedRequest(
    val method: String,
    val path: String,
    val headers: Headers,
    val body: ByteArray,
)

/** Local API that records every request and answers with [reply]; a null reply drops the connection. */
internal class RecordingServer(private val reply: (RecordedRequest) -> Pair<Int, ByteArray>?) : AutoCloseable {
    val requests = CopyOnWriteArrayList<RecordedRequest>()
    val sessionStore = InMemorySessionStore()

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            exchange.use {
                val request = RecordedRequest(
                    method = exchange.requestMethod,
                    path = exchange.requestURI.path,
                    headers = exchange.requestHeaders,
                    body = exchange.requestBody.readBytes(),
                )
                requests += request
                reply(request)?.let { (status, body) ->
                    exchange.responseHeaders.add(
                        "Content-Type",
                        if (status == 200) "application/octet-stream" else "application/json",
                    )
                    exchange.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
                    exchange.responseBody.write(body)
                }
            }
        }
        start()
    }

    val client = ApiClient("http://127.0.0.1:${server.address.port}", sessionStore)

    override fun close() {
        client.close()
        server.stop(0)
    }
}

internal fun withServer(
    reply: (RecordedRequest) -> Pair<Int, ByteArray>?,
    block: suspend (RecordingServer) -> Unit,
) = RecordingServer(reply).use { server -> runBlocking { block(server) } }
