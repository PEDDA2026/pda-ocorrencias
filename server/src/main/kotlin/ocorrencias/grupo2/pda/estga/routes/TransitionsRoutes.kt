package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.log
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.IncidentTransitions

/**
 * Authenticated incident state change route (PEDDA-86):
 *
 *   POST /incidents/{id}/transitions → 204 No Content (TECHNICIAN, ENTITY_MANAGER), body TransitionIncidentRequest
 *
 * The incident author is notified only by push; a push failure never fails the request.
 */
fun Route.transitionsRoutes(
    transitions: IncidentTransitions,
    publishPush: (PushEvent) -> Unit,
) {
    requireRole(Roles.TECHNICIAN, Roles.ENTITY_MANAGER) {
        post("/incidents/{id}/transitions") {
            val incidentId = call.incidentId()
            val body = call.receive<TransitionIncidentRequest>()
            val request = body.copy(state = IncidentStates.normalize(body.state))
            validateTransitionRequest(request)

            val authorId = transitions.transition(incidentId, call.user().userId, request)

            try {
                publishPush(PushEvent(listOf(authorId), incidentId, pushText(request.state)))
            } catch (erro: Exception) {
                call.application.log.error("Push da mudança de estado da ocorrência $incidentId não publicado", erro)
            }

            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private fun validateTransitionRequest(request: TransitionIncidentRequest) {
    val assigning = request.state == IncidentStates.ASSIGNED_TECHNICIAN
    val error = when {
        request.state !in IncidentStates.ALL -> "Estado inválido."
        assigning && request.technicianId == null -> "Indique o técnico a atribuir."
        !assigning && request.technicianId != null -> "O técnico só se indica ao atribuir."
        else -> return
    }
    throw ErroNegocio(HttpStatusCode.BadRequest, error)
}

private fun pushText(state: String): String = when (state) {
    IncidentStates.ASSIGNED_TECHNICIAN -> "A sua ocorrência tem um técnico atribuído."
    IncidentStates.IN_ANALYSIS -> "A sua ocorrência está em análise."
    IncidentStates.CLOSED -> "A sua ocorrência foi fechada."
    else -> "A sua ocorrência mudou de estado."
}
