package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.listStates

fun Route.statesRoutes(bd: BaseDados) {
    get("/states") {
        call.respond(HttpStatusCode.OK, bd.listStates())
    }
}
