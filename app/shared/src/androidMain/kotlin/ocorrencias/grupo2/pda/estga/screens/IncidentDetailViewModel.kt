package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IncidentDetailState(
    val incidentId: Int? = null,
    val title: String = "Titulo",
    val categoryName: String = "💧 Categoria",
    val stateLabel: String = "REPORTADA",
    val description: String = "Descrição.",
    val location: String = "Freguesia, Concelho, Distrito",
    val reportedBy: String = "Utilizador · há x tempo",
    val forwardedTo: String = "Enviado para entidade",
    val validationText: String = "0 (valida com 2; raio 10,0 km)",
    val votesCount: Int = 3,
    val responsesCount: Int = 0,
    val distanceText: String = "Estás a 3,3 km — podes confirmar que isto ainda existe.",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    // Até 6 imagens default carregadas via PhotosApi.DEFAULT_REF ("default")
    val photoRefs: List<String> = listOf(
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
    ),
) {
    val hasResponses: Boolean get() = responsesCount > 0
}

class IncidentDetailViewModel(
    incidentId: Int? = null,
    private val incidentsApi: IncidentsApi = IncidentsApi(ApiClient.default),
) : ViewModelBase() {
    private val _uiState = MutableStateFlow(IncidentDetailState(incidentId = incidentId))
    val uiState: StateFlow<IncidentDetailState> = _uiState.asStateFlow()

    init {
        if (incidentId != null) {
            loadDetail(incidentId)
        }
    }

    fun loadDetail(id: Int) {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = incidentsApi.getIncident(id)) {
                is AppResult.Success -> {
                    val dto = result.data
                    val locationStr = listOfNotNull(
                        dto.freguesia?.name,
                        dto.freguesia?.concelhoName,
                        dto.freguesia?.distritoName
                    ).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Localização não indicada" }

                    val firstCategory = dto.categories.firstOrNull()?.category ?: "Ocorrência"
                    val photos = dto.photos.ifEmpty { listOf(PhotosApi.DEFAULT_REF) }

                    _uiState.update {
                        it.copy(
                            incidentId = dto.id,
                            title = dto.title,
                            categoryName = firstCategory,
                            stateLabel = dto.state.state,
                            description = dto.description,
                            location = locationStr,
                            reportedBy = dto.reporterName,
                            validationText = "${dto.validationsCount} validação(ões)",
                            votesCount = dto.interactionsCount,
                            responsesCount = dto.responses.size,
                            photoRefs = photos,
                            isLoading = false
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }
}
