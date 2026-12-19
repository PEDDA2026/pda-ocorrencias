package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** Body of `POST /management/platform-managers` and `POST /management/users`. */
@Serializable
data class CreateAccountRequest(
    val name: String,
    val email: String,
    val password: String,
    val confirmPassword: String,
)

@Serializable
data class PlatformManagerDto(
    val id: Int,
    val name: String,
    val email: String,
)
