package ocorrencias.grupo2.pda.estga.admin

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AdminCategoryItem(
    val id: Int,
    val nameWithIcon: String,
    val description: String,
    val radiusKm: Double
)

sealed class AdminCategoriesRightPanelState {
    data object Create : AdminCategoriesRightPanelState()
    data class Edit(val category: AdminCategoryItem) : AdminCategoriesRightPanelState()
}

data class AdminCategoriesState(
    val categories: List<AdminCategoryItem> = emptyList(),
    val rightPanelState: AdminCategoriesRightPanelState = AdminCategoriesRightPanelState.Create,

    // Formulário (Data Binding)
    val formName: String = "",
    val formDescription: String = "",
    val formRadiusKm: String = ""
)

class DesktopAdminCategoriesViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AdminCategoriesState())
    val uiState: StateFlow<AdminCategoriesState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val mocks = listOf(
            AdminCategoryItem(1, "💥 Acidente", "Colisões e despistes.", 1.0),
            AdminCategoryItem(2, "🕳️ Buraco na via pública", "Danos graves no piso que coloquem viaturas e peões em risco.", 1.0),
            AdminCategoryItem(3, "🌫️ Condições Adversas", "Gelo na pista, neve, ou nevoeiro denso que comprometa gravemente a visibilidade.", 5.0),
            AdminCategoryItem(4, "⛰️ Deslizamento de Terras", "Derrocadas, barreiras que cederam.", 5.0),
            AdminCategoryItem(5, "🚧 Estrada Cortada", "Vias totalmente bloqueadas ou com trânsito alternado/condicionado.", 1.0),
            AdminCategoryItem(6, "🔥 Incêndio", "Florestal, urbano ou viatura a arder.", 15.0),
            AdminCategoryItem(7, "🌊 Inundação", "Lençóis de água perigosos, ribeiras que transbordaram ou estradas submersas.", 10.0),
            AdminCategoryItem(8, "🏗️ Obras na Via", "Trabalhos mal sinalizados, valas abertas ou desvios perigosos.", 5.0),
            AdminCategoryItem(9, "⚠️ Perigo na Via", "Animais soltos, destroços, derramamento de óleo, ou carga caída na estrada.", 1.0)
        )

        _uiState.update { it.copy(categories = mocks) }
    }

    fun onCategorySelected(category: AdminCategoryItem) {
        _uiState.update {
            it.copy(
                rightPanelState = AdminCategoriesRightPanelState.Edit(category),
                formName = category.nameWithIcon,
                formDescription = category.description,
                formRadiusKm = category.radiusKm.toString()
            )
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = AdminCategoriesRightPanelState.Create,
                formName = "",
                formDescription = "",
                formRadiusKm = ""
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName) }
    }

    fun onFormDescriptionChanged(newDesc: String) {
        _uiState.update { it.copy(formDescription = newDesc) }
    }

    fun onFormRadiusChanged(newRadius: String) {
        _uiState.update { it.copy(formRadiusKm = newRadius) }
    }
}
