package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** Registo de contas e início de sessão. */
class AuthApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun login(email: String, password: String): AppResult<LoginResponse> =
        client.request("Não foi possível iniciar sessão.") {
            post("contas/sessao") {
                contentType(ContentType.Application.Json)
                setBody(LoginRequest(email = email, password = password))
            }
        }

    suspend fun loginSession(email: String, password: String): AppResult<Session> =
        when (val result = login(email, password)) {
            is AppResult.Success -> AppResult.Success(Session(result.data.token, result.data.user))
            is AppResult.Error -> result
        }

    suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<AuthUserResponse> = client.request("Erro ao criar conta") {
        post("auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(name = name, email = email, password = password))
        }
    }
}
