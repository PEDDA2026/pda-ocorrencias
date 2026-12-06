package ocorrencias.grupo2.pda.estga.routes

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.log
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio

/*
 * Mapa servido pela API (PEDDA-57).
 *
 * Os tiles (imagens PNG de 256 px, ou 512 px na versão @2x) são desenhados por um contentor
 * tileserver-gl que só escuta em 127.0.0.1 (ver compose.yaml). As apps NUNCA falam com o
 * contentor: pedem os tiles a esta rota, no mesmo endereço das outras rotas da API, e é o
 * servidor que os vai buscar ao contentor e os devolve.
 *
 *   App ──GET /tiles/10/487/385.png──▶ API (Ktor) ──GET {PDA_TILES_INTERNO_URL}/10/487/385.png──▶ tileserver-gl
 *
 * A rota é PÚBLICA (sem sessão): o visitante também vê o mapa.
 *
 * Segurança: o pedido ao contentor é montado só com números já validados ([PedidoTile]),
 * nunca com o caminho que o cliente mandou — a rota não pode servir de proxy aberto.
 *
 * Respostas:
 *  - 200 → bytes do PNG, `Content-Type: image/png`, `Cache-Control: public, max-age=604800`
 *  - 400 → z/x/y fora dos limites ou ficheiro que não é `{y}.png` / `{y}@2x.png`
 *  - 404 → o contentor não tem esse tile
 *  - 503 → mapa não configurado (sem PDA_TILES_INTERNO_URL), contentor desligado,
 *          sem resposta dentro do timeout ou com erro
 * Os erros usam o JSON habitual (`ErroApi`, ver comum/Erros.kt).
 */

/** Zoom máximo aceite. O Planetiler gera vetoriais até ao z14; o tileserver faz overzoom até aqui. */
internal const val TILES_ZOOM_MAXIMO = 18

/** Tempo de cache dos tiles no cliente: 7 dias (o mapa só muda quando se regeneram os tiles). */
internal const val TILES_CACHE_SEGUNDOS = 7 * 24 * 60 * 60

/** Timeout curto para o contentor: é local, se não responder em 5 s está em baixo. */
private const val TILES_TIMEOUT_MS = 5_000L

/** Último segmento do caminho: `{y}.png` ou `{y}@2x.png`. */
private val FICHEIRO_TILE = Regex("""(\d+)(@2x)?\.png""")

/**
 * De onde vêm os tiles: o endereço interno do contentor e o cliente HTTP para lá chegar.
 *
 * Criada uma vez no arranque (ver `iniciarServidor` em Application.kt) a partir de
 * `PDA_TILES_INTERNO_URL`; quando essa variável não existe passa-se `null` ao `module()` e a rota
 * responde 503 — quem não tem o `.mbtiles` continua a trabalhar no resto da API.
 * Nos testes passa-se um [http] que aponta para um tileserver falso.
 *
 * @param urlBase endereço até ao estilo, sem barra final — ex.: `http://127.0.0.1:8081/styles/basic-preview`
 */
class OrigemTiles(
    urlBase: String,
    val http: HttpClient = criarClienteTiles(),
) {
    val urlBase: String = urlBase.trimEnd('/')

    /** URL do tile no contentor, montado só com valores já validados. */
    internal fun urlDe(pedido: PedidoTile): String {
        val sufixo = if (pedido.altaDensidade) "@2x" else ""
        return "$urlBase/${pedido.z}/${pedido.x}/${pedido.y}$sufixo.png"
    }
}

/** Cliente HTTP para o contentor de tiles: OkHttp, sem exceções por código HTTP e com timeout curto. */
fun criarClienteTiles(): HttpClient = HttpClient(OkHttp) {
    expectSuccess = false
    install(HttpTimeout) {
        requestTimeoutMillis = TILES_TIMEOUT_MS
        connectTimeoutMillis = TILES_TIMEOUT_MS
        socketTimeoutMillis = TILES_TIMEOUT_MS
    }
}

