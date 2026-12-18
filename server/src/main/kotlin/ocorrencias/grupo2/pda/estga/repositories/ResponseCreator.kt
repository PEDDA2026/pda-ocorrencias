package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.bd.CreatedResponse
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createResponse

/** Answers an incident with photographs that are already stored. */
fun interface ResponseCreator {
    suspend fun create(
        incidentId: Int,
        userId: Int,
        request: CreateResponseRequest,
        photos: List<String>,
    ): CreatedResponse
}

/** Failures follow [reportingPhotoRollback]. */
class DatabaseResponseCreator(private val bd: SessaoBd) : ResponseCreator {
    override suspend fun create(
        incidentId: Int,
        userId: Int,
        request: CreateResponseRequest,
        photos: List<String>,
    ): CreatedResponse = reportingPhotoRollback {
        bd.createResponse(incidentId, userId, request, photos)
    }
}
