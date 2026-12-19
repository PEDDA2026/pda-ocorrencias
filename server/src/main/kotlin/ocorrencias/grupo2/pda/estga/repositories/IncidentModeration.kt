package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.managementIncidents
import ocorrencias.grupo2.pda.estga.bd.removeIncident
import ocorrencias.grupo2.pda.estga.bd.restoreIncident

data class ModerationFilter(
    val text: String? = null,
    /** Null lists both visible and removed incidents. */
    val isRemoved: Boolean? = null,
    val onlyFlagged: Boolean = false,
    val freguesiaId: String? = null,
)

/** Removal and restoration of incidents by platform managers. */
interface IncidentModeration {
    suspend fun list(filter: ModerationFilter, request: PageRequest): Page<ManagedIncidentDto>

    /** Returns the id of the author. */
    suspend fun remove(incidentId: Int): Int
    suspend fun restore(incidentId: Int)
}

/** [flaggedInvalidations]: how many invalidations make an incident flagged. */
class DatabaseIncidentModeration(
    private val bd: SessaoBd,
    private val flaggedInvalidations: Int,
) : IncidentModeration {
    override suspend fun list(filter: ModerationFilter, request: PageRequest) =
        bd.managementIncidents(filter, flaggedInvalidations.takeIf { filter.onlyFlagged }, request)

    override suspend fun remove(incidentId: Int) = bd.removeIncident(incidentId)
    override suspend fun restore(incidentId: Int) = bd.restoreIncident(incidentId)
}
