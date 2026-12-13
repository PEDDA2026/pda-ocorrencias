package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AlertItem(
    val id: Int,
    val location: String,
    val title: String,
    val timeAgo: String,
    val responseBy: String? = null,
)

data class AlertArea(
    val id: Int,
    val distrito: String,
    val concelho: String,
    val freguesia: String,
)

data class AlertsState(
    val alertOccurrences: List<AlertItem> = listOf(
        AlertItem(1, "Localização", "Ocorrência: Titulo da Ocorrência", "há x tempo")
    ),
    val occurrenceResponses: List<AlertItem> = listOf(
        AlertItem(1, "Localização", "Ocorrência: Titulo da Ocorrência", "há x tempo", "Nome Tecnico - Entidade..."),
    ),
    val configuredAreas: List<AlertArea> = listOf(
        AlertArea(1, "Distrito", "Conselho", "Freguesia")
    ),
    val selectedDistrito: String = "Distrito",
    val selectedConcelho: String = "Conselho",
    val selectedFreguesia: String = "Freguesia",
    val isLoading: Boolean = false,
)

class AlertsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AlertsState())
    val uiState: StateFlow<AlertsState> = _uiState.asStateFlow()

    fun removeArea(areaId: Int) {
        _uiState.update { state ->
            state.copy(configuredAreas = state.configuredAreas.filter { it.id != areaId })
        }
    }

    fun addArea(distrito: String, concelho: String, freguesia: String) {
        _uiState.update { state ->
            val newArea = AlertArea(
                id = (state.configuredAreas.maxOfOrNull { it.id } ?: 0) + 1,
                distrito = distrito,
                concelho = concelho,
                freguesia = freguesia,
            )
            state.copy(configuredAreas = state.configuredAreas + newArea)
        }
    }
}
