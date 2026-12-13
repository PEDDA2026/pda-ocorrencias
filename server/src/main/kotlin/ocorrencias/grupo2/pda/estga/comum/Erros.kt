package ocorrencias.grupo2.pda.estga.comum

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import kotlinx.serialization.Serializable
import org.postgresql.util.PSQLException

import ocorrencias.grupo2.pda.estga.auth.AccountBlockedException
import ocorrencias.grupo2.pda.estga.auth.AuthenticationRequiredException
import ocorrencias.grupo2.pda.estga.auth.InsufficientRoleException
import ocorrencias.grupo2.pda.estga.auth.InvalidCredentialsException
import io.ktor.server.plugins.PayloadTooLargeException

@Serializable
data class ErroApi(
    val codigo: Int,
    val mensagem: String,
    val codigoErro: String? = null,
)

class ErroNegocio(
    val codigoHttp: HttpStatusCode,
    override val message: String,
) : RuntimeException(message) {

    constructor(
        codigoHttp: Int,
        mensagem: String
    ) : this(
        HttpStatusCode.fromValue(codigoHttp),
        mensagem
    )
}

private val SQLSTATE_NEGOCIO = Regex("^PD([45][0-9]{2})$")

fun Application.instalarErros() {
    install(StatusPages) {

        // Authentication required
        exception<AuthenticationRequiredException> { call, _ ->
            call.respond(
                HttpStatusCode.Unauthorized,
                ErroApi(
                    codigo = HttpStatusCode.Unauthorized.value,
                    mensagem = "É necessário iniciar sessão.",
                    codigoErro = "AUTENTICACAO_NECESSARIA",
                ),
            )
        }

        // Insufficient permissions
        exception<InsufficientRoleException> { call, _ ->
            call.respond(
                HttpStatusCode.Forbidden,
                ErroApi(
                    codigo = HttpStatusCode.Forbidden.value,
                    mensagem = "Não possui permissões para esta operação.",
                    codigoErro = "ACESSO_NEGADO",
                ),
            )
        }

        // Blocked or inactive account
        exception<AccountBlockedException> { call, _ ->
            call.respond(
                HttpStatusCode.Forbidden,
                ErroApi(
                    codigo = HttpStatusCode.Forbidden.value,
                    mensagem = "A conta encontra-se inativa ou bloqueada.",
                    codigoErro = "CONTA_BLOQUEADA",
                ),
            )
        }

        // Request body exceeds the allowed size
        exception<PayloadTooLargeException> { call, _ ->
            call.respond(
                HttpStatusCode.PayloadTooLarge,
                ErroApi(
                        codigo = HttpStatusCode.PayloadTooLarge.value,
                        mensagem = "O pedido excede o tamanho máximo permitido.",
                        codigoErro = "PEDIDO_DEMASIADO_GRANDE",
                ),
            )
        }

        // Invalid request body
        exception<BadRequestException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErroApi(
                    codigo = HttpStatusCode.BadRequest.value,
                    mensagem = "Corpo do pedido inválido.",
                ),
            )
        }

        // Known business errors
        exception<ErroNegocio> { call, erro ->
            call.respond(
                erro.codigoHttp,
                ErroApi(
                    codigo = erro.codigoHttp.value,
                    mensagem = erro.message,
                ),
            )
        }

        // Invalid Credentials
        exception<InvalidCredentialsException> { call, _ ->
            call.respond(
                HttpStatusCode.Unauthorized,
                ErroApi(
                    codigo = HttpStatusCode.Unauthorized.value,
                    mensagem = "Email ou password inválidos.",
                    codigoErro = "CREDENCIAIS_INVALIDAS",
                )
            )
        }

        // Unexpected errors and PostgreSQL business errors
        exception<Throwable> { call, causa ->

            val erroProcedure = traduzirErroProcedure(causa)

            if (erroProcedure != null) {
                call.respond(
                    erroProcedure.codigoHttp,
                    ErroApi(
                        codigo = erroProcedure.codigoHttp.value,
                        mensagem = erroProcedure.message,
                    ),
                )
            } else {
                this@instalarErros.log.error(
                    "Erro inesperado no pedido",
                    causa
                )

                call.respond(
                    HttpStatusCode.InternalServerError,
                    ErroApi(
                        codigo = HttpStatusCode.InternalServerError.value,
                        mensagem = "Erro interno do servidor.",
                    ),
                )
            }
        }
    }
}

internal fun traduzirErroProcedure(
    causa: Throwable
): ErroNegocio? {

    var atual: Throwable? = causa

    while (atual != null) {

        if (atual is PSQLException) {

            val match = atual.sqlState
                ?.let { SQLSTATE_NEGOCIO.matchEntire(it) }
                ?: return null

            val codigoHttp = match.groupValues[1].toInt()

            val serverMsg: String? =
                atual.serverErrorMessage?.message

            val rawMsg: String? = atual.message

            val mensagem =
                serverMsg?.takeIf { it.isNotBlank() }
                    ?: rawMsg?.takeIf { it.isNotBlank() }
                    ?: "Erro na operação."

            return ErroNegocio(
                codigoHttp,
                mensagem
            )
        }

        atual = atual.cause
    }

    return null
}
