package ocorrencias.grupo2.pda.estga

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.ping
import ocorrencias.grupo2.pda.estga.comum.Configuracao
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.comum.instalarErros
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias
import org.slf4j.LoggerFactory
import kotlin.system.exitProcess

import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.routes.authRoutes
import ocorrencias.grupo2.pda.estga.routes.geoRoutes
import ocorrencias.grupo2.pda.estga.routes.photosRoutes
import ocorrencias.grupo2.pda.estga.routes.statesRoutes
import ocorrencias.grupo2.pda.estga.routes.OrigemTiles
import ocorrencias.grupo2.pda.estga.routes.tilesRoutes

@Serializable
data class SaudeResposta(
    val estado: String,
    val versaoEsquema: Int,
)

fun main(args: Array<String>) {
    when (val comando = args.firstOrNull()) {
        "hash-password" -> {
            val password = args.getOrNull(1)
            if (password.isNullOrEmpty()) {
                System.err.println("Uso: hash-password <password>")
                exitProcess(1)
            }
            println(PasswordHasher.hash(password))
            return
        }

        "migrate" -> {
            val configBd = DbConfig.load()
            BaseDados.ligar(configBd, maximoLigacoes = 2).use { bd ->
                val versao = runBlocking { Migracoes.migrar(bd) }
                println("Migrações Flyway aplicadas com sucesso (schema='${configBd.schema}', versão=$versao).")
            }
            return
        }

        null -> iniciarServidor()

        else -> {
            System.err.println("Comando desconhecido: '$comando'. Comandos suportados: hash-password, migrate")
            exitProcess(1)
        }
    }
}

private fun iniciarServidor() {
    val config = Configuracao.lerDoAmbiente()
    val photosStorage = PhotosStorage.fromConfig(config)
    val bd = BaseDados.ligar(config)

    val versaoEsquema = try {
        runBlocking {
            val versao = Migracoes.migrar(bd)
            bd.ping()
            versao
        }
    } catch (erro: Throwable) {
        bd.close()
        throw erro
    }

    // Mapa (PEDDA-57): só há origem de tiles se PDA_TILES_INTERNO_URL estiver definida.
    // O cliente HTTP é criado uma vez aqui e fechado quando o servidor pára.
    val tiles = config.tilesInternoUrl?.let { OrigemTiles(it) }

    // Freguesia de um ponto (GET /geo/freguesia): polígonos lidos uma vez para memória.
    val freguesias = carregarFreguesias(config)

    embeddedServer(Netty, port = config.porta, host = "0.0.0.0") {
        monitor.subscribe(ApplicationStopped) { bd.close() }
        module(versaoEsquema = versaoEsquema, bd = bd, tiles = tiles, freguesias = freguesias, photosStorage = photosStorage)
    }.start(wait = true)
}

/**
 * Lê os polígonos das freguesias de `PDA_FREGUESIAS_FICHEIRO`. Não é fatal: se faltar ou
 * estiver estragado, o servidor arranca na mesma e `GET /geo/freguesia` responde 503.
 */
private fun carregarFreguesias(config: Configuracao): LocalizadorFreguesias? {
    val log = LoggerFactory.getLogger("Freguesias")
    val ficheiro = config.freguesiasFicheiro ?: return null
    return try {
        val inicio = System.nanoTime()
        LocalizadorFreguesias.carregar(ficheiro).also {
            log.info("Freguesias carregadas: ${it.total} de '${ficheiro.path}' em ${(System.nanoTime() - inicio) / 1_000_000} ms.")
        }
    } catch (erro: Exception) {
        log.warn("Sem freguesias (${erro.message}): GET /geo/freguesia vai responder 503. Gere-as com './pda limites'.")
        null
    }
}

/**
 * Configura plugins e rotas.
 *
 * Os parâmetros são opcionais para os testes poderem montar só o que precisam:
 * - [bd] `null` → sem as rotas que usam a BD (auth, states, ...);
 * - [tiles] `null` → `GET /tiles/...` existe na mesma mas responde 503 (mapa não configurado);
 * - [freguesias] `null` → `GET /geo/freguesia` existe na mesma mas responde 503 (limites não configurados).
 */
fun Application.module(
    versaoEsquema: Int = 0,
    bd: BaseDados? = null,
    tiles: OrigemTiles? = null,
    freguesias: LocalizadorFreguesias? = null,
    photosStorage: PhotosStorage = PhotosStorage(),
) {
    install(CallLogging)
    install(ContentNegotiation) {
        json()
    }
    instalarErros()

    if (tiles == null) {
        log.info("PDA_TILES_INTERNO_URL não definida: GET /tiles/... vai responder 503 (mapa indisponível).")
    }
    if (freguesias == null) {
        log.info("Sem freguesias carregadas: GET /geo/freguesia vai responder 503 (ver PDA_FREGUESIAS_FICHEIRO).")
    }

    routing {
        // Não depende da BD: o mapa funciona (ou dá 503) com ou sem base de dados.
        tilesRoutes(tiles)
        geoRoutes(freguesias)
        photosRoutes(photosStorage)

        if (bd != null) {
            authRoutes(bd)
            statesRoutes(bd)
        }

        get("/") {
            call.respondText(sayHello("Ktor"))
        }

        get("/saude") {
            bd?.ping()
            call.respond(
                HttpStatusCode.OK,
                SaudeResposta(estado = "ok", versaoEsquema = versaoEsquema),
            )
        }
    }
}
