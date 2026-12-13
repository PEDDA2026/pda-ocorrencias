package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.FakeIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.StateRepository

data class AsMinhasState(
    val incidents: List<IncidentFeedItem> = emptyList(),
    val availableStates: List<IncidentStateUi> = emptyList(),
    val isLoading: Boolean = false,
)

class AsMinhasViewModel(
    private val stateRepository: StateRepository = ApiStateRepository(),
    private val incidentRepository: IncidentRepository = FakeIncidentRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(AsMinhasState())
    val uiState: StateFlow<AsMinhasState> = _uiState.asStateFlow()

    init {
        loadMyIncidents()
    }

    fun loadMyIncidents() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val states = stateRepository.getStates()
            val statesByCode = states.associateBy { it.dbCode }
            val items = incidentRepository.getIncidentsFeed(statesByCode)

            _uiState.update {
                it.copy(
                    availableStates = states,
                    incidents = items.take(1),
                    isLoading = false,
                )
            }
        }
    }
}
