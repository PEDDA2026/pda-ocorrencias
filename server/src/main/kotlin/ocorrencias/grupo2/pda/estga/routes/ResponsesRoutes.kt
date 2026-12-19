package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.log
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.receiveMultipartRequest
import ocorrencias.grupo2.pda.estga.comum.requireValidClientId
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.photos.withSavedPhotos
import ocorrencias.grupo2.pda.estga.push.PushEvent
import ocorrencias.grupo2.pda.estga.repositories.ResponseCreator

/**
 * Authenticated incident response route (PEDDA-88):
 *
 *   POST /incidents/{id}/responses → 201 CreateResponseResponse (TECHNICIAN, ENTITY_MANAGER)
 *
 * Multipart parts: `dados` (CreateResponseRequest as JSON) and optional `foto0`..`foto5`.
 * The incident author is notified by push; a push failure never fails the request.
 */
fun Route.responsesRoutes(
    creator: ResponseCreator,
    photosStorage: PhotosStorage,
    publishPush: (PushEvent) -> Unit,
) {
    requireRole(Roles.TECHNICIAN, Roles.ENTITY_MANAGER) {
        post("/incidents/{id}/responses") {
            val incidentId = call.parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }
                ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de ocorrência inválido.")

            val (data, photos) = call.receiveMultipartRequest<CreateResponseRequest>(photosStorage)
            if (data.description.isBlank()) {
                throw ErroNegocio(HttpStatusCode.BadRequest, "O texto da resposta é obrigatório.")
            }

            requireValidClientId(data.clientId)

            val created = photosStorage.withSavedPhotos(photos, usesPhotos = { !it.isRepeated }) { refs ->
                creator.create(incidentId, call.user().userId, data, refs)
            }

            if (!created.isRepeated) {
                try {
                    publishPush(
                        PushEvent(
                            userIds = listOf(created.incidentAuthorId),
                            incidentId = incidentId,
                            text = "A sua ocorrência recebeu uma resposta.",
                        ),
                    )
                } catch (erro: Exception) {
                    call.application.log.error("Push da resposta ${created.id} não publicado", erro)
                }
            }

            call.respond(HttpStatusCode.Created, CreateResponseResponse(created.id))
        }
    }
}
