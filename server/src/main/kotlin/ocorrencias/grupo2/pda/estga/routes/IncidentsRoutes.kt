package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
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

/**
 * Listagens pessoais de ocorrências (PEDDA-21).
 *
 *   GET /contas/eu/ocorrencias?lat=&lon=  → 200 List<IncidentSummaryDto> (CIDADAO)
 *   GET /tecnico/tarefas?lat=&lon=        → 200 List<IncidentSummaryDto> (TECNICO)
 */
fun Route.incidentListingsRoutes(listings: IncidentListings) {
    requireRole(Roles.CITIZEN) {
        get("/contas/eu/ocorrencias") {
            call.respondListing(listings, IncidentScope.ReportedBy(call.user().userId))
        }
    }

    requireRole(Roles.TECHNICIAN) {
        get("/tecnico/tarefas") {
            call.respondListing(listings, IncidentScope.AssignedTo(call.user().userId))
        }
    }
}

private suspend fun ApplicationCall.respondListing(listings: IncidentListings, scope: IncidentScope) {
    val lat = request.queryParameters["lat"]?.toDoubleOrNull()
    val lon = request.queryParameters["lon"]?.toDoubleOrNull()
    respond(listings.list(scope, lat, lon))
}
