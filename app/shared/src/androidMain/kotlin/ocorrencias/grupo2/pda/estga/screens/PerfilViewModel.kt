package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PerfilState(
    val name: String = "Nome",
    val email: String = "exemplo@ua.pt",
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
)

class PerfilViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PerfilState())
    val uiState: StateFlow<PerfilState> = _uiState.asStateFlow()

    fun onNameChanged(newName: String) {
        _uiState.update { it.copy(name = newName) }
    }

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail) }
    }

    fun onCurrentPasswordChanged(pw: String) {
        _uiState.update { it.copy(currentPassword = pw) }
    }

    fun onNewPasswordChanged(pw: String) {
        _uiState.update { it.copy(newPassword = pw) }
    }

    fun onConfirmPasswordChanged(pw: String) {
        _uiState.update { it.copy(confirmPassword = pw) }
    }
}
