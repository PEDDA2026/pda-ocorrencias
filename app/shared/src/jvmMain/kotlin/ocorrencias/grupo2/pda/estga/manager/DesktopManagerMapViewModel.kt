package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.TilesApi
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan
import kotlin.math.floor

data class ManagerMapState(
    val entityName: String = "Câmara Municipal de Santa Maria da Feira",
    val currentLat: Double = 39.3999, // Centro de Portugal
    val currentLon: Double = -8.2245,
    val zoom: Int = 6,
    val tiles: Map<Pair<Int, Int>, ImageBitmap> = emptyMap(),
    val tileLoadError: String? = null,
    val selectedIncident: IncidentFeedItem? = null
)

class DesktopManagerMapViewModel(
    private val apiClient: ApiClient = ApiClient.default,
) : ViewModel() {
    private val tilesApi = TilesApi(apiClient)
    private val _uiState = MutableStateFlow(ManagerMapState())
    val uiState: StateFlow<ManagerMapState> = _uiState.asStateFlow()

    init {
        loadTiles(ManagerMapState().currentLat, ManagerMapState().currentLon, ManagerMapState().zoom)
    }

    fun zoomIn() {
        val currentZoom = _uiState.value.zoom
        if (currentZoom < 19) {
            val newZoom = currentZoom + 1
            _uiState.update { it.copy(zoom = newZoom) }
            loadTiles(_uiState.value.currentLat, _uiState.value.currentLon, newZoom)
        }
    }

    fun zoomOut() {
        val currentZoom = _uiState.value.zoom
        if (currentZoom > 2) {
            val newZoom = currentZoom - 1
            _uiState.update { it.copy(zoom = newZoom) }
            loadTiles(_uiState.value.currentLat, _uiState.value.currentLon, newZoom)
        }
    }

    fun zoomInAt(lat: Double, lon: Double) {
        val currentZoom = _uiState.value.zoom
        if (currentZoom < 19) {
            val newZoom = currentZoom + 1
            _uiState.update { it.copy(currentLat = lat, currentLon = lon, zoom = newZoom) }
            loadTiles(lat, lon, newZoom)
        }
    }

    fun onLocationUpdated(lat: Double, lon: Double) {
        _uiState.update { it.copy(currentLat = lat, currentLon = lon) }
        loadTiles(lat, lon, _uiState.value.zoom)
    }

    fun selectIncident(incident: IncidentFeedItem?) {
        _uiState.update { it.copy(selectedIncident = incident) }
    }

    private fun loadTiles(lat: Double, lon: Double, zoom: Int) {
        viewModelScope.launch {
            val centerWorldX = (lon + 180.0) / 360.0 * (1 shl zoom)
            val latRad = lat * PI / 180.0
            val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * (1 shl zoom)

            val centerTx = floor(centerWorldX).toInt()
            val centerTy = floor(centerWorldY).toInt()

            val gridRadius = 4
            val newTiles = mutableMapOf<Pair<Int, Int>, ImageBitmap>()
            var hadError = false
            var errorMessage: String? = null

            for (dx in -gridRadius..gridRadius) {
                for (dy in -gridRadius..gridRadius) {
                    val tx = centerTx + dx
                    val ty = centerTy + dy

                    if (tx >= 0 && tx < (1 shl zoom) && ty >= 0 && ty < (1 shl zoom)) {
                        val existing = _uiState.value.tiles[Pair(tx, ty)]
                        if (existing != null) {
                            newTiles[Pair(tx, ty)] = existing
                        } else {
                            val result = tilesApi.getTileResult(zoom, tx, ty)
                            if (result is AppResult.Success) {
                                // Para Desktop (Compose Multiplatform jvmMain)
                                // ByteArray precisa ser convertido em ImageBitmap
                                try {
                                    val bitmap = org.jetbrains.skia.Image.makeFromEncoded(result.data).toComposeImageBitmap()
                                    newTiles[Pair(tx, ty)] = bitmap
                                } catch (e: Exception) {
                                    hadError = true
                                    errorMessage = "Erro a descodificar imagem do tile"
                                }
                            } else {
                                hadError = true
                                errorMessage = if (result is AppResult.Rejected) result.message else "Erro desconhecido"
                            }
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    tiles = newTiles,
                    tileLoadError = if (newTiles.isEmpty() && hadError) errorMessage else null
                )
            }
        }
    }
}
