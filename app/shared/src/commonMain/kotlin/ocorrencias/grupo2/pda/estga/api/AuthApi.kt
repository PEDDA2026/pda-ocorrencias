package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** Registo, início de sessão e gestão da própria conta. */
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

    suspend fun register(
        name: String,
        email: String,
        password: String,
    ): AppResult<LoginResponse> = client.request("Erro ao criar conta") {
        post("contas") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(name = name, email = email, password = password))
        }
    }

    suspend fun getProfile(): AppResult<AuthUserResponse> =
        client.request("Erro ao carregar o perfil.") {
            get("contas/eu")
        }

    suspend fun updateProfile(
        name: String,
        email: String,
    ): AppResult<AuthUserResponse> =
        client.request("Erro ao atualizar o perfil.") {
            patch("contas/eu") {
                contentType(ContentType.Application.Json)
                setBody(UpdateProfileRequest(name = name, email = email))
            }
        }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): AppResult<Unit> =
        client.request("Erro ao alterar a password.") {
            put("contas/eu/password") {
                contentType(ContentType.Application.Json)
                setBody(
                    ChangePasswordRequest(
                        currentPassword = currentPassword,
                        newPassword = newPassword,
                    )
                )
            }
        }

    suspend fun deleteAccount(): AppResult<Unit> =
        client.request("Erro ao apagar a conta.") {
            delete("contas/eu")
        }
}
