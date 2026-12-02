package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class StateDto(
    val id: Int,
    val state: String,
    val textColor: String? = null,
    val bgColor: String? = null,
)
