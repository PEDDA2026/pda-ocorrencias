package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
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
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import ocorrencias.grupo2.pda.estga.map.WebMercator
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class IncidentsMapState(
    val currentLat: Double = IncidentsMapViewModel.DEFAULT_LAT,
    val currentLon: Double = IncidentsMapViewModel.DEFAULT_LON,
    val zoom: Int = IncidentsMapViewModel.DEFAULT_ZOOM,
    val focusedIncidentId: Int? = null,
    val focusedLat: Double? = null,
    val focusedLon: Double? = null,
    val centerTileX: Int = 0,
    val centerTileY: Int = 0,
    val tiles: Map<Pair<Int, Int>, ImageBitmap> = emptyMap(),
    val tileLoadError: String? = null,
    val userLocation: UserLocation? = null,
)

class IncidentsMapViewModel(
    private val tilesApi: TilesApi = TilesApi(),
    initialLat: Double = DEFAULT_LAT,
    initialLon: Double = DEFAULT_LON,
    initialZoom: Int = DEFAULT_ZOOM,
    focusedIncidentId: Int? = null,
    focusedLat: Double? = null,
    focusedLon: Double? = null,
) : ViewModelBase() {

    private var tilesJob: Job? = null
    private var tilesZoom = -1
    private val _uiState = MutableStateFlow(
        IncidentsMapState(
            currentLat = WebMercator.clampLat(initialLat),
            currentLon = WebMercator.clampLon(initialLon),
            zoom = initialZoom.coerceIn(WebMercator.MIN_ZOOM, WebMercator.MAX_ZOOM),
            focusedIncidentId = focusedIncidentId,
            focusedLat = focusedLat?.let(WebMercator::clampLat),
            focusedLon = focusedLon?.let(WebMercator::clampLon),
        ),
    )
    val uiState: StateFlow<IncidentsMapState> = _uiState.asStateFlow()

    init {
        loadTilesGrid()
    }

    fun loadTilesGrid() {
        tilesJob?.cancel()
        tilesJob = scope.launch {
            val state = _uiState.value
            val z = state.zoom.coerceIn(WebMercator.MIN_ZOOM, WebMercator.MAX_ZOOM)
            val n = 1 shl z
            val (cx, cy) = WebMercator.latLonToTileCoords(state.currentLat, state.currentLon, z)

            val grelha = buildList {
                for (tx in cx - TILE_GRID_RADIUS..cx + TILE_GRID_RADIUS) {
                    for (ty in cy - TILE_GRID_RADIUS..cy + TILE_GRID_RADIUS) {
                        if (tx in 0 until n && ty in 0 until n) add(Pair(tx, ty))
                    }
                }
            }.sortedBy { (tx, ty) -> (tx - cx) * (tx - cx) + (ty - cy) * (ty - cy) }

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
                                    if (bitmap != null) {
                                        _uiState.update { current ->
                                            if (current.zoom == z) {
                                                current.copy(tiles = current.tiles + (chave to bitmap))
                                            } else {
                                                current
                                            }
                                        }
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

            if (_uiState.value.tiles.isEmpty()) {
                _uiState.update { it.copy(tileLoadError = lastError) }
            }
        }
    }

    fun zoomIn() {
        val currentZoom = _uiState.value.zoom
        val newZoom = (currentZoom + 1).coerceAtMost(WebMercator.MAX_ZOOM)
        if (newZoom != currentZoom) {
            _uiState.update { it.copy(zoom = newZoom, tiles = emptyMap()) }
            loadTilesGrid()
        }
    }

    fun zoomOut() {
        val currentZoom = _uiState.value.zoom
        val newZoom = (currentZoom - 1).coerceAtLeast(WebMercator.MIN_ZOOM)
        if (newZoom != currentZoom) {
            _uiState.update { it.copy(zoom = newZoom, tiles = emptyMap()) }
            loadTilesGrid()
        }
    }

    fun zoomInAt(lat: Double, lon: Double) {
        val currentZoom = _uiState.value.zoom
        val newZoom = (currentZoom + 1).coerceAtMost(WebMercator.MAX_ZOOM)
        _uiState.update {
            it.copy(
                zoom = newZoom,
                currentLat = WebMercator.clampLat(lat),
                currentLon = WebMercator.clampLon(lon),
                tiles = if (newZoom != currentZoom) emptyMap() else it.tiles,
            )
        }
        loadTilesGrid()
    }

    fun onLocationDragged(deltaLat: Double, deltaLon: Double) {
        val newLat = WebMercator.clampLat(_uiState.value.currentLat + deltaLat)
        val newLon = WebMercator.clampLon(_uiState.value.currentLon + deltaLon)
        _uiState.update { it.copy(currentLat = newLat, currentLon = newLon) }
        loadTilesGrid()
    }

    fun updateUserLocation(location: UserLocation) {
        _uiState.update {
            it.copy(
                userLocation = location,
                currentLat = WebMercator.clampLat(location.latitude),
                currentLon = WebMercator.clampLon(location.longitude),
            )
        }
        loadTilesGrid()
    }

    fun onLocationUpdated(lat: Double, lon: Double) {
        _uiState.update {
            it.copy(
                currentLat = WebMercator.clampLat(lat),
                currentLon = WebMercator.clampLon(lon),
            )
        }
        loadTilesGrid()
    }

    companion object {
        const val DEFAULT_LAT = 40.6303
        const val DEFAULT_LON = -8.6575
        const val DEFAULT_ZOOM = 13
        const val FOCUSED_ZOOM = 16

        private const val TILE_GRID_RADIUS = 3
        private const val PEDIDOS_EM_PARALELO = 5
    }
}
