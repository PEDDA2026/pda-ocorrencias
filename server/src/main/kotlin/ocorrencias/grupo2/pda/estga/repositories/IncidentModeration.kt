package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.FalseReportThreshold
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.managementIncidents
import ocorrencias.grupo2.pda.estga.bd.removeIncident
import ocorrencias.grupo2.pda.estga.bd.restoreIncident

data class ModerationFilter(
    val text: String? = null,
    val isRemoved: Boolean? = null,
    val onlyFlagged: Boolean = false,
    val freguesiaId: String? = null,
)

interface IncidentModeration {
    suspend fun list(filter: ModerationFilter, request: PageRequest): Page<ManagedIncidentDto>
    suspend fun remove(incidentId: Int): Int
    suspend fun restore(incidentId: Int)
}

class DatabaseIncidentModeration(
    private val bd: SessaoBd,
    private val falseReportThreshold: FalseReportThreshold = FalseReportThreshold.DEFAULT,
) : IncidentModeration {
    override suspend fun list(filter: ModerationFilter, request: PageRequest) =
        bd.managementIncidents(filter, falseReportThreshold, request)

    override suspend fun remove(incidentId: Int) = bd.removeIncident(incidentId)
    override suspend fun restore(incidentId: Int) = bd.restoreIncident(incidentId)
}
