package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get

class StatesApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun listStates(): AppResult<List<StateDto>> =
        client.request("Erro ao carregar estados") {
            get("states")
        }
}
