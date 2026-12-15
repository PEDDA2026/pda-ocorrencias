package ocorrencias.grupo2.pda.estga.admin

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AdminProfileState(
    val name: String = "Guilherme Engenheiro",
    val email: String = "gui@pda.pt",
    val password: String = ""
)

class DesktopAdminProfileViewModel(name: String = "", email: String = "") : ViewModel() {
    private val _uiState = MutableStateFlow(AdminProfileState(name = name, email = email))
    val uiState: StateFlow<AdminProfileState> = _uiState.asStateFlow()

    fun onNameChanged(newName: String) {
        _uiState.update { it.copy(name = newName) }
    }

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail) }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(password = newPassword) }
    }

    fun onApply() {
        // Mock submissão
    }

    fun onCancel() {
        // Mock revert values ou recuar navegação
    }
}
