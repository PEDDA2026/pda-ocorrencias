package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.SessionStore

data class LoginState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val authenticated: Boolean = false,
)

class LoginViewModel(
    private val auth: AuthApi,
    private val sessionStore: SessionStore,
) : ViewModelBase() {
    private val _uiState = MutableStateFlow(LoginState())
    val uiState = _uiState.asStateFlow()

    fun onEmailChanged(email: String) {
        _uiState.update { it.copy(email = email, errorMessage = null) }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(password = password, errorMessage = null) }
    }

    fun onLoginClicked() {
        val state = _uiState.value
        if (state.isLoading || state.authenticated) return

        val email = state.email.trim()
        if (email.isEmpty() || state.password.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Introduz o email e a palavra-passe.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        scope.launch {
            val error = when (val result = auth.login(email, state.password)) {
                is AppResult.Error -> result.message
                is AppResult.Success -> {
                    val response = result.data
                    try {
                        withContext(Dispatchers.IO) {
                            sessionStore.save(Session(response.token, response.user))
                        }
                        null
                    } catch (_: IllegalArgumentException) {
                        "O servidor devolveu uma sessão inválida."
                    } catch (_: IllegalStateException) {
                        "Não foi possível guardar a sessão neste dispositivo."
                    }
                }
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = error,
                    authenticated = error == null,
                    password = if (error == null) "" else it.password,
                )
            }
        }
    }
}
