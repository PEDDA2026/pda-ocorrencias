package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class Page<T>(
    val items: List<T>,
    val total: Long,
    val page: Int,
    val pageSize: Int,
    val hasMore: Boolean,
)
