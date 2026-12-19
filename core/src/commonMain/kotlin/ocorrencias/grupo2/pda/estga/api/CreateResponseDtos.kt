package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class CreateResponseRequest(
    val description: String,
    val clientId: String? = null, // UUID chosen by the client: sending it again returns the same response
)

@Serializable
data class CreateResponseResponse(
    val id: Int,
)
