package ocorrencias.grupo2.pda.estga.api

/**
 * Técnico: ocorrências atribuídas e respostas no local.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class TechnicianApi(
    private val client: ApiClient = ApiClient.default,
)
