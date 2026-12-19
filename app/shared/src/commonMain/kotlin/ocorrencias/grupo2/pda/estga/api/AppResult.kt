package ocorrencias.grupo2.pda.estga.api

/**
 * Resultado de qualquer pedido ao servidor.
 *
 * Quem só quer mostrar o erro usa `is AppResult.Error` e lê `message`.
 * Quem precisa de distinguir (ex.: fila offline, PEDDA-55) olha para o caso concreto:
 * - [Rejected]: o servidor recusou (4xx) — não adianta repetir; `message` vem do servidor.
 * - [ServerFailure]: erro do servidor (5xx) ou resposta inesperada — temporário, pode repetir-se.
 * - [NoConnection]: não foi possível chegar ao servidor (sem rede, timeout) — pode repetir-se.
 *
 * [IncidentsApi.createIncident] e [IncidentsApi.createResponse] só se repetem em segurança com o mesmo `clientId`.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>

    sealed interface Error : AppResult<Nothing> {
        val message: String
        val statusCode: Int?
    }

    /** [errorCode] distingue recusas com o mesmo estado HTTP, por exemplo `CONTA_BLOQUEADA`. */
    data class Rejected(
        override val message: String,
        override val statusCode: Int,
        val errorCode: String? = null,
    ) : Error

    data class ServerFailure(
        override val message: String = "O servidor teve um problema. Tente novamente mais tarde.",
        override val statusCode: Int? = null,
    ) : Error

    data class NoConnection(
        override val message: String = "Não foi possível ligar ao servidor. Verifique a ligação e tente novamente.",
    ) : Error {
        override val statusCode: Int? get() = null
    }
}
