package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.incidentPage
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter

interface IncidentsRepository {
    suspend fun listIncidents(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): Page<IncidentSummaryDto>

    /** Null when the incident does not exist or is hidden from [userId]; a null [userId] is an anonymous visitor. */
    suspend fun getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto?
}

class DatabaseIncidentsRepository(
    private val bd: SessaoBd,
) : IncidentsRepository {
    override suspend fun listIncidents(
        filter: IncidentFilter,
        page: Int,
        pageSize: Int,
    ): Page<IncidentSummaryDto> = bd.incidentPage(IncidentScope.Public, filter, page, pageSize)

    override suspend fun getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto? =
        bd.getIncidentDetail(id, userId)
}
