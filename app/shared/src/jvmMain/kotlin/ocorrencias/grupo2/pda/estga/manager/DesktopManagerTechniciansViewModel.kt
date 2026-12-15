package ocorrencias.grupo2.pda.estga.manager

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem

// --- Modelos Locais (Mocks) ---
data class TechnicianFeedItem(
    val id: Int,
    val name: String,
    val email: String,
    val assignedIncidentsCount: Int,
    val status: String // "Disponível" | "No terreno"
)

data class TechnicianResponseItem(
    val incidentTitle: String,
    val incidentId: Int,
    val responderName: String,
    val timeAgo: String,
    val responseText: String
)

sealed class RightPanelState {
    data object Create : RightPanelState()
    data class Details(val technician: TechnicianFeedItem) : RightPanelState()
    data class Assign(val technician: TechnicianFeedItem) : RightPanelState()
}

// --- Estado da UI ---
data class ManagerTechniciansState(
    val entityName: String = "Câmara Municipal de Santa Maria da Feira",
    val searchQuery: String = "",
    val activeFilter: String = "Todas", // "Todas", "Disponíveis", "No terreno"
    val technicians: List<TechnicianFeedItem> = emptyList(),

    // Estatísticas
    val countTotal: Int = 0,
    val countAvailable: Int = 0,
    val countInField: Int = 0,

    // Painel da Direita
    val rightPanelState: RightPanelState = RightPanelState.Create,

    // Dados de detalhe (Mocks associados ao técnico selecionado)
    val assignedIncidents: List<IncidentFeedItem> = emptyList(),
    val historicalResponses: List<TechnicianResponseItem> = emptyList(),

    // Dados de atribuição (Ocorrências em aberto gerais)
    val openIncidentsToAssign: List<IncidentFeedItem> = emptyList(),
    
    // Estado do Formulário
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class DesktopManagerTechniciansViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ManagerTechniciansState())
    val uiState: StateFlow<ManagerTechniciansState> = _uiState.asStateFlow()

    init {
        loadMocks()
    }

    private fun loadMocks() {
        val mocks = listOf(
            TechnicianFeedItem(1, "Técnico Rui", "rui@pda.pt", 2, "No terreno"),
            TechnicianFeedItem(2, "Sarilho Francisco", "francisco@pda.pt", 0, "Disponível"),
            TechnicianFeedItem(3, "Técnico Pedro", "pedro@pda.pt", 2, "No terreno"),
            TechnicianFeedItem(4, "Técnico Guilherme", "guilherme@pda.pt", 0, "Disponível"),
            TechnicianFeedItem(5, "Técnico Luís", "luis@pda.pt", 4, "Disponível")
        )

        _uiState.update { state ->
            state.copy(
                technicians = mocks,
                countTotal = mocks.size,
                countAvailable = mocks.count { it.status == "Disponível" },
                countInField = mocks.count { it.status == "No terreno" }
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: String) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun onShowDetails(technician: TechnicianFeedItem) {
        // Carregar mock data de detalhes específica deste tech
        _uiState.update {
            it.copy(
                rightPanelState = RightPanelState.Details(technician),
                formName = technician.name,
                formEmail = technician.email,
                formPassword = "",
                formConfirmPassword = "",
                // Mocks simulados
                assignedIncidents = emptyList(), // Preencheríamos com IncidentFeedItem se tivessemos os repos instanciados
                historicalResponses = listOf(
                    TechnicianResponseItem(
                        incidentTitle = "Buraco na via pública perto do centro",
                        incidentId = 1042,
                        responderName = "Rui Cidadão",
                        timeAgo = "1 dia",
                        responseText = "Olá! Obrigado pelo alerta. A nossa equipa já esteve no local e o buraco já foi arranjado. Obrigado pela colaboração!"
                    )
                )
            )
        }
    }

    fun onShowAssign(technician: TechnicianFeedItem) {
        _uiState.update {
            it.copy(
                rightPanelState = RightPanelState.Assign(technician),
                openIncidentsToAssign = emptyList() // Simulariamos ocorrencias abertas aqui
            )
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = RightPanelState.Create,
                formName = "",
                formEmail = "",
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName, errorMessage = null) }
    }

    fun onFormEmailChanged(newEmail: String) {
        _uiState.update { it.copy(formEmail = newEmail, errorMessage = null) }
    }

    fun onFormPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(formPassword = newPassword, errorMessage = null) }
    }

    fun onFormConfirmPasswordChanged(newConfirmPassword: String) {
        _uiState.update { it.copy(formConfirmPassword = newConfirmPassword, errorMessage = null) }
    }
}