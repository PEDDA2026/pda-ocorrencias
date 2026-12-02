package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import ocorrencias.grupo2.pda.estga.defaultServerBaseUrl

class AuthApi(
    private val client: HttpClient = ApiClient.httpClient,
    private val baseUrl: String = defaultServerBaseUrl,
) {
    suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<AuthUserResponse> {
        return try {
            val response = client.post("$baseUrl/auth/register") {
                contentType(ContentType.Application.Json)
                setBody(
                    RegisterRequest(
                        name = name,
                        email = email,
                        password = password,
                    )
                )
            }

            if (response.status.isSuccess()) {
                AppResult.Success(response.body<AuthUserResponse>())
            } else {
                val rawBody = response.bodyAsText()
                val serverError = runCatching {
                    ApiClient.json.decodeFromString<ApiErrorResponse>(rawBody)
                }.getOrNull()

                AppResult.Error(
                    message = serverError?.mensagem ?: "Erro ao criar conta (HTTP ${response.status.value}).",
                    statusCode = response.status.value,
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            AppResult.Error(
                message = "Não foi possível ligar ao servidor. Verifique a ligação e tente novamente.",
            )
        }
    }
}