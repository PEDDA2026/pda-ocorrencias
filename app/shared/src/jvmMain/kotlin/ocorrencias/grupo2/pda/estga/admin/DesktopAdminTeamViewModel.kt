package ocorrencias.grupo2.pda.estga.admin

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AdminTeamMemberItem(
    val id: Int,
    val name: String,
    val email: String,
    val type: String // "Gestor" | "Técnico"
)

data class AdminTeamState(
    val searchQuery: String = "",
    val members: List<AdminTeamMemberItem> = emptyList(),
    val selectedTab: Int = 0, // 0 = Gestores, 1 = Técnicos

    // Formulário de "Criar Conta" genérico
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val formRole: String = "Gestor" // "Gestor" ou "Técnico"
)

class DesktopAdminTeamViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AdminTeamState())
    val uiState: StateFlow<AdminTeamState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val mocks = listOf(
            AdminTeamMemberItem(1, "Francisco Gestor", "franc@pda.pt", "Gestor"),
            AdminTeamMemberItem(2, "Pedro Engenheiro", "pedro@pda.pt", "Gestor"),
            AdminTeamMemberItem(3, "Joaquim Técnico", "tecjoaq@pda.pt", "Técnico"),
            AdminTeamMemberItem(4, "Ivan Técnico", "teciva@pda.pt", "Técnico")
        )

        _uiState.update { it.copy(members = mocks) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onTabSelected(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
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

    fun onFormRoleChanged(newRole: String) {
        _uiState.update { it.copy(formRole = newRole) }
    }
}
