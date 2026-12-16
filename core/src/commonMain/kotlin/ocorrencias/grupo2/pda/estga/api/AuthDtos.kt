package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class AuthUserResponse(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
)

@Serializable
data class LoginResponse(
    val token: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,
    val user: AuthUserResponse,
)

@Serializable
data class UpdateProfileRequest(
    val name: String,
    val email: String,
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
)

/**
 * Mirrors server's ErroApi JSON payload: {"codigo": 409, "mensagem": "..."}
 */
@Serializable
data class ApiErrorResponse(
    val codigo: Int,
    val mensagem: String,
    val codigoErro: String? = null,
)