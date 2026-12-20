package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.log
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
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
 * Authenticated incident state change and technician assignment routes:
 *
 *   POST   /incidents/{id}/transitions                → 204 No Content (TECHNICIAN, ENTITY_MANAGER)
 *   DELETE /incidents/{id}/technicians/{technicianId} → 204 No Content (ENTITY_MANAGER)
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
            val caller = call.user()
            val body = call.receive<TransitionIncidentRequest>()
            val request = body.copy(state = IncidentStates.normalize(body.state))
            validateTransitionRequest(request, caller.role)

            val authorId = transitions.transition(incidentId, caller.userId, request)

            try {
                publishPush(PushEvent(listOf(authorId), incidentId, pushText(request.state)))
            } catch (erro: Exception) {
                call.application.log.error("Push da mudança de estado da ocorrência $incidentId não publicado", erro)
            }

            call.respond(HttpStatusCode.NoContent)
        }
    }

    requireRole(Roles.ENTITY_MANAGER) {
        delete("/incidents/{id}/technicians/{technicianId}") {
            val incidentId = call.incidentId()
            val technicianId = call.parameters["technicianId"]?.toIntOrNull()?.takeIf { it > 0 }
                ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de técnico inválido.")

            val result = transitions.unassignTechnician(incidentId, call.user().userId, technicianId)

            if (result.revertedToReported) {
                try {
                    publishPush(PushEvent(listOf(result.authorId), incidentId, pushText(IncidentStates.REPORTED)))
                } catch (erro: Exception) {
                    call.application.log.error("Push da remoção de técnico da ocorrência $incidentId não publicado", erro)
                }
            }

            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private fun validateTransitionRequest(request: TransitionIncidentRequest, role: String) {
    val assigning = request.state == IncidentStates.ASSIGNED_TECHNICIAN
    when {
        request.state !in IncidentStates.ALL ->
            throw ErroNegocio(HttpStatusCode.BadRequest, "Estado inválido.")
        role == Roles.TECHNICIAN && request.technicianId != null ->
            throw ErroNegocio(HttpStatusCode.Forbidden, "Apenas o gestor da entidade pode atribuir técnicos.")
        role == Roles.TECHNICIAN && request.state !in setOf(
            IncidentStates.ASSIGNED_TECHNICIAN,
            IncidentStates.IN_ANALYSIS,
        ) ->
            throw ErroNegocio(
                HttpStatusCode.Forbidden,
                "O técnico só pode alternar o estado entre TÉCNICO ATRIBUÍDO e EM ANÁLISE.",
            )
        role == Roles.ENTITY_MANAGER && request.state == IncidentStates.REPORTED ->
            throw ErroNegocio(HttpStatusCode.Conflict, "Para voltar a REPORTADA remova os técnicos atribuídos.")
        role == Roles.ENTITY_MANAGER && request.state == IncidentStates.IN_ANALYSIS ->
            throw ErroNegocio(HttpStatusCode.Forbidden, "Só um técnico atribuído pode passar a ocorrência a em análise.")
        role == Roles.ENTITY_MANAGER && assigning && request.technicianId == null ->
            throw ErroNegocio(HttpStatusCode.BadRequest, "Indique o técnico a atribuir.")
        !assigning && request.technicianId != null ->
            throw ErroNegocio(HttpStatusCode.BadRequest, "O técnico só se indica ao atribuir.")
    }
}

private fun pushText(state: String): String = when (state) {
    IncidentStates.REPORTED -> "A sua ocorrência voltou ao estado reportada."
    IncidentStates.ASSIGNED_TECHNICIAN -> "A sua ocorrência tem um técnico atribuído."
    IncidentStates.IN_ANALYSIS -> "A sua ocorrência está em análise."
    IncidentStates.CLOSED -> "A sua ocorrência foi fechada."
    else -> "A sua ocorrência mudou de estado."
}
