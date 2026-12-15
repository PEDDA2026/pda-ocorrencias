package ocorrencias.grupo2.pda.estga.auth

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.repositories.AccountProfileRepository

private val ACCOUNT_EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private const val ACCOUNT_MIN_PASSWORD_LENGTH = 8
private const val ACCOUNT_MAX_PASSWORD_BYTES = 72
private const val ACCOUNT_MAX_NAME_LENGTH = 100
private const val ACCOUNT_MAX_EMAIL_LENGTH = 254

class AccountService(
    private val repository: AccountProfileRepository,
) {
    suspend fun getProfile(userId: Int): AuthUserResponse =
        repository.getProfile(userId)
            ?: throw ErroNegocio(HttpStatusCode.NotFound, "Conta não encontrada.")

    suspend fun updateProfile(
        userId: Int,
        name: String,
        email: String,
    ): AuthUserResponse {
        val normalizedName = name.trim()
        val normalizedEmail = email.trim().lowercase()

        if (normalizedName.isEmpty()) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O nome é obrigatório.",
            )
        }

        if (normalizedName.length > ACCOUNT_MAX_NAME_LENGTH) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O nome não pode exceder $ACCOUNT_MAX_NAME_LENGTH caracteres.",
            )
        }

        if (
            normalizedEmail.isEmpty() ||
            normalizedEmail.length > ACCOUNT_MAX_EMAIL_LENGTH ||
            !ACCOUNT_EMAIL_REGEX.matches(normalizedEmail)
        ) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O endereço de email não é válido.",
            )
        }

        return repository.updateProfile(
            userId = userId,
            name = normalizedName,
            email = normalizedEmail,
        )
    }

    suspend fun changePassword(
        userId: Int,
        currentPassword: String,
        newPassword: String,
    ) {
        if (newPassword.length < ACCOUNT_MIN_PASSWORD_LENGTH) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A nova password deve ter pelo menos $ACCOUNT_MIN_PASSWORD_LENGTH caracteres.",
            )
        }

        if (newPassword.encodeToByteArray().size > ACCOUNT_MAX_PASSWORD_BYTES) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A nova password não pode exceder $ACCOUNT_MAX_PASSWORD_BYTES bytes.",
            )
        }

        if (
            currentPassword.isEmpty() ||
            currentPassword.encodeToByteArray().size > ACCOUNT_MAX_PASSWORD_BYTES
        ) {
            throw ErroNegocio(
                HttpStatusCode.Forbidden,
                "A password atual está incorreta.",
            )
        }

        val currentHash = repository.getPasswordHash(userId)
            ?: throw ErroNegocio(
                HttpStatusCode.Forbidden,
                "A password atual está incorreta.",
            )

        val currentMatches = withContext(Dispatchers.Default) {
            PasswordHasher.verify(currentPassword, currentHash)
        }

        if (!currentMatches) {
            throw ErroNegocio(
                HttpStatusCode.Forbidden,
                "A password atual está incorreta.",
            )
        }

        val newHash = withContext(Dispatchers.Default) {
            PasswordHasher.hash(newPassword)
        }

        repository.changePassword(
            userId = userId,
            passwordHash = newHash,
        )
    }

    suspend fun deleteAccount(userId: Int) {
        repository.deleteAccount(userId)
    }
}
