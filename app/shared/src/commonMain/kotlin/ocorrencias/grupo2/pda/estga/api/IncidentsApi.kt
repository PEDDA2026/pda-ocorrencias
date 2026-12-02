package ocorrencias.grupo2.pda.estga.api

/**
 * Ocorrências: listar, ver detalhe, criar, editar, votar, validar.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class IncidentsApi(
    private val client: ApiClient = ApiClient.default,
)
