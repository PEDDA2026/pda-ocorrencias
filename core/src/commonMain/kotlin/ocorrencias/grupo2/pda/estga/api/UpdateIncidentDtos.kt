package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** Changes to an incident: a null field stays as it is, and [x] and [y] only change together. */
@Serializable
data class UpdateIncidentRequest(
    val title: String? = null,
    val description: String? = null,
    val x: Double? = null, // Longitude
    val y: Double? = null, // Latitude
    val categoryIds: List<Int>? = null,
)
