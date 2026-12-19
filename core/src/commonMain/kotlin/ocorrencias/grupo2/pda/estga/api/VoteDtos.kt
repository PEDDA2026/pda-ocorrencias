package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** Where the person is when confirming an incident. */
@Serializable
data class ValidateIncidentRequest(
    val x: Double, // Longitude, as in CreateIncidentRequest
    val y: Double, // Latitude
)

@Serializable
data class ValidationsCountDto(
    val validationsCount: Int,
)

@Serializable
data class InteractionsCountDto(
    val interactionsCount: Int,
)
