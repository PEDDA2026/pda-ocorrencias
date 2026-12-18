package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class CreateIncidentRequest(
    val title: String,
    val description: String = "",
    val x: Double, // Longitude, as in IncidentSummaryDto and the incident table
    val y: Double, // Latitude
    val categoryIds: List<Int>,
)

@Serializable
data class CreateIncidentResponse(
    val id: Int,
)
