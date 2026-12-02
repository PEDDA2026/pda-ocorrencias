package ocorrencias.grupo2.pda.estga.api

/**
 * Alertas: áreas seguidas pelo cidadão.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class AlertsApi(
    private val client: ApiClient = ApiClient.default,
)
