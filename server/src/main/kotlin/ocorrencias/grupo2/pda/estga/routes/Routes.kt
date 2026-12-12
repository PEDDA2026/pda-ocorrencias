package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import ocorrencias.grupo2.pda.estga.SaudeResposta
import ocorrencias.grupo2.pda.estga.sayHello
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.ping

fun Application.configureRoutes(
    bd: BaseDados? = null,
    versaoEsquema: Int = 0,
    authService: AuthService? = null,
) {
    require(bd == null || authService != null) {
        "Authentication service is required when database routes are enabled."
    }

    routing {

        // Public routes

        get("/") {
            call.respondText(sayHello("Ktor"))
        }

        get("/saude") {
            bd?.ping()

            call.respond(
                HttpStatusCode.OK,
                SaudeResposta(
                    estado = "ok",
                    versaoEsquema = versaoEsquema
                )
            )
        }

        if (bd != null && authService != null) {
            authRoutes(
                bd = bd,
                authService = authService,
            )

            statesRoutes(bd)
        }
    }
}