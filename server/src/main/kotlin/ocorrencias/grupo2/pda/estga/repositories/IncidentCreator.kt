package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.CreatedIncident
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createIncident

/** Creates an incident with photographs that are already stored. */
fun interface IncidentCreator {
    suspend fun create(
        userId: Int,
        request: CreateIncidentRequest,
        freguesiaId: String?,
        photos: List<String>,
    ): CreatedIncident
}

/** Failures follow [reportingPhotoRollback]. */
class DatabaseIncidentCreator(private val bd: SessaoBd) : IncidentCreator {
    override suspend fun create(
        userId: Int,
        request: CreateIncidentRequest,
        freguesiaId: String?,
        photos: List<String>,
    ): CreatedIncident = reportingPhotoRollback {
        bd.createIncident(userId, request, freguesiaId, photos)
    }
}
