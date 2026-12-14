package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.TilesApi
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.incidents.FakeIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.incidents.StateRepository
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

data class IncidentsMapState(
    val searchQuery: String = "",
    val availableStates: List<IncidentStateUi> = emptyList(),
    val categories: List<Category> = emptyList(),
    val selectedCategories: Set<Int> = emptySet(),
    val incidents: List<IncidentFeedItem> = emptyList(),
    val selectedRadiusKm: Int = 10, // Opções: 1, 5, 10, 25, 50
    val availableRadii: List<Int> = listOf(1, 5, 10, 25, 50),
    val currentLat: Double = 40.6303, // Aveiro (ou GPS do dispositivo)
    val currentLon: Double = -8.6575,
    val zoom: Int = 13,
    val centerTileX: Int = 0,
    val centerTileY: Int = 0,
    val tiles: Map<Pair<Int, Int>, ImageBitmap> = emptyMap(),
    val tileLoadError: String? = null,
    val userLocation: UserLocation? = null,
    val selectedTab: MainNavTab = MainNavTab.OCORRENCIAS,
    val isLoading: Boolean = false,
)

class IncidentsMapViewModel(
    private val stateRepository: StateRepository = ApiStateRepository(),
    private val incidentRepository: IncidentRepository = FakeIncidentRepository(),
    private val tilesApi: TilesApi = TilesApi(),
) : ViewModelBase() {

    private var tilesJob: Job? = null
    private val _uiState = MutableStateFlow(IncidentsMapState())
    val uiState: StateFlow<IncidentsMapState> = _uiState.asStateFlow()

    init {
        loadMapData()
        loadTilesGrid()
    }

    fun loadMapData() {
        scope.launch {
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

    fun loadTilesGrid() {
        tilesJob?.cancel()
        tilesJob = scope.launch {
            val state = _uiState.value
            val z = state.zoom.coerceIn(0, 18)
            val n = 1 shl z
            val latRad = state.currentLat * PI / 180.0
            val cx = floor(n * (state.currentLon + 180.0) / 360.0).toInt()
            val cy = floor(n * (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0).toInt()

            val newTiles = mutableMapOf<Pair<Int, Int>, ImageBitmap>()
            var lastError: String? = null

            // Carrega grelha 10x10 de tiles (-5..4) para preencher amplamente ecrãs de alta resolução
            for (dx in -5..4) {
                for (dy in -5..4) {
                    val tx = cx + dx
                    val ty = cy + dy
                    if (tx in 0 until n && ty in 0 until n) {
                        when (val result = tilesApi.getTileResult(z, tx, ty, highDensity = false)) {
                            is AppResult.Success -> {
                                try {
                                    result.data.decodeToImageBitmap().let { bitmap ->
                                        newTiles[Pair(tx, ty)] = bitmap
                                    }
                                } catch (_: Exception) {}
                            }
                            is AppResult.Error -> {
                                lastError = when (result) {
                                    is AppResult.Rejected -> "Servidor recusou (HTTP ${result.statusCode})"
                                    is AppResult.ServerFailure -> "Falha no servidor (HTTP ${result.statusCode})"
                                    is AppResult.NoConnection -> "Sem ligação ao servidor"
                                }
                            }
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    centerTileX = cx,
                    centerTileY = cy,
                    tiles = newTiles,
                    tileLoadError = if (newTiles.isEmpty()) lastError else null,
                )
            }
        }
    }

    fun zoomIn() {
        val newZoom = (uiState.value.zoom + 1).coerceAtMost(18)
        if (newZoom != uiState.value.zoom) {
            _uiState.update { it.copy(zoom = newZoom) }
            loadTilesGrid()
        }
    }

    fun zoomOut() {
        val newZoom = (uiState.value.zoom - 1).coerceAtLeast(0)
        if (newZoom != uiState.value.zoom) {
            _uiState.update { it.copy(zoom = newZoom) }
            loadTilesGrid()
        }
    }

    fun zoomInAt(lat: Double, lon: Double) {
        val newZoom = (uiState.value.zoom + 1).coerceAtMost(18)
        _uiState.update { it.copy(zoom = newZoom, currentLat = lat, currentLon = lon) }
        loadTilesGrid()
    }

    fun onLocationDragged(deltaLat: Double, deltaLon: Double) {
        val newLat = (uiState.value.currentLat + deltaLat).coerceIn(-90.0, 90.0)
        val newLon = (uiState.value.currentLon + deltaLon).coerceIn(-180.0, 180.0)
        _uiState.update { it.copy(currentLat = newLat, currentLon = newLon) }
        loadTilesGrid()
    }

    fun updateUserLocation(location: UserLocation) {
        _uiState.update { it.copy(userLocation = location, currentLat = location.latitude, currentLon = location.longitude) }
        loadTilesGrid()
    }

    fun onRadiusSelected(radiusKm: Int) {
        _uiState.update { it.copy(selectedRadiusKm = radiusKm) }
    }

    fun onCategoryToggled(categoryId: Int) {
        _uiState.update { state ->
            val newSelected = if (categoryId in state.selectedCategories) {
                state.selectedCategories - categoryId
            } else {
                state.selectedCategories + categoryId
            }
            state.copy(selectedCategories = newSelected)
        }
    }

    fun onLocationUpdated(lat: Double, lon: Double) {
        _uiState.update { it.copy(currentLat = lat, currentLon = lon) }
        loadTilesGrid()
    }

    fun onTabSelected(tab: MainNavTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }
}
