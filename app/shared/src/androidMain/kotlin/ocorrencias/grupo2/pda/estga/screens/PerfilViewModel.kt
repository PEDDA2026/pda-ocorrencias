package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PerfilState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
)

class PerfilViewModel : ViewModelBase() {
    private val _uiState = MutableStateFlow(PerfilState())
    val uiState: StateFlow<PerfilState> = _uiState.asStateFlow()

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
