package ocorrencias.grupo2.pda.estga.api

/**
 * Fotos: envio e obtenção das fotos das ocorrências e respostas.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
class PhotosApi(
    private val client: ApiClient = ApiClient.default,
)
