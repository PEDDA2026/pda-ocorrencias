package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.incidents.ApiIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.FeedFilterType
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.incidents.StateRepository
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class IncidentsFeedState(
    val searchQuery: String = "",
    val availableStates: List<IncidentStateUi> = emptyList(),
    val incidents: List<IncidentFeedItem> = emptyList(),
    val selectedTab: MainNavTab = MainNavTab.OCORRENCIAS,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class IncidentsFeedViewModel(
    private val stateRepository: StateRepository = ApiStateRepository(),
    private val incidentRepository: IncidentRepository = ApiIncidentRepository(),
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    private val _uiState = MutableStateFlow(IncidentsFeedState())
    val uiState: StateFlow<IncidentsFeedState> = _uiState.asStateFlow()

    init {
        loadFeed()
    }

    fun loadFeed() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val states = stateRepository.getStates()
            val statesByCode = states.associateBy { it.dbCode }

            when (val result = incidentRepository.getIncidentsFeedResult(statesByCode)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            availableStates = states,
                            incidents = result.data,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.NoConnection -> {
                    _uiState.update {
                        it.copy(
                            availableStates = states,
                            isLoading = false,
                            errorMessage = "Sem ligação ao servidor.",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            availableStates = states,
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _uiState.update { it.copy(searchQuery = newQuery) }
        // aplicar pesquisa quando as features forem implementadas
    }

    fun onFilterClicked(filter: FeedFilterType) {
        // abrir filtro (Localização, Categorias, Raio)
    }

    fun onTabSelected(tab: MainNavTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
