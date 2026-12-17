package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateCountDto
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.entityIncidentCounts
import ocorrencias.grupo2.pda.estga.bd.incidentPage
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter

sealed interface IncidentScope {
    data object Public : IncidentScope
    data class ReportedBy(val userId: Int) : IncidentScope
    data class ForEntity(val entityId: Int) : IncidentScope
    data class AssignedTo(val technicianId: Int) : IncidentScope
}

interface IncidentListings {
    suspend fun list(
        scope: IncidentScope,
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): Page<IncidentSummaryDto>

    suspend fun countsForEntity(entityId: Int): List<StateCountDto> = emptyList()
}

class DatabaseIncidentListings(
    private val bd: SessaoBd,
) : IncidentListings {
    override suspend fun list(
        scope: IncidentScope,
        filter: IncidentFilter,
        page: Int,
        pageSize: Int,
    ): Page<IncidentSummaryDto> = bd.incidentPage(scope, filter, page, pageSize)

    override suspend fun countsForEntity(entityId: Int): List<StateCountDto> =
        bd.entityIncidentCounts(entityId)
}
