package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class ManagedEntitySummaryDto(
    val id: Int,
    val name: String,
    val isBlocked: Boolean,
)

/** A freguesia where the entity operates. */
@Serializable
data class EntityAreaDto(
    val freguesiaId: String,
    val freguesiaName: String,
    val concelhoId: String,
    val concelhoName: String,
    val distritoId: String,
    val distritoName: String,
)

@Serializable
data class ManagedEntityDto(
    val id: Int,
    val name: String,
    val isBlocked: Boolean,
    val categories: List<CategoryDto>,
    val areas: List<EntityAreaDto>,
)

/** An area to cover: [type] is one of the `AlertAreaRequest.TYPE_*` values. */
@Serializable
data class EntityAreaRequest(
    val type: String,
    val id: String,
)

/** Body of `POST /management/entities` and `PUT /management/entities/{id}`, which replaces categories and areas. */
@Serializable
data class SaveEntityRequest(
    val name: String,
    val categoryIds: List<Int>,
    val areas: List<EntityAreaRequest>,
)

@Serializable
data class EntityTeamMemberDto(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
    val isBlocked: Boolean,
)

@Serializable
data class CreateTeamMemberRequest(
    val role: String,
    val name: String,
    val email: String,
    val password: String,
    val confirmPassword: String,
)

/** [role] identifies the member and is not changed; null fields stay as they are. */
@Serializable
data class UpdateTeamMemberRequest(
    val role: String,
    val name: String? = null,
    val email: String? = null,
    val password: String? = null,
    val confirmPassword: String? = null,
)
