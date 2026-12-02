package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthApi

data class CreateAccountState(
    val nome: String = "",
    val email: String = "",
    val password: String = "",
    val confirmaPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val accountCreated: Boolean = false,
)
class CreateAccountViewModel(
    private val authApi: AuthApi = AuthApi(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateAccountState())
    val uiState: StateFlow<CreateAccountState> = _uiState.asStateFlow()

    fun onNomeChanged(newNome: String) {
        _uiState.update { it.copy(nome = newNome, errorMessage = null) }
    }

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail, errorMessage = null) }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(password = newPassword, errorMessage = null) }
    }

    fun onConfirmaPasswordChanged(newConfirmaPassword: String) {
        _uiState.update { it.copy(confirmaPassword = newConfirmaPassword, errorMessage = null) }
    }

    fun onCriarContaClicked() {
        val state = _uiState.value
        if (state.isLoading) return

        val nome = state.nome.trim()
        val email = state.email.trim()
        val password = state.password
        val confirmaPassword = state.confirmaPassword

        val validationError = when {
            nome.isEmpty() -> "Por favor, insira o seu nome."
            email.isEmpty() || !EMAIL_REGEX.matches(email) -> "Por favor, insira um email válido."
            password.length < 8 -> "A password deve ter pelo menos 8 caracteres."
            password != confirmaPassword -> "As passwords não coincidem."
            else -> null
        }

        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            when (val result = authApi.register(nome, email, password)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, accountCreated = true) }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onAccountCreatedHandled() {
        _uiState.update { it.copy(accountCreated = false) }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}