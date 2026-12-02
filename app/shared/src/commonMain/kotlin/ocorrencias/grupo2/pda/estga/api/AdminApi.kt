package ocorrencias.grupo2.pda.estga.api

/**
 * Gestão da plataforma: utilizadores, entidades, gestores e moderação.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class AdminApi(
    private val client: ApiClient = ApiClient.default,
)
