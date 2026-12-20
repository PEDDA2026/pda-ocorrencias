package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.invalidateIncident
import ocorrencias.grupo2.pda.estga.bd.setInteraction
import ocorrencias.grupo2.pda.estga.bd.validateIncident

/** Opinions of citizens on incidents of others. Every function returns the new total. */
interface IncidentVotes {
    suspend fun validate(incidentId: Int, userId: Int, position: ValidateIncidentRequest): Int

    suspend fun invalidate(incidentId: Int, userId: Int, position: ValidateIncidentRequest): Int

    suspend fun setInteraction(incidentId: Int, userId: Int, isRelevant: Boolean): Int
}

class DatabaseIncidentVotes(private val bd: SessaoBd) : IncidentVotes {
    override suspend fun validate(incidentId: Int, userId: Int, position: ValidateIncidentRequest): Int =
        bd.validateIncident(incidentId, userId, position)

    override suspend fun invalidate(incidentId: Int, userId: Int, position: ValidateIncidentRequest): Int =
        bd.invalidateIncident(incidentId, userId, position)

    override suspend fun setInteraction(incidentId: Int, userId: Int, isRelevant: Boolean): Int =
        bd.setInteraction(incidentId, userId, isRelevant)
}
