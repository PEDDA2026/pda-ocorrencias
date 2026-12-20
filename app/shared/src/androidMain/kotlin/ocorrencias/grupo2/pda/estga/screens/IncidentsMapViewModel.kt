package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.TilesApi
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.ApiIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.Category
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
    val currentLat: Double = IncidentsMapViewModel.DEFAULT_LAT,
    val currentLon: Double = IncidentsMapViewModel.DEFAULT_LON,
    val zoom: Int = IncidentsMapViewModel.DEFAULT_ZOOM,
    val focusedIncidentId: Int? = null,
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
    private val incidentRepository: IncidentRepository = ApiIncidentRepository(),
    private val tilesApi: TilesApi = TilesApi(),
    initialLat: Double = DEFAULT_LAT,
    initialLon: Double = DEFAULT_LON,
    initialZoom: Int = DEFAULT_ZOOM,
    focusedIncidentId: Int? = null,
) : ViewModelBase() {

    private var tilesJob: Job? = null
    private var tilesZoom = -1 // zoom dos tiles que estão no estado
    private val _uiState = MutableStateFlow(
        IncidentsMapState(
            currentLat = initialLat.coerceIn(-90.0, 90.0),
            currentLon = initialLon.coerceIn(-180.0, 180.0),
            zoom = initialZoom.coerceIn(0, 18),
            focusedIncidentId = focusedIncidentId,
        ),
    )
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

            // Grelha 10x10 (-5..4), do centro para fora
            val grelha = buildList {
                for (tx in cx - 5..cx + 4) {
                    for (ty in cy - 5..cy + 4) {
                        if (tx in 0 until n && ty in 0 until n) add(Pair(tx, ty))
                    }
                }
            }.sortedBy { (tx, ty) -> (tx - cx) * (tx - cx) + (ty - cy) * (ty - cy) }

            // No mesmo zoom, aproveita os tiles que já cá estão
            val mantidos = if (z == tilesZoom) state.tiles.filterKeys { it in grelha } else emptyMap()
            tilesZoom = z
            _uiState.update {
                it.copy(centerTileX = cx, centerTileY = cy, tiles = mantidos, tileLoadError = null)
            }

            val vagas = Semaphore(PEDIDOS_EM_PARALELO)
            var lastError: String? = null

            coroutineScope {
                grelha.filter { it !in mantidos }.forEach { chave ->
                    launch {
                        vagas.withPermit {
                            when (val result = tilesApi.getTileResult(z, chave.first, chave.second, highDensity = false)) {
                                is AppResult.Success -> {
                                    val bitmap = withContext(Dispatchers.Default) {
                                        runCatching { result.data.decodeToImageBitmap() }.getOrNull()
                                    }
                                    // Mostra cada tile assim que chega
                                    if (bitmap != null) {
                                        _uiState.update { it.copy(tiles = it.tiles + (chave to bitmap)) }
                                    }
                                }
                                is AppResult.Rejected -> lastError = "Servidor recusou (HTTP ${result.statusCode})"
                                is AppResult.ServerFailure -> lastError = "Falha no servidor (HTTP ${result.statusCode})"
                                is AppResult.NoConnection -> lastError = "Sem ligação ao servidor"
                            }
                        }
                    }
                }
            }

            // Só há erro se não veio nenhum tile
            if (_uiState.value.tiles.isEmpty()) {
                _uiState.update { it.copy(tileLoadError = lastError) }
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

    companion object {
        const val DEFAULT_LAT = 40.6303
        const val DEFAULT_LON = -8.6575
        const val DEFAULT_ZOOM = 13
        const val FOCUSED_ZOOM = 16

        /** O OkHttp, por omissão, só faz 5 pedidos ao mesmo tempo ao mesmo servidor. */
        private const val PEDIDOS_EM_PARALELO = 5
    }
}
