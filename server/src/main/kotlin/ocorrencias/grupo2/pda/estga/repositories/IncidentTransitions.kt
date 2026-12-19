package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.transitionIncident

/** Changes the state of an incident and returns the id of its author. */
fun interface IncidentTransitions {
    suspend fun transition(incidentId: Int, userId: Int, request: TransitionIncidentRequest): Int
}

class DatabaseIncidentTransitions(private val bd: SessaoBd) : IncidentTransitions {
    override suspend fun transition(incidentId: Int, userId: Int, request: TransitionIncidentRequest): Int =
        bd.transitionIncident(incidentId, userId, request)
}
