package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** An incident in the moderation listing; `incident.isHidden` says whether it is removed. */
@Serializable
data class ManagedIncidentDto(
    val incident: IncidentSummaryDto,
    val invalidationsCount: Int,
)
