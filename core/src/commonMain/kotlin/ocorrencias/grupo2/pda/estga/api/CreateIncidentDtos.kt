package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class CreateIncidentRequest(
    val title: String,
    val description: String = "",
    val x: Double, // Longitude, as in IncidentSummaryDto and the incident table
    val y: Double, // Latitude
    val categoryIds: List<Int>,
    val clientId: String? = null, // UUID chosen by the client: sending it again returns the same incident
)

@Serializable
data class CreateIncidentResponse(
    val id: Int,
)
