package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ocorrencias.grupo2.pda.estga.api.PhotosApi

data class IncidentResponseState(
    val technicianName: String = "Nome do Técnico",
    val entityName: String = "Nome da Entidade",
    val responseText: String = "Olá! Obrigado pelo alerta. A nossa equipa já esteve no local... Obrigado pela colaboração!",
    val photoRefs: List<String> = listOf(PhotosApi.DEFAULT_REF),
)

class IncidentResponseViewModel : ViewModelBase() {
    private val _uiState = MutableStateFlow(IncidentResponseState())
    val uiState: StateFlow<IncidentResponseState> = _uiState.asStateFlow()
}
