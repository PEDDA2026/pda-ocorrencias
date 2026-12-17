package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.listIncidents
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope

fun Route.incidentsRoutes(bd: BaseDados) {
    route("/incidents") {
        get {
            val lat = call.request.queryParameters["lat"]?.toDoubleOrNull()
            val lon = call.request.queryParameters["lon"]?.toDoubleOrNull()

            val incidents = bd.listIncidents(IncidentScope.Public, lat, lon)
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
