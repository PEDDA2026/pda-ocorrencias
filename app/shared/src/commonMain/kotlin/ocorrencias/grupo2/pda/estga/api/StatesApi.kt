package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import ocorrencias.grupo2.pda.estga.defaultServerBaseUrl

class StatesApi(
    private val client: HttpClient = ApiClient.httpClient,
    private val baseUrl: String = defaultServerBaseUrl,
) {
    suspend fun listStates(): AppResult<List<StateDto>> {
        return try {
            val response = client.get("$baseUrl/states")
            if (response.status.isSuccess()) {
                AppResult.Success(response.body<List<StateDto>>())
            } else {
                val rawBody = response.bodyAsText()
                val serverError = runCatching {
                    ApiClient.json.decodeFromString<ApiErrorResponse>(rawBody)
                }.getOrNull()

                AppResult.Error(
                    message = serverError?.mensagem ?: "Erro ao carregar estados (HTTP ${response.status.value}).",
                    statusCode = response.status.value,
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            AppResult.Error("Não foi possível carregar os estados do servidor.")
        }
    }
}
