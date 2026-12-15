package ocorrencias.grupo2.pda.estga.manager

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ProfileState(
    val entityName: String = "Câmara Municipal de Santa Maria da Feira",
    val name: String = "David Engenheiro",
    val email: String = "david@pda.pt",
    val password:  String = ""
)

class DesktopManagerProfileViewModel(name: String = "", email: String = "") : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileState(name = name, email = email))
    val uiState: StateFlow<ProfileState> = _uiState.asStateFlow()

    fun onNameChanged(newName: String) {
        _uiState.update { it.copy(name = newName) }
    }

    fun onEmailChanged(newEmail: String) {
        _uiState.update { it.copy(email = newEmail) }
    }

    fun onPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(password = newPassword) }
    }

    fun onSave() {
        // Implementar lógica de atualização no backend mais tarde
    }

    fun onCancel() {
        // Restaurar valores iniciais ou recuar na navegação
    }
}
