package ocorrencias.grupo2.pda.estga.api

/**
 * Entidade: ocorrências da entidade, mapa, equipa e respostas.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class EntityApi(
    private val client: ApiClient = ApiClient.default,
)
