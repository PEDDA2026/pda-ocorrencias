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
import ocorrencias.grupo2.pda.estga.incidents.FeedFilterType
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.incidents.StateRepository

data class IncidentsFeedState(
    val searchQuery: String = "",
    val availableStates: List<IncidentStateUi> = emptyList(),
    val incidents: List<IncidentFeedItem> = emptyList(),
    val selectedTab: MainNavTab = MainNavTab.OCORRENCIAS,
    val isLoading: Boolean = false,
)

class IncidentsFeedViewModel(
    private val stateRepository: StateRepository = ApiStateRepository(),
    private val incidentRepository: IncidentRepository = FakeIncidentRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(IncidentsFeedState())
    val uiState: StateFlow<IncidentsFeedState> = _uiState.asStateFlow()

    init {
        loadFeed()
    }

    fun loadFeed() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            val states = stateRepository.getStates()
            val statesByCode = states.associateBy { it.dbCode }
            val items = incidentRepository.getIncidentsFeed(statesByCode)

            _uiState.update {
                it.copy(
                    availableStates = states,
                    incidents = items,
                    isLoading = false,
                )
            }
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _uiState.update { it.copy(searchQuery = newQuery) }
        //aplicar pesquisa quando as features forem implementadas
    }

    fun onFilterClicked(filter: FeedFilterType) {
        //abrir filtro (Localização, Categorias, Raio)
    }

    fun onTabSelected(tab: MainNavTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        //navegar para As minhas / Alertas / Perfil quando existirem
    }
}
