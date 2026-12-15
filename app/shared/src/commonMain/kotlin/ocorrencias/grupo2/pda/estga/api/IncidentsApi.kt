package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get

/**
 * Ocorrências e respetivo catálogo de categorias.
 */
class IncidentsApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun listCategories(): AppResult<List<CategoryDto>> =
        client.request("Erro ao carregar categorias.") {
            get("categorias")
        }
}
