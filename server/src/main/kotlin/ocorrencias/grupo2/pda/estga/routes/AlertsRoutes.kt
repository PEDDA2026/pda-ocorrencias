package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.MarkNotificationReadRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.AlertsRepository
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

private val VALID_AREA_TYPES = setOf(
    AlertAreaRequest.TYPE_DISTRITO,
    AlertAreaRequest.TYPE_CONCELHO,
    AlertAreaRequest.TYPE_FREGUESIA,
)

private const val DEFAULT_NOTIFICATIONS_LIMIT = 50
private const val MAX_NOTIFICATIONS_LIMIT = 200
private const val MAX_AREA_ID_LENGTH = 6

/**
 * Rotas de áreas de alerta (apenas CIDADAO) e notificações (qualquer conta ativa) — PEDDA-22 / PEDDA-91.
 *
 *   GET    /contas/eu/areas-alerta           → 200 List<AlertAreaDto>
 *   POST   /contas/eu/areas-alerta           → 204 No Content
 *   DELETE /contas/eu/areas-alerta           → 204 No Content (query params ou JSON body)
 *   GET    /notificacoes?desde=&limite=      → 200 List<NotificationDto>
 *   PATCH  /notificacoes/{id}                → 204 No Content
 */
fun Route.alertsRoutes(alerts: AlertsRepository) {
    requireRole(Roles.CITIZEN) {
        route("/contas/eu/areas-alerta") {
            get {
                val areas = alerts.listAlertAreas(call.user().userId)
                call.respond(HttpStatusCode.OK, areas)
            }

            post {
                val request = call.receive<AlertAreaRequest>()
                val (type, areaId) = validateAreaRequest(request.type, request.areaId)
                alerts.followArea(call.user().userId, type, areaId)
                call.respond(HttpStatusCode.NoContent)
            }

            delete {
                val queryType = call.request.queryParameters["type"]
                    ?: call.request.queryParameters["tipo"]
                val queryAreaId = call.request.queryParameters["areaId"]
                    ?: call.request.queryParameters["area_id"]

                val (rawType, rawAreaId) = if (queryType != null || queryAreaId != null) {
                    queryType.orEmpty() to queryAreaId.orEmpty()
                } else {
                    val body = call.receive<AlertAreaRequest>()
                    body.type to body.areaId
                }

                val (type, areaId) = validateAreaRequest(rawType, rawAreaId)
                alerts.unfollowArea(call.user().userId, type, areaId)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }

    authenticate("jwt") {
        route("/notificacoes") {
            get {
                val since = call.request.queryParameters["desde"]
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(::parseSinceTimestamp)

                val limit = call.request.queryParameters["limite"]
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(::parseLimit)
                    ?: DEFAULT_NOTIFICATIONS_LIMIT

                val items = alerts.listNotifications(
                    userId = call.user().userId,
                    since = since,
                    limit = limit,
                )
                call.respond(HttpStatusCode.OK, items)
            }

            patch("/{id}") {
                val notificationId = call.parameters["id"]
                    ?.toIntOrNull()
                    ?.takeIf { it > 0 }
                    ?: throw ErroNegocio(
                        HttpStatusCode.BadRequest,
                        "Id de notificação inválido.",
                    )

                val request = call.receive<MarkNotificationReadRequest>()
                alerts.markNotificationRead(
                    userId = call.user().userId,
                    notificationId = notificationId,
                    isRead = request.isRead,
                )
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun validateAreaRequest(type: String, areaId: String): Pair<String, String> {
    val normalizedType = type.trim().uppercase()
    if (normalizedType !in VALID_AREA_TYPES) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "Tipo de área inválido. Use DISTRITO, CONCELHO ou FREGUESIA.",
        )
    }

    val normalizedAreaId = areaId.trim()
    if (normalizedAreaId.isEmpty() || normalizedAreaId.length > MAX_AREA_ID_LENGTH) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "Identificador de área inválido.",
        )
    }

    return normalizedType to normalizedAreaId
}

private fun parseSinceTimestamp(value: String): OffsetDateTime =
    try {
        OffsetDateTime.parse(value)
    } catch (_: DateTimeParseException) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "Parâmetro 'desde' inválido. Use formato ISO-8601 (ex.: 2026-01-01T00:00:00Z).",
        )
    }

private fun parseLimit(value: String): Int {
    val parsed = value.toIntOrNull()
        ?: throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "Parâmetro 'limite' inválido.",
        )

    if (parsed !in 1..MAX_NOTIFICATIONS_LIMIT) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O limite deve estar entre 1 e $MAX_NOTIFICATIONS_LIMIT.",
        )
    }

    return parsed
}
