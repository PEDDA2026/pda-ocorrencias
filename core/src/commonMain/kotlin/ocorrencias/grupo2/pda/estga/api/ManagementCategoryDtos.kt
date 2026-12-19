package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** Body of `POST /management/categories` and `PUT /management/categories/{id}`. */
@Serializable
data class SaveCategoryRequest(
    val name: String,
    val radiusMeters: Int,
)
