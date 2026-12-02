package ocorrencias.grupo2.pda.estga.api

/**
 * Geografia: distritos, concelhos e freguesias.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class GeoApi(
    private val client: ApiClient = ApiClient.default,
)
