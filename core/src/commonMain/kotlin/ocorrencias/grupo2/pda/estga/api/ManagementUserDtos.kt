package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** An account as seen by a platform manager. [incidentsCount] includes the removed incidents. */
@Serializable
data class ManagedUserDto(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
    val isBlocked: Boolean,
    val entityId: Int? = null,
    val entityName: String? = null,
    val incidentsCount: Int,
    val removedIncidentsCount: Int,
)

/** Body of `PUT /management/users/{id}`; without [password] the account keeps the one it has. */
@Serializable
data class UpdateCitizenRequest(
    val name: String,
    val email: String,
    val password: String? = null,
    val confirmPassword: String? = null,
)

/** Body of `PUT /management/users/{id}/block` and `PUT /management/entities/{id}/block`. */
@Serializable
data class BlockRequest(
    val blocked: Boolean,
)
