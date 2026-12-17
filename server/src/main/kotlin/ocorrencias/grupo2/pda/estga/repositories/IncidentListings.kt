package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.listIncidents

sealed interface IncidentScope {
    data object Public : IncidentScope
    data class ReportedBy(val userId: Int) : IncidentScope
    data class AssignedTo(val technicianId: Int) : IncidentScope
}

fun interface IncidentListings {
    suspend fun list(scope: IncidentScope, lat: Double?, lon: Double?): List<IncidentSummaryDto>
}

class DatabaseIncidentListings(
    private val bd: SessaoBd,
) : IncidentListings {
    override suspend fun list(scope: IncidentScope, lat: Double?, lon: Double?): List<IncidentSummaryDto> =
        bd.listIncidents(scope, lat, lon)
}
