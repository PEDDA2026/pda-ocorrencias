package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class TransitionIncidentRequest(
    val state: String, // Target state, one of IncidentStates
    val technicianId: Int? = null, // Only when assigning a technician
)
