package ocorrencias.grupo2.pda.estga.auth

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup
import ocorrencias.grupo2.pda.estga.repositories.CitizenRegistrar
import ocorrencias.grupo2.pda.estga.repositories.LoginAccountLookup

private val EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private const val MIN_PASSWORD_LENGTH = 8
private const val MAX_PASSWORD_BYTES = 72
private const val MAX_NAME_LENGTH = 100
private const val MAX_EMAIL_LENGTH = 254

class InvalidCredentialsException : RuntimeException(
    "Invalid email or password."
)

class AuthService internal constructor(
    private val loginAccountLookup: LoginAccountLookup,
    private val accountsRepository: AccountAuthLookup,
    private val jwtService: JwtService,
    private val citizenRegistrar: CitizenRegistrar? = null,
) {
    // Used to perform password verification even when the account
    // does not exist, reducing account enumeration through timing.
    private val dummyPasswordHash =
        PasswordHasher.hash(java.util.UUID.randomUUID().toString())

    suspend fun register(
        name: String,
        email: String,
        password: String,
    ): LoginResponse {
        val registrar = checkNotNull(citizenRegistrar) {
            "Citizen registrar is not configured."
        }

        val normalizedName = name.trim()
        val normalizedEmail = email.trim().lowercase()

        if (normalizedName.isEmpty()) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O nome é obrigatório.",
            )
        }

        if (normalizedName.length > MAX_NAME_LENGTH) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O nome não pode exceder $MAX_NAME_LENGTH caracteres.",
            )
        }

        if (
            normalizedEmail.isEmpty() ||
            normalizedEmail.length > MAX_EMAIL_LENGTH ||
            !EMAIL_REGEX.matches(normalizedEmail)
        ) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "O endereço de email não é válido.",
            )
        }

        if (password.length < MIN_PASSWORD_LENGTH) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A password deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres.",
            )
        }

        if (password.encodeToByteArray().size > MAX_PASSWORD_BYTES) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A password não pode exceder $MAX_PASSWORD_BYTES bytes.",
            )
        }

        val passwordHash = withContext(Dispatchers.Default) {
            PasswordHasher.hash(password)
        }

        val createdUser = registrar.registerCitizen(
            name = normalizedName,
            email = normalizedEmail,
            passwordHash = passwordHash,
        )

        return LoginResponse(
            token = jwtService.generateToken(createdUser.id),
            expiresIn = jwtService.tokenLifetimeSeconds,
            user = createdUser,
        )
    }

    suspend fun login(
        email: String,
        password: String,
    ): LoginResponse {
        val normalizedEmail = email.trim().lowercase()

        val account = loginAccountLookup.findLoginAccount(normalizedEmail)

        val passwordMatches = withContext(Dispatchers.Default) {
            PasswordHasher.verify(
                password,
                account?.passwordHash ?: dummyPasswordHash
            )
        }

        if (account == null || !passwordMatches) {
            throw InvalidCredentialsException()
        }

        val authData = accountsRepository.findAuthData(account.id)
            ?: throw AccountBlockedException()

        if (!authData.isActive) {
            throw AccountBlockedException()
        }

        return LoginResponse(
            token = jwtService.generateToken(account.id),
            expiresIn = jwtService.tokenLifetimeSeconds,
            user = AuthUserResponse(
                id = account.id,
                name = account.name,
                email = account.email,
                role = authData.role,
            )
        )
    }
}
