package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.incidents.ApiIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi

data class ManagerIncidentsState(
    val entityName: String = "Câmara Municipal de Santa Maria da Feira",
    val searchQuery: String = "",
    val activeFilters: List<String> = emptyList(),
    val incidents: List<IncidentFeedItem> = emptyList(),
    val selectedIncident: IncidentFeedItem? = null,
    val countPorTratar: Int = 0,
    val countEmAnalise: Int = 0,
    val countResolvidas: Int = 0,
    val isLoading: Boolean = false,
)

class DesktopManagerIncidentsViewModel(
    private val incidentRepository: IncidentRepository = ApiIncidentRepository(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(ManagerIncidentsState())
    val uiState: StateFlow<ManagerIncidentsState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val items = incidentRepository.getIncidentsFeed()
            if (items.isNotEmpty()) {
                val porTratar = items.count { it.state.dbCode == "REPORTADA" || it.state.dbCode == "TECNICO_ATRIBUIDO" }
                val emAnalise = items.count { it.state.dbCode == "EM_ANALISE" || it.state.dbCode == "EM ANÁLISE" }
                val resolvidas = items.count { it.state.dbCode == "FECHADA" }
                _uiState.update {
                    it.copy(
                        incidents = items,
                        countPorTratar = porTratar,
                        countEmAnalise = emAnalise,
                        countResolvidas = resolvidas,
                        isLoading = false,
                    )
                }
            } else {
                loadMocks()
            }
        }
    }

    private fun loadMocks() {
        val stateAtribuido = IncidentStateUi(id = 1, dbCode = "TECNICO_ATRIBUIDO", label = "TÉCNICO ATRIBUÍDO", textColor = Color(0xFF6200EA), backgroundColor = Color(0xFFEDE7F6))
        val stateReportado = IncidentStateUi(id = 2, dbCode = "REPORTADA", label = "REPORTADA", textColor = Color(0xFFE65100), backgroundColor = Color(0xFFFFF3E0))

        val mocks = listOf(
            IncidentFeedItem(
                id = 1,
                title = "Buraco na via pública perto do centro",
                category = "🕳️ Buraco na via pública",
                state = stateAtribuido,
                freguesiaName = "Glória e Vera Cruz",
                concelhoName = "Aveiro",
                distanceMeters = 0,
                validationsCount = 0,
                likesCount = 0,
                minutesAgo = 60
            ),
            IncidentFeedItem(
                id = 2,
                title = "Semáforo apagado na rotunda do Hospital",
                category = "⚠️ Perigo na Via",
                state = stateReportado,
                freguesiaName = "Glória e Vera Cruz",
                concelhoName = "Aveiro",
                distanceMeters = 0,
                validationsCount = 0,
                likesCount = 1,
                minutesAgo = 1440
            ),
            IncidentFeedItem(
                id = 3,
                title = "Árvore caída na Rua de Ílhavo",
                category = "🚧 Estrada Cortada",
                state = stateAtribuido,
                freguesiaName = "Glória e Vera Cruz",
                concelhoName = "Aveiro",
                distanceMeters = 0,
                validationsCount = 0,
                likesCount = 0,
                minutesAgo = 1440
            )
        )

        _uiState.update { state ->
            state.copy(
                incidents = mocks,
                countPorTratar = 3,
                countEmAnalise = 1,
                countResolvidas = 0,
                isLoading = false,
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onIncidentSelected(incident: IncidentFeedItem) {
        _uiState.update { it.copy(selectedIncident = incident) }
    }
}
