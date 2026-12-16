package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.ConcelhoDto
import ocorrencias.grupo2.pda.estga.api.DistritoDto
import ocorrencias.grupo2.pda.estga.api.FreguesiaSimpleDto
import ocorrencias.grupo2.pda.estga.api.GeoApi
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AlertItem(
    val id: Int,
    val location: String,
    val title: String,
    val timeAgo: String,
    val responseBy: String? = null,
)

data class AlertArea(
    val id: Int,
    val distrito: String,
    val concelho: String,
    val freguesia: String,
)

data class AlertsState(
    val alertOccurrences: List<AlertItem> = listOf(
        AlertItem(1, "Localização", "Ocorrência: Titulo da Ocorrência", "há x tempo")
    ),
    val occurrenceResponses: List<AlertItem> = listOf(
        AlertItem(1, "Localização", "Ocorrência: Titulo da Ocorrência", "há x tempo", "Nome Tecnico - Entidade..."),
    ),
    val configuredAreas: List<AlertArea> = listOf(
        AlertArea(1, "Distrito", "Concelho", "Freguesia")
    ),
    val availableDistritos: List<DistritoDto> = emptyList(),
    val availableConcelhos: List<ConcelhoDto> = emptyList(),
    val availableFreguesias: List<FreguesiaSimpleDto> = emptyList(),
    val selectedDistrito: String = "Distrito",
    val selectedConcelho: String = "Concelho",
    val selectedFreguesia: String = "Freguesia",
    val selectedDistritoId: String? = null,
    val selectedConcelhoId: String? = null,
    val selectedFreguesiaId: String? = null,
    val isLoading: Boolean = false,
)

class AlertsViewModel(
    private val geoApi: GeoApi = GeoApi(ApiClient.default),
) : ViewModelBase() {

    private val _uiState = MutableStateFlow(AlertsState())
    val uiState: StateFlow<AlertsState> = _uiState.asStateFlow()

    init {
        loadDistritos()
    }

    fun loadDistritos() {
        scope.launch {
            when (val result = geoApi.getDistritos()) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(availableDistritos = result.data) }
                }
                else -> {}
            }
        }
    }

    fun onDistritoSelected(distrito: DistritoDto) {
        _uiState.update {
            it.copy(
                selectedDistrito = distrito.name,
                selectedDistritoId = distrito.id,
                selectedConcelho = "Concelho",
                selectedConcelhoId = null,
                selectedFreguesia = "Freguesia",
                selectedFreguesiaId = null,
                availableConcelhos = emptyList(),
                availableFreguesias = emptyList(),
            )
        }
        loadConcelhos(distrito.id)
    }

    fun loadConcelhos(distritoId: String) {
        scope.launch {
            when (val result = geoApi.getConcelhos(distritoId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(availableConcelhos = result.data) }
                }
                else -> {}
            }
        }
    }

    fun onConcelhoSelected(concelho: ConcelhoDto) {
        _uiState.update {
            it.copy(
                selectedConcelho = concelho.name,
                selectedConcelhoId = concelho.id,
                selectedFreguesia = "Freguesia",
                selectedFreguesiaId = null,
                availableFreguesias = emptyList(),
            )
        }
        loadFreguesias(concelho.id)
    }

    fun loadFreguesias(concelhoId: String) {
        scope.launch {
            when (val result = geoApi.getFreguesias(concelhoId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(availableFreguesias = result.data) }
                }
                else -> {}
            }
        }
    }

    fun onFreguesiaSelected(freguesia: FreguesiaSimpleDto) {
        _uiState.update {
            it.copy(
                selectedFreguesia = freguesia.name,
                selectedFreguesiaId = freguesia.id,
            )
        }
    }

    fun removeArea(areaId: Int) {
        _uiState.update { state ->
            state.copy(configuredAreas = state.configuredAreas.filter { it.id != areaId })
        }
    }

    fun addArea(distrito: String, concelho: String, freguesia: String) {
        _uiState.update { state ->
            val newArea = AlertArea(
                id = (state.configuredAreas.maxOfOrNull { it.id } ?: 0) + 1,
                distrito = distrito,
                concelho = concelho,
                freguesia = freguesia,
            )
            state.copy(configuredAreas = state.configuredAreas + newArea)
        }
    }
}
