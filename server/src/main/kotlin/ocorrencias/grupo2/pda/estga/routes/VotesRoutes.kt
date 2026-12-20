package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.InteractionsCountDto
import ocorrencias.grupo2.pda.estga.api.InvalidationsCountDto
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.ValidationsCountDto
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.IncidentVotes

/**
 * Authenticated routes to confirm, invalidate and mark an incident as relevant (PEDDA-87, PEDDA-61):
 *
 *   POST   /incidents/{id}/validations   → 201 ValidationsCountDto (CITIZEN), body ValidateIncidentRequest
 *   POST   /incidents/{id}/invalidations → 201 InvalidationsCountDto (CITIZEN), body ValidateIncidentRequest
 *   PUT    /incidents/{id}/interaction   → 200 InteractionsCountDto (CITIZEN), idempotent
 *   DELETE /incidents/{id}/interaction   → 200 InteractionsCountDto (CITIZEN), idempotent
 */
fun Route.votesRoutes(votes: IncidentVotes) {
    requireRole(Roles.CITIZEN) {
        post("/incidents/{id}/validations") {
            val incidentId = call.incidentId()
            val position = call.receive<ValidateIncidentRequest>()
            val total = votes.validate(incidentId, call.user().userId, position)
            call.respond(HttpStatusCode.Created, ValidationsCountDto(total))
        }

        post("/incidents/{id}/invalidations") {
            val incidentId = call.incidentId()
            val position = call.receive<ValidateIncidentRequest>()
            val total = votes.invalidate(incidentId, call.user().userId, position)
            call.respond(HttpStatusCode.Created, InvalidationsCountDto(total))
        }

        route("/incidents/{id}/interaction") {
            put { call.respondInteraction(votes, isRelevant = true) }
            delete { call.respondInteraction(votes, isRelevant = false) }
        }
    }
}

private suspend fun ApplicationCall.respondInteraction(votes: IncidentVotes, isRelevant: Boolean) {
    val total = votes.setInteraction(incidentId(), user().userId, isRelevant)
    respond(HttpStatusCode.OK, InteractionsCountDto(total))
}

internal fun ApplicationCall.incidentId(): Int =
    parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de ocorrência inválido.")
