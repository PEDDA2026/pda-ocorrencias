package ocorrencias.grupo2.pda.estga

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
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
import kotlin.system.exitProcess

import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.routes.authRoutes
import ocorrencias.grupo2.pda.estga.routes.photosRoutes
import ocorrencias.grupo2.pda.estga.routes.statesRoutes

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

    embeddedServer(Netty, port = config.porta, host = "0.0.0.0") {
        monitor.subscribe(ApplicationStopped) { bd.close() }
        module(versaoEsquema = versaoEsquema, bd = bd, photosStorage = photosStorage)
    }.start(wait = true)
}

fun Application.module(
    versaoEsquema: Int = 0,
    bd: BaseDados? = null,
    photosStorage: PhotosStorage = PhotosStorage(),
) {
    install(CallLogging)
    install(ContentNegotiation) {
        json()
    }
    instalarErros()

    routing {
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
