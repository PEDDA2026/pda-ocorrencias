package ocorrencias.grupo2.pda.estga.auth

import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import ocorrencias.grupo2.pda.estga.repositories.AccountsRepository

class AccountBlockedException : RuntimeException(
    "The account is blocked, deleted, or belongs to a blocked entity."
)

fun Application.configureAuthentication(
    jwtService: JwtService,
    accountsRepository: AccountsRepository
) {
    install(Authentication) {

        jwt("jwt") {

            realm = "incidents-api"

            verifier(jwtService.verifier)

            validate { credential ->

                val userId = credential.payload
                    .subject
                    ?.toIntOrNull()
                    ?: return@validate null

                val account = accountsRepository
                    .findAuthData(userId)
                    ?: throw AccountBlockedException()

                if (!account.isActive) {
                    throw AccountBlockedException()
                }

                ServerSession(
                    userId = account.accountId,
                    role = account.role,
                    entityId = account.entityId
                )
            }
        }
    }
}