package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** Resposta de `GET /categorias`. */
@Serializable
data class CategoryDto(
    val id: Int,
    val name: String = "",
    val radiusMeters: Int = 0,
) {
    val category: String get() = name
    val validationRadius: Double get() = radiusMeters.toDouble()
}
