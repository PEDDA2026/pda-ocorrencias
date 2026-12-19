package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher

private val EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private const val MIN_PASSWORD_LENGTH = 8
private const val MAX_PASSWORD_BYTES = 72
private const val MAX_NAME_LENGTH = 100
private const val MAX_EMAIL_LENGTH = 254

/** Account fields accepted by the `/management` routes, with the same rules as the public registration. */
internal fun validateAccountName(rawName: String): String = validateRequiredName(rawName, MAX_NAME_LENGTH)

internal fun validateAccountEmail(rawEmail: String): String {
    val email = rawEmail.trim().lowercase()
    if (email.length > MAX_EMAIL_LENGTH || !EMAIL_REGEX.matches(email)) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "O endereço de email não é válido.")
    }
    return email
}

internal suspend fun validateAndHashPassword(password: String, confirmPassword: String): String {
    if (password.length < MIN_PASSWORD_LENGTH) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "A password deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres.",
        )
    }
    if (password.encodeToByteArray().size > MAX_PASSWORD_BYTES) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "A password não pode exceder $MAX_PASSWORD_BYTES bytes.")
    }
    if (password != confirmPassword) {
        throw ErroNegocio(HttpStatusCode.BadRequest, "A confirmação da password não coincide.")
    }
    return withContext(Dispatchers.Default) { PasswordHasher.hash(password) }
}