/** Um pedido de tile já validado. [altaDensidade] = versão `@2x` (512 px). */
internal data class PedidoTile(
    val z: Int,
    val x: Int,
    val y: Int,
    val altaDensidade: Boolean,
)

/**
 * Valida os parâmetros da rota e devolve o [PedidoTile], ou lança [ErroNegocio] 400.
 *
 * Regras: `z` entre 0 e [TILES_ZOOM_MAXIMO]; `x` e `y` entre 0 e 2^z − 1 (no zoom z o mundo tem
 * 2^z × 2^z tiles); [ficheiro] tem de ser `{y}.png` ou `{y}@2x.png`.
 */
internal fun validarPedidoTile(zTexto: String?, xTexto: String?, ficheiro: String?): PedidoTile {
    val ficheiroValido = ficheiro?.let { FICHEIRO_TILE.matchEntire(it) }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Tile inválido: o ficheiro tem de ser {y}.png ou {y}@2x.png.")

    val z = zTexto?.toIntOrNull()?.takeIf { it in 0..TILES_ZOOM_MAXIMO }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Tile inválido: o zoom tem de estar entre 0 e $TILES_ZOOM_MAXIMO.")

    val maximo = (1 shl z) - 1
    val x = xTexto?.toIntOrNull()?.takeIf { it in 0..maximo }
    // toIntOrNull devolve null quando o número não cabe num Int (ex.: 99999999999)
    val y = ficheiroValido.groupValues[1].toIntOrNull()?.takeIf { it in 0..maximo }
    if (x == null || y == null) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "Tile inválido: no zoom $z, x e y têm de estar entre 0 e $maximo.")
    }

    return PedidoTile(z = z, x = x, y = y, altaDensidade = ficheiroValido.groupValues[2].isNotEmpty())
}

/**
 * `GET /tiles/{z}/{x}/{y}.png` e `GET /tiles/{z}/{x}/{y}@2x.png` — pública, ver o comentário no topo.
 *
 * @param origem de onde vêm os tiles; `null` = mapa não configurado → 503.
 */
fun Route.tilesRoutes(origem: OrigemTiles?) {
    get("/tiles/{z}/{x}/{ficheiro}") {
        // Valida primeiro: um pedido mal formado é 400 mesmo que o mapa não esteja configurado.
        val pedido = validarPedidoTile(
            zTexto = call.parameters["z"],
            xTexto = call.parameters["x"],
            ficheiro = call.parameters["ficheiro"],
        )

        if (origem == null) {
            throw ErroNegocio(HttpStatusCode.ServiceUnavailable, "Mapa indisponível: o servidor não tem o mapa configurado.")
        }

        val resposta: HttpResponse = try {
            origem.http.get(origem.urlDe(pedido))
        } catch (erro: Exception) {
            // Se foi o próprio pedido do cliente que foi cancelado, propaga o cancelamento;
            // caso contrário (contentor desligado, timeout, ...) é um 503.
            currentCoroutineContext().ensureActive()
            call.application.log.warn("Contentor de tiles sem resposta (${origem.urlBase}): ${erro.message}")
            throw ErroNegocio(HttpStatusCode.ServiceUnavailable, "Mapa indisponível de momento. Tente mais tarde.")
        }

        when (resposta.status) {
            HttpStatusCode.OK -> {
                call.response.header(HttpHeaders.CacheControl, "public, max-age=$TILES_CACHE_SEGUNDOS")
                call.respondBytes(resposta.readRawBytes(), ContentType.Image.PNG)
            }

            HttpStatusCode.NotFound ->
                throw ErroNegocio(HttpStatusCode.NotFound, "Tile não encontrado.")

            else -> {
                call.application.log.warn("Contentor de tiles respondeu ${resposta.status} para z=${pedido.z} x=${pedido.x} y=${pedido.y}")
                throw ErroNegocio(HttpStatusCode.ServiceUnavailable, "Mapa indisponível de momento. Tente mais tarde.")
            }
        }
    }
}
