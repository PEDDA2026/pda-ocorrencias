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
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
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
 * Without `removed` the listing has visible and removed incidents; `flagged=true` keeps those
 * flagged as possible false reports (PDA_MIN_VOTOS_FALSO_REPORTE total votes and
 * PDA_PERCENTAGEM_INVALIDACOES_FALSO_REPORTE% invalidations). The author is notified of a removal
 * only by push, and a push failure never fails the request.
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

private val FREGUESIA_ID_REGEX = Regex("^[0-9]{4}([0-9]{2}|[A-Z]{2})$")

private fun ApplicationCall.moderationFilter(): ModerationFilter =
    ModerationFilter(
        text = searchText(),
        isRemoved = strictBooleanQueryParam("removed"),
        onlyFlagged = strictBooleanQueryParam("flagged") ?: false,
        freguesiaId = freguesiaIdQueryParam(),
    )

private fun ApplicationCall.strictBooleanQueryParam(name: String): Boolean? {
    val raw = request.queryParameters[name]?.takeIf { it.isNotBlank() } ?: return null
    return raw.toBooleanStrictOrNull()
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Parâmetro '$name' inválido. Use 'true' ou 'false'.")
}

private fun ApplicationCall.freguesiaIdQueryParam(): String? {
    val value = request.queryParameters["freguesiaId"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    rejectNullCharacter(value)
    if (!FREGUESIA_ID_REGEX.matches(value)) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "Código de freguesia inválido.")
    }
    return value
}
