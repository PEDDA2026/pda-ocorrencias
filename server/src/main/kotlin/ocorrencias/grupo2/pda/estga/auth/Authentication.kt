package ocorrencias.grupo2.pda.estga.auth

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import io.ktor.server.routing.routing
import io.ktor.util.AttributeKey
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.repositories.AccountAuthLookup

class AccountBlockedException : RuntimeException(
    "The account is blocked, deleted, or belongs to a blocked entity."
)

private data class VerifiedIdentity(
    val userId: Int
)

internal val ServerSessionKey =
    AttributeKey<ServerSession>("ServerSession")

private class AccountValidationConfig {
    lateinit var accountsRepository: AccountAuthLookup
}

private val AccountValidation = createRouteScopedPlugin(
    name = "AccountValidation",
    createConfiguration = ::AccountValidationConfig
) {
    val repository = pluginConfig.accountsRepository

    on(AuthenticationChecked) { call ->

        val identity = call.principal<VerifiedIdentity>()

        if (identity != null) {

            val account = repository.findAuthData(identity.userId)
                ?: throw AccountBlockedException()

            if (!account.isActive) {
                throw AccountBlockedException()
            }

            val session = ServerSession(
                userId = account.accountId,
                role = account.role,
                entityId = account.entityId
            )

            call.attributes.put(ServerSessionKey, session)
        }
    }
}

fun Application.configureAuthentication(
    jwtService: JwtService,
    accountsRepository: AccountAuthLookup
) {
    install(Authentication) {

        jwt("jwt") {

            realm = "incidents-api"

            verifier(jwtService.verifier)

            validate { credential ->

                val userId = credential.payload
                    .subject
                    ?.toIntOrNull()
                    ?.takeIf { it > 0 }
                    ?: return@validate null

                VerifiedIdentity(userId)
            }

            challenge { _, _ ->

                call.response.headers.append(
                    HttpHeaders.WWWAuthenticate,
                    "Bearer realm=\"incidents-api\""
                )

                call.respond(
                    HttpStatusCode.Unauthorized,
                    ErroApi(
                        codigo = HttpStatusCode.Unauthorized.value,
                        mensagem = "Token inválido, expirado ou em falta.",
                        codigoErro = "AUTENTICACAO_NECESSARIA"
                    )
                )
            }
        }
    }

    routing {
        install(AccountValidation) {
            this.accountsRepository = accountsRepository
        }
    }
}