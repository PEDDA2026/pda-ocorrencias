package ocorrencias.grupo2.pda.estga.admin

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlatformUserFeedItem(
    val id: Int,
    val name: String,
    val email: String,
    val type: String, // "Cidadão", "Entidade", etc.
    val incidentCount: Int,
    val removedCount: Int
)

sealed class AdminUsersRightPanelState {
    data object Create : AdminUsersRightPanelState()
    data class Edit(val user: PlatformUserFeedItem) : AdminUsersRightPanelState()
}

data class AdminUsersState(
    val searchQuery: String = "",
    val users: List<PlatformUserFeedItem> = emptyList(),
    val rightPanelState: AdminUsersRightPanelState = AdminUsersRightPanelState.Create,

    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = ""
)

class DesktopAdminUsersViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AdminUsersState())
    val uiState: StateFlow<AdminUsersState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val mocks = listOf(
            PlatformUserFeedItem(1, "Ana Cidadã", "ana@pda.pt", "Cidadão", 2, 0),
            PlatformUserFeedItem(2, "Carla Cidadã", "carla@pda.pt", "Cidadão", 1, 0),
            PlatformUserFeedItem(3, "Rui Cidadão", "rui@pda.pt", "Cidadão", 2, 0)
        )

        _uiState.update { it.copy(users = mocks) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onUserSelected(user: PlatformUserFeedItem) {
        _uiState.update {
            it.copy(
                rightPanelState = AdminUsersRightPanelState.Edit(user),
                formName = user.name,
                formEmail = user.email,
                formPassword = ""
            )
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = AdminUsersRightPanelState.Create,
                formName = "",
                formEmail = "",
                formPassword = ""
            )
        }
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

    fun onBlockUserClick(user: PlatformUserFeedItem) {
        // Mock de Bloquear Utilizador
    }
}
