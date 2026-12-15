package ocorrencias.grupo2.pda.estga.admin

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlatformManagerItem(
    val id: Int,
    val name: String,
    val email: String
)

data class AdminPlatformManagersState(
    val searchQuery: String = "",
    val managers: List<PlatformManagerItem> = emptyList(),

    // Formulario de "Criar Conta"
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = ""
)

class DesktopAdminPlatformManagersViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AdminPlatformManagersState())
    val uiState: StateFlow<AdminPlatformManagersState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val mocks = listOf(
            PlatformManagerItem(1, "Bernardo Gestor da Plataforma", "berna@pda.pt"),
            PlatformManagerItem(2, "Rui Gestor da Plataforma", "rui@pda.pt")
        )

        _uiState.update { it.copy(managers = mocks) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName) }
    }

    fun onFormEmailChanged(newEmail: String) {
        _uiState.update { it.copy(formEmail = newEmail) }
    }

    fun onFormPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(formPassword = newPassword) }
    }

    fun onFormConfirmPasswordChanged(newConfirmPassword: String) {
        _uiState.update { it.copy(formConfirmPassword = newConfirmPassword) }
    }
}
