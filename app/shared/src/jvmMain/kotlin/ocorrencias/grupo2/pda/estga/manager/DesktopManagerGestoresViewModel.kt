package ocorrencias.grupo2.pda.estga.manager

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GestorFeedItem(
    val id: Int,
    val name: String,
    val email: String
)

sealed class GestoresRightPanelState {
    data object Create : GestoresRightPanelState()
    data class Edit(val gestor: GestorFeedItem) : GestoresRightPanelState()
}

data class ManagerGestoresState(
    val entityName: String = "Câmara Municipal de Santa Maria da Feira",
    val searchQuery: String = "",
    val gestores: List<GestorFeedItem> = emptyList(),
    val rightPanelState: GestoresRightPanelState = GestoresRightPanelState.Create,
    
    // Estado do Formulário
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class DesktopManagerGestoresViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ManagerGestoresState())
    val uiState: StateFlow<ManagerGestoresState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val mocks = listOf(
            GestorFeedItem(1, "Gestor Rui", "rui@pda.pt"),
            GestorFeedItem(2, "Chico Francisco", "francisco@pda.pt")
        )

        _uiState.update { it.copy(gestores = mocks) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onGestorSelected(gestor: GestorFeedItem) {
        _uiState.update {
            it.copy(
                rightPanelState = GestoresRightPanelState.Edit(gestor),
                formName = gestor.name,
                formEmail = gestor.email,
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null
            )
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = GestoresRightPanelState.Create,
                formName = "",
                formEmail = "",
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName, errorMessage = null) }
    }

    fun onFormEmailChanged(newEmail: String) {
        _uiState.update { it.copy(formEmail = newEmail, errorMessage = null) }
    }

    fun onFormPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(formPassword = newPassword, errorMessage = null) }
    }

    fun onFormConfirmPasswordChanged(newConfirmPassword: String) {
        _uiState.update { it.copy(formConfirmPassword = newConfirmPassword, errorMessage = null) }
    }
}
