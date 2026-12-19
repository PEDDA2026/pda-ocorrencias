package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.log
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.IncidentModeration
import ocorrencias.grupo2.pda.estga.repositories.ModerationFilter

/**
 * Incident moderation routes (PEDDA-80, PLATFORM_MANAGER only):
 *
 *   GET    /management/incidents?q=&removed=&flagged=&freguesiaId=&page=&pageSize= → 200 Page<ManagedIncidentDto>
 *   POST   /management/incidents/{id}/removal                                      → 204
 *   DELETE /management/incidents/{id}/removal                                      → 204 (restores the incident)
 *
 * Without `removed` the listing has visible and removed incidents; `flagged=true` keeps those with
 * enough invalidations (PDA_LIMITE_INVALIDACOES). The author is notified of a removal only by push,
 * and a push failure never fails the request.
 */
fun Route.incidentModerationRoutes(
    moderation: IncidentModeration,
    publishPush: (PushEvent) -> Unit,
) {
    requireRole(Roles.PLATFORM_MANAGER) {
        route("/management/incidents") {
            get {
                call.respond(HttpStatusCode.OK, moderation.list(call.moderationFilter(), call.managementPage()))
            }

            post("/{id}/removal") {
                val incidentId = call.incidentId()
                val authorId = moderation.remove(incidentId)

                try {
                    publishPush(
                        PushEvent(
                            listOf(authorId),
                            incidentId,
                            "A sua ocorrência foi removida pela gestão da plataforma.",
                        ),
                    )
                } catch (erro: Exception) {
                    call.application.log.error("Push da remoção da ocorrência $incidentId não publicado", erro)
                }

                call.respond(HttpStatusCode.NoContent)
            }

            delete("/{id}/removal") {
                moderation.restore(call.incidentId())
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun ApplicationCall.moderationFilter(): ModerationFilter {
    val q = request.queryParameters
    return ModerationFilter(
        text = searchText(),
        isRemoved = q["removed"]?.toBooleanStrictOrNull(),
        onlyFlagged = q["flagged"]?.toBooleanStrictOrNull() ?: false,
        freguesiaId = q["freguesiaId"]?.takeIf { it.isNotBlank() }?.also(::rejectNullCharacter),
    )
}
