package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class CreateResponseRequest(
    val description: String,
)

@Serializable
data class CreateResponseResponse(
    val id: Int,
)
