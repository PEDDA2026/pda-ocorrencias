package ocorrencias.grupo2.pda.estga.technician

import androidx.compose.ui.graphics.Color
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ocorrencias.grupo2.pda.estga.incidents.FakeIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi

data class TechnicianState(
    val techName: String = "João Técnico",
    val entityName: String = "Câmara Municipal de Aveiro",
    val unresolvedIncidents: List<IncidentFeedItem> = emptyList(),
    val completedIncidents: List<IncidentFeedItem> = emptyList(),
    val selectedTab: Int = 0, // 0: Ocorrências, 1: Mapa
)

class TechnicianViewModel(
    private val incidentRepository: IncidentRepository = FakeIncidentRepository(),
) : ViewModelBase() {
    private val _uiState = MutableStateFlow(TechnicianState())
    val uiState: StateFlow<TechnicianState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        val state = IncidentStateUi(id = 1, dbCode = "TECNICO_ATRIBUIDO", label = "TÉCNICO ATRIBUÍDO", textColor = Color.Black, backgroundColor = Color(0xFFEDE7F6))
        val resolvedState = IncidentStateUi(id = 2, dbCode = "FECHADA", label = "FECHADA", textColor = Color.Black, backgroundColor = Color(0xFFE0F2F1))

        val unresolved = listOf(
            IncidentFeedItem(
                id = 1,
                title = "Buraco na via pública perto do centro",
                category = "🕳️ Buraco na via pública",
                state = state,
                freguesiaName = "Glória e Vera Cruz",
                concelhoName = "Aveiro",
                distanceMeters = 0,
                validationsCount = 0,
                likesCount = 0,
                minutesAgo = 17,
            )
        )
        val completed = listOf(
            IncidentFeedItem(
                id = 2,
                title = "Buraco grande na Av. da Universidade",
                category = "🕳️ Buraco na via pública",
                state = resolvedState,
                freguesiaName = "Glória e Vera Cruz",
                concelhoName = "Aveiro",
                distanceMeters = 0,
                validationsCount = 1,
                likesCount = 0,
                minutesAgo = 60,
            )
        )
        _uiState.update { it.copy(unresolvedIncidents = unresolved, completedIncidents = completed) }
    }

    fun onTabSelected(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }
}
