package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val name: String,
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

/**
 * Mirrors server's ErroApi JSON payload: {"codigo": 409, "mensagem": "..."}
 */
@Serializable
data class ApiErrorResponse(
    val codigo: Int,
    val mensagem: String,
)