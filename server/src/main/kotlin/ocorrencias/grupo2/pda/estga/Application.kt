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
import ocorrencias.grupo2.pda.estga.bd.Migracoes
import ocorrencias.grupo2.pda.estga.bd.ping
import ocorrencias.grupo2.pda.estga.comum.Configuracao
import ocorrencias.grupo2.pda.estga.comum.instalarErros

@Serializable
data class SaudeResposta(
    val estado: String,
    val versaoEsquema: Int,
)

fun main() {
    val config = Configuracao.lerDoAmbiente()
    val bd = BaseDados.ligar(config)

    val versaoEsquema = try {
        runBlocking {
            bd.ping()
            Migracoes.verificar(bd)
        }
    } catch (erro: Throwable) {
        bd.close()
        throw erro
    }

    embeddedServer(Netty, port = config.porta, host = "0.0.0.0") {
        monitor.subscribe(ApplicationStopped) { bd.close() }
        module(versaoEsquema = versaoEsquema, bd = bd)
    }.start(wait = true)
}

fun Application.module(
    versaoEsquema: Int = Migracoes.versaoEsperadaDaPastaSql(),
    bd: BaseDados? = null,
) {
    install(CallLogging)
    install(ContentNegotiation) {
        json()
    }
    instalarErros()

    routing {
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
