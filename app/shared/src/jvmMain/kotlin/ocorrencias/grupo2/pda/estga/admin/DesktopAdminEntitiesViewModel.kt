package ocorrencias.grupo2.pda.estga.admin

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AdminEntityItem(
    val id: Int,
    val name: String,
    val email: String,
    val selectedCategories: Set<String>,
    val actionAreas: List<String> // Mock simplificado de Area
)

sealed class AdminEntitiesRightPanelState {
    data object Create : AdminEntitiesRightPanelState()
    data class Edit(val entity: AdminEntityItem) : AdminEntitiesRightPanelState()
}

data class AdminEntitiesState(
    val searchQuery: String = "",
    val entities: List<AdminEntityItem> = emptyList(),
    val rightPanelState: AdminEntitiesRightPanelState = AdminEntitiesRightPanelState.Create,

    // Lista total de categorias disponíveis no sistema
    val availableCategories: List<String> = emptyList(),

    // Form (Data Binding)
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formSelectedCategories: Set<String> = emptySet(),
    val formActionAreas: List<String> = emptyList()
)

class DesktopAdminEntitiesViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AdminEntitiesState())
    val uiState: StateFlow<AdminEntitiesState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val cats = listOf(
            "💥 Acidente", "🕳️ Buraco na via pública", "🌫️ Condições Adversas",
            "⛰️ Deslizamento de Terras", "🚧 Estrada Cortada", "🔥 Incêndio",
            "🌊 Inundação", "🏗️ Obras na Via", "⚠️ Perigo na Via", "🌳 Queda de Árvore",
            "💧 Rotura de Conduta", "🚗 Veículo Avariado", "❓ Outros", "🟢 Todos"
        )

        val entitiesMock = listOf(
            AdminEntityItem(1, "Câmara Municipal de Aveiro", "cm-aveiro@gmail.pt", setOf("🕳️ Buraco na via pública", "🏗️ Obras na Via"), listOf("Aveiro - Aveiro - Todas")),
            AdminEntityItem(2, "Câmara Municipal de Ílhavo", "cm-ilhavo@gmail.pt", emptySet(), emptyList()),
            AdminEntityItem(3, "Proteção Civil — Distrito de Aveiro", "prociv@gmail.pt", cats.toSet(), listOf("Aveiro - Todos - Todas")),
            AdminEntityItem(4, "PSP — Comando de Aveiro", "psp@gmail.pt", setOf("💥 Acidente", "⚠️ Perigo na Via"), emptyList()),
            AdminEntityItem(5, "Câmara Municipal de Águeda", "cm-agueda@gmail.pt", emptySet(), emptyList())
        )

        _uiState.update {
            it.copy(
                entities = entitiesMock,
                availableCategories = cats
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onEntitySelected(entity: AdminEntityItem) {
        _uiState.update {
            it.copy(
                rightPanelState = AdminEntitiesRightPanelState.Edit(entity),
                formName = entity.name,
                formEmail = entity.email,
                formPassword = "",
                formSelectedCategories = entity.selectedCategories,
                formActionAreas = entity.actionAreas
            )
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = AdminEntitiesRightPanelState.Create,
                formName = "",
                formEmail = "",
                formPassword = "",
                formSelectedCategories = emptySet(),
                formActionAreas = emptyList()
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

    fun toggleCategory(category: String) {
        _uiState.update { state ->
            val current = state.formSelectedCategories.toMutableSet()
            if (current.contains(category)) {
                current.remove(category)
            } else {
                current.add(category)
            }
            state.copy(formSelectedCategories = current)
        }
    }
}
