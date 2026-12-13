package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ocorrencias.grupo2.pda.estga.api.PhotosApi

data class IncidentDetailState(
    val incidentId: Int? = null,
    val title: String = "Titulo",
    val categoryName: String = "💧 Categoria",
    val stateLabel: String = "REPORTADA",
    val description: String = "Descrição.",
    val location: String = "Freguesia, Conselho, Destrito",
    val reportedBy: String = "Utilizador · há x tempo",
    val forwardedTo: String = "Enviado para entdidade",
    val validationText: String = "0 (valida com 2; raio 10,0 km)",
    val votesCount: Int = 3,
    val distanceText: String = "Estás a 3,3 km — podes confirmar que isto ainda existe.",
    // Até 6 imagens default carregadas via PhotosApi.DEFAULT_REF ("default")
    val photoRefs: List<String> = listOf(
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
        PhotosApi.DEFAULT_REF,
    ),
)

/**
 * @param incidentId ocorrência a mostrar; `null` enquanto o feed não passa o id.
 * Os dados ainda são de exemplo: falta carregá-los por este id quando existir a rota do detalhe.
 */
class IncidentDetailViewModel(incidentId: Int? = null) : ViewModel() {
    private val _uiState = MutableStateFlow(IncidentDetailState(incidentId = incidentId))
    val uiState: StateFlow<IncidentDetailState> = _uiState.asStateFlow()
}
