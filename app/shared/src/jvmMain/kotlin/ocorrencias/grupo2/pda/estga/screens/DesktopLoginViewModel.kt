package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class DesktopLoginState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class DesktopLoginViewModel(
    private val auth: AuthApi,
    private val sessionStore: SessionStore,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    private val _uiState = MutableStateFlow(DesktopLoginState())
    val uiState: StateFlow<DesktopLoginState> = _uiState.asStateFlow()

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail, errorMessage = null) }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(password = newPassword, errorMessage = null) }
    }

    fun onLoginClicked() {
        val state = _uiState.value
        if (state.isLoading) return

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
                        sessionStore.save(Session(response.token, response.user))
                        null
                    } catch (_: IllegalArgumentException) {
                        "O servidor devolveu uma sessão inválida."
                    } catch (_: IllegalStateException) {
                        "Não foi possível guardar a sessão."
                    }
                }
            }

            val sessionActive = error == null && sessionStore.read() != null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = error,
                    password = if (sessionActive) "" else it.password,
                )
            }
        }
    }
}
