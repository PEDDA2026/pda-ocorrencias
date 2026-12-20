package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.serialization.Serializable

@Serializable
enum class IncidentSortOrder {
    RECENT,
    DISTANCE,
}

@Serializable
data class IncidentFilter(
    val text: String? = null,
    val categoryId: Int? = null,
    val stateId: Int? = null,
    val freguesiaId: String? = null,
    val nearMe: Boolean = false,
    val lat: Double? = null,
    val lon: Double? = null,
    val radiusMeters: Int? = null,
    val withoutTechnician: Boolean? = null,
    val includeClosed: Boolean = true,
    val order: IncidentSortOrder = IncidentSortOrder.RECENT,
) {
    companion object {
        const val DEFAULT_PAGE = 1
        const val DEFAULT_PAGE_SIZE = 20
        const val MAX_PAGE_SIZE = 50
    }
}
