package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.UnassignTechnicianResult
import ocorrencias.grupo2.pda.estga.bd.transitionIncident
import ocorrencias.grupo2.pda.estga.bd.unassignTechnician

/** Changes the state of an incident or removes an assigned technician. */
interface IncidentTransitions {
    suspend fun transition(incidentId: Int, userId: Int, request: TransitionIncidentRequest): Int

    suspend fun unassignTechnician(
        incidentId: Int,
        userId: Int,
        technicianId: Int,
    ): UnassignTechnicianResult =
        throw UnsupportedOperationException("Remoção de técnico não configurada.")
}

class DatabaseIncidentTransitions(private val bd: SessaoBd) : IncidentTransitions {
    override suspend fun transition(incidentId: Int, userId: Int, request: TransitionIncidentRequest): Int =
        bd.transitionIncident(incidentId, userId, request)

    override suspend fun unassignTechnician(
        incidentId: Int,
        userId: Int,
        technicianId: Int,
    ): UnassignTechnicianResult =
        bd.unassignTechnician(incidentId, userId, technicianId)
}
