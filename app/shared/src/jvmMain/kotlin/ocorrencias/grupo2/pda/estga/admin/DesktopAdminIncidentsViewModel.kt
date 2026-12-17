package ocorrencias.grupo2.pda.estga.admin

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.incidents.ApiIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class AdminIncidentsState(
    val searchQuery: String = "",
    val activeFilters: List<String> = emptyList(),
    val incidents: List<IncidentFeedItem> = emptyList(),
    val selectedIncident: IncidentFeedItem? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class DesktopAdminIncidentsViewModel(
    private val incidentRepository: IncidentRepository = ApiIncidentRepository(),
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    private val _uiState = MutableStateFlow(AdminIncidentsState())
    val uiState: StateFlow<AdminIncidentsState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = incidentRepository.getIncidentsFeedResult()) {
                is AppResult.Success -> {
                    val items = result.data
                    _uiState.update { current ->
                        val refreshedSelection = current.selectedIncident?.let { selected ->
                            items.firstOrNull { it.id == selected.id }
                        }
                        current.copy(
                            incidents = items,
                            selectedIncident = refreshedSelection,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.NoConnection -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Sem ligação ao servidor.",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onIncidentSelected(incident: IncidentFeedItem) {
        _uiState.update { it.copy(selectedIncident = incident) }
    }

    fun onRemoveIncidentClick(incident: IncidentFeedItem) {
        // Implementar no futuro - Chamaria API para soft delete / reject.
    }
}
