package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository

fun Route.incidentsRoutes(incidents: IncidentsRepository) {
    route("/incidents") {
        get {
            val lat = call.request.queryParameters["lat"]?.toDoubleOrNull()
            val lon = call.request.queryParameters["lon"]?.toDoubleOrNull()

            call.respond(HttpStatusCode.OK, incidents.listIncidents(lat, lon))
        }

        get("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }
                ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de ocorrência inválido.")

            val incident = incidents.getIncidentDetail(id)
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Ocorrência não encontrada.")

            call.respond(HttpStatusCode.OK, incident)
        }
    }
}
