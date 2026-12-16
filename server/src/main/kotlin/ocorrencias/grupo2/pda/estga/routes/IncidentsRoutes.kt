package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.listIncidents
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio

fun Route.incidentsRoutes(bd: BaseDados) {
    route("/incidents") {
        get {
            val lat = call.request.queryParameters["lat"]?.toDoubleOrNull()
            val lon = call.request.queryParameters["lon"]?.toDoubleOrNull()

            val incidents = bd.listIncidents(lat, lon)
            call.respond(incidents)
        }

        get("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
                ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de ocorrência inválido.")

            val incident = bd.getIncidentDetail(id)
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Ocorrência não encontrada.")

            call.respond(incident)
        }
    }
}