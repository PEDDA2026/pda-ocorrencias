package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.updateIncident

/** Edits an incident on behalf of its author; [freguesiaId] is only used when the position changes. */
fun interface IncidentEditor {
    suspend fun update(
        incidentId: Int,
        userId: Int,
        request: UpdateIncidentRequest,
        freguesiaId: String?,
    )
}

class DatabaseIncidentEditor(private val bd: SessaoBd) : IncidentEditor {
    override suspend fun update(
        incidentId: Int,
        userId: Int,
        request: UpdateIncidentRequest,
        freguesiaId: String?,
    ) = bd.updateIncident(incidentId, userId, request, freguesiaId)
}
