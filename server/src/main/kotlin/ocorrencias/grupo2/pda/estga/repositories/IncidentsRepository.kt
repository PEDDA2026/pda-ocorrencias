package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.getIncidentDetail
import ocorrencias.grupo2.pda.estga.bd.listIncidents

interface IncidentsRepository {
    suspend fun listIncidents(
        userLat: Double? = null,
        userLon: Double? = null,
    ): List<IncidentSummaryDto>

    suspend fun getIncidentDetail(id: Int): IncidentDetailDto?
}

class DatabaseIncidentsRepository(
    private val bd: SessaoBd,
) : IncidentsRepository {
    override suspend fun listIncidents(
        userLat: Double?,
        userLon: Double?,
    ): List<IncidentSummaryDto> = bd.listIncidents(IncidentScope.Public, userLat, userLon)

    override suspend fun getIncidentDetail(id: Int): IncidentDetailDto? =
        bd.getIncidentDetail(id)
}
