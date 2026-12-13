package ocorrencias.grupo2.pda.estga.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.LoginResponse
import ocorrencias.grupo2.pda.estga.repositories.LoginAccountLookup
import ocorrencias.grupo2.pda.estga.bd.findLoginAccount
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup

class InvalidCredentialsException : RuntimeException(
    "Invalid email or password."
)

class AuthService internal constructor(
    private val loginAccountLookup: LoginAccountLookup,
    private val accountsRepository: AccountAuthLookup,
    private val jwtService: JwtService,
) {
    // Used to perform password verification even when the account
    // does not exist, reducing account enumeration through timing.
    private val dummyPasswordHash =
        PasswordHasher.hash(java.util.UUID.randomUUID().toString())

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