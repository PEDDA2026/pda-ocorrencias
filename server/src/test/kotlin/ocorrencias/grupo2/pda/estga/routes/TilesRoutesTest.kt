package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.module
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Testes da rota `GET /tiles/{z}/{x}/{y}[@2x].png` (PEDDA-57).
 *
 * Não precisam do contentor nem da BD: onde é preciso um tileserver usa-se um falso
 * (`externalServices` do testApplication) que responde em `http://tiles.teste/styles/basic-preview`.
 */
class TilesRoutesTest {

    /** Bytes que o tileserver falso devolve — basta começarem pela assinatura PNG. */
    private val pngFalso = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)

    /**
     * Monta a app com um tileserver falso. [pedidosRecebidos] guarda o caminho que o contentor
     * recebeu (para confirmar que é montado só com os números validados).
     * Tiles conhecidos: 10/487/385 (Aveiro) e a sua versão @2x; o y 999 dá 500; o resto 404.
     */
    private fun comTileserverFalso(
        pedidosRecebidos: MutableList<String> = mutableListOf(),
        bloco: suspend ApplicationTestBuilder.() -> Unit,
    ) = testApplication {
        externalServices {
            hosts("http://tiles.teste") {
                routing {
                    get("/styles/basic-preview/{z}/{x}/{ficheiro}") {
                        pedidosRecebidos += call.request.local.uri
                        when (call.parameters["ficheiro"]) {
                            "385.png", "385@2x.png" -> call.respondBytes(pngFalso, ContentType.Image.PNG)
                            "999.png" -> call.respond(HttpStatusCode.InternalServerError)
                            else -> call.respond(HttpStatusCode.NotFound)
                        }
                    }
                }
            }
        }
        // Um cliente de teste sabe chegar aos externalServices: faz de cliente HTTP do servidor.
        val clienteParaOContentor = createClient { }
        application {
            module(tiles = OrigemTiles("http://tiles.teste/styles/basic-preview/", http = clienteParaOContentor))
        }
        bloco()
    }

    private suspend fun HttpResponse.erro(): ErroApi = Json.decodeFromString(bodyAsText())

    // ------------------------------------------------------------------
    // 400 — pedidos inválidos (não chegam ao contentor)
    // ------------------------------------------------------------------

    @Test
    fun zoomForaDoIntervaloDa400() {
        val pedidos = mutableListOf<String>()
        comTileserverFalso(pedidos) {
            for (caminho in listOf("/tiles/19/0/0.png", "/tiles/-1/0/0.png", "/tiles/abc/0/0.png")) {
                val resposta = client.get(caminho)
                assertEquals(HttpStatusCode.BadRequest, resposta.status, caminho)
                assertEquals(400, resposta.erro().codigo, caminho)
            }
            assertEquals(emptyList(), pedidos, "pedidos inválidos não podem chegar ao contentor")
        }
    }

    @Test
    fun xOuYForaDoIntervaloDa400() = comTileserverFalso {
        // No zoom 10 há 2^10 = 1024 tiles por eixo: válido é 0..1023.
        for (caminho in listOf(
            "/tiles/10/1024/385.png",
            "/tiles/10/487/1024.png",
            "/tiles/10/-1/385.png",
            "/tiles/0/1/0.png",
            "/tiles/10/487/99999999999.png", // não cabe num Int
        )) {
            assertEquals(HttpStatusCode.BadRequest, client.get(caminho).status, caminho)
        }
    }

    @Test
    fun ficheiroQueNaoEPngDa400() = comTileserverFalso {
        for (caminho in listOf(
            "/tiles/10/487/385.jpg",
            "/tiles/10/487/385",
            "/tiles/10/487/385@3x.png",
            "/tiles/10/487/abc.png",
            "/tiles/10/487/385.png.exe",
        )) {
            assertEquals(HttpStatusCode.BadRequest, client.get(caminho).status, caminho)
        }
    }

    // ------------------------------------------------------------------
    // 503 — mapa não configurado ou contentor em baixo
    // ------------------------------------------------------------------

    @Test
    fun semPdaTilesInternoUrlDa503() = testApplication {
        application { module() } // tiles = null, como sem PDA_TILES_INTERNO_URL
        val resposta = client.get("/tiles/10/487/385.png")
        assertEquals(HttpStatusCode.ServiceUnavailable, resposta.status)
        assertEquals(503, resposta.erro().codigo)
    }

    @Test
    fun semPdaTilesInternoUrlPedidoInvalidoContinuaA400() = testApplication {
        application { module() }
        assertEquals(HttpStatusCode.BadRequest, client.get("/tiles/19/0/0.png").status)
    }

    @Test
    fun contentorDesligadoDa503() = testApplication {
        // Porta 1 em localhost: ninguém escuta → ligação recusada (como o contentor parado).
        val origem = OrigemTiles("http://127.0.0.1:1/styles/basic-preview")
        try {
            application { module(tiles = origem) }
            val resposta = client.get("/tiles/10/487/385.png")
            assertEquals(HttpStatusCode.ServiceUnavailable, resposta.status)
            assertEquals(503, resposta.erro().codigo)
        } finally {
            origem.http.close()
        }
    }

    @Test
    fun erroDoContentorDa503() = comTileserverFalso {
        assertEquals(HttpStatusCode.ServiceUnavailable, client.get("/tiles/10/487/999.png").status)
    }

    // ------------------------------------------------------------------
    // 200 / 404 — reencaminhamento para o contentor
    // ------------------------------------------------------------------

    @Test
    fun tileValidoDevolvePngComCache() {
        val pedidos = mutableListOf<String>()
        comTileserverFalso(pedidos) {
            val resposta = client.get("/tiles/10/487/385.png")
            assertEquals(HttpStatusCode.OK, resposta.status)
            assertEquals(ContentType.Image.PNG, resposta.headers[HttpHeaders.ContentType]?.let(ContentType::parse))
            assertEquals("public, max-age=604800", resposta.headers[HttpHeaders.CacheControl])
            assertContentEquals(pngFalso, resposta.readRawBytes())
            assertEquals(listOf("/styles/basic-preview/10/487/385.png"), pedidos)
        }
    }

    @Test
    fun versao2xPedeAoContentorOFicheiro2x() {
        val pedidos = mutableListOf<String>()
        comTileserverFalso(pedidos) {
            assertEquals(HttpStatusCode.OK, client.get("/tiles/10/487/385@2x.png").status)
            assertEquals(listOf("/styles/basic-preview/10/487/385@2x.png"), pedidos)
        }
    }

    @Test
    fun zerosAEsquerdaSaoNormalizadosAntesDeIrAoContentor() {
        val pedidos = mutableListOf<String>()
        comTileserverFalso(pedidos) {
            // O contentor recebe os números validados, não o texto que o cliente mandou.
            assertEquals(HttpStatusCode.OK, client.get("/tiles/010/0487/0385.png").status)
            assertEquals(listOf("/styles/basic-preview/10/487/385.png"), pedidos)
        }
    }

    @Test
    fun tileQueOContentorNaoTemDa404() = comTileserverFalso {
        val resposta = client.get("/tiles/10/487/386.png")
        assertEquals(HttpStatusCode.NotFound, resposta.status)
        assertEquals(404, resposta.erro().codigo)
    }
}
