package ocorrencias.grupo2.pda.estga.manager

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

data class ManagerIncidentsState(
    val entityName: String = "Gestor de Entidade",
    val searchQuery: String = "",
    val activeFilters: List<String> = emptyList(),
    val incidents: List<IncidentFeedItem> = emptyList(),
    val selectedIncident: IncidentFeedItem? = null,
    val countPorTratar: Int = 0,
    val countEmAnalise: Int = 0,
    val countResolvidas: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class DesktopManagerIncidentsViewModel(
    private val incidentRepository: IncidentRepository = ApiIncidentRepository(),
    entityName: String = "Gestor de Entidade",
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    private val _uiState = MutableStateFlow(ManagerIncidentsState(entityName = entityName))
    val uiState: StateFlow<ManagerIncidentsState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = incidentRepository.getIncidentsFeedResult()) {
                is AppResult.Success -> {
                    val items = result.data
                    val porTratar = items.count { it.state.dbCode in PENDING_STATE_CODES }
                    val emAnalise = items.count { it.state.dbCode in IN_ANALYSIS_STATE_CODES }
                    val resolvidas = items.count { it.state.dbCode in CLOSED_STATE_CODES }
                    _uiState.update { current ->
                        val refreshedSelection = current.selectedIncident?.let { selected ->
                            items.firstOrNull { it.id == selected.id }
                        }
                        current.copy(
                            incidents = items,
                            selectedIncident = refreshedSelection,
                            countPorTratar = porTratar,
                            countEmAnalise = emAnalise,
                            countResolvidas = resolvidas,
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

    private companion object {
        val PENDING_STATE_CODES = setOf("REPORTADA", "TECNICO_ATRIBUIDO", "TÉCNICO ATRIBUÍDO")
        val IN_ANALYSIS_STATE_CODES = setOf("EM_ANALISE", "EM ANÁLISE")
        val CLOSED_STATE_CODES = setOf("FECHADA")
    }
}
