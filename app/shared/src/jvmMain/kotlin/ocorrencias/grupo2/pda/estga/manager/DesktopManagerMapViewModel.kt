package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.api.EntityApi
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansCountsDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.TilesApi
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentMapper
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

data class ManagerMapState(
    val entityName: String = "Gestor de Entidade",
    val currentLat: Double = DesktopManagerMapViewModel.DEFAULT_LAT,
    val currentLon: Double = DesktopManagerMapViewModel.DEFAULT_LON,
    val zoom: Int = DesktopManagerMapViewModel.DEFAULT_ZOOM,
    val includeClosed: Boolean = false,
    val incidents: List<IncidentFeedItem> = emptyList(),
    val technicians: List<EntityTechnicianSummaryDto> = emptyList(),
    val selectedTechnicianIdToAssign: Int? = null,
    val responseText: String = "",
    val tiles: Map<Pair<Int, Int>, ImageBitmap> = emptyMap(),
    val tileLoadError: String? = null,
    val isLoadingIncidents: Boolean = false,
    val incidentsError: String? = null,
    val actionMessage: String? = null,
    val isSubmitting: Boolean = false,
    val selectedIncident: IncidentFeedItem? = null,
    val selectedDetail: IncidentDetailDto? = null,
    val isLoadingDetail: Boolean = false,
)

class DesktopManagerMapViewModel(
    private val getEntityIncidents: suspend (IncidentFilter) -> AppResult<EntityIncidentsPageDto>,
    private val getIncidentDetail: suspend (Int) -> AppResult<IncidentDetailDto>,
    private val getTile: suspend (Int, Int, Int) -> AppResult<ByteArray>,
    private val listTechnicians: suspend () -> AppResult<EntityTechniciansPageDto> = {
        AppResult.Success(
            EntityTechniciansPageDto(
                page = Page(emptyList(), 0, 1, IncidentFilter.MAX_PAGE_SIZE, false),
                counts = EntityTechniciansCountsDto(0, 0, 0),
            ),
        )
    },
    private val transitionIncident: suspend (Int, TransitionIncidentRequest) -> AppResult<Unit> = { _, _ ->
        AppResult.Success(Unit)
    },
    private val unassignTechnician: suspend (Int, Int) -> AppResult<Unit> = { _, _ -> AppResult.Success(Unit) },
    private val createResponse: suspend (Int, CreateResponseRequest) -> AppResult<CreateResponseResponse> = { _, _ ->
        AppResult.Success(CreateResponseResponse(0))
    },
    entityName: String = "Gestor de Entidade",
    private val focusedIncidentId: Int? = null,
    initialLat: Double? = null,
    initialLon: Double? = null,
    private val loadInitialTiles: Boolean = true,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        incidentsApi: IncidentsApi = IncidentsApi(),
        entityApi: EntityApi = EntityApi(),
        tilesApi: TilesApi = TilesApi(),
        entityName: String = "Gestor de Entidade",
        focusedIncidentId: Int? = null,
        initialLat: Double? = null,
        initialLon: Double? = null,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        getEntityIncidents = { filter ->
            incidentsApi.getEntityIncidents(filter = filter, page = 1, pageSize = IncidentFilter.MAX_PAGE_SIZE)
        },
        getIncidentDetail = incidentsApi::getIncident,
        getTile = tilesApi::getTileResult,
        listTechnicians = { entityApi.listTechnicians(page = 1, pageSize = IncidentFilter.MAX_PAGE_SIZE) },
        transitionIncident = entityApi::transitionIncident,
        unassignTechnician = entityApi::unassignTechnician,
        createResponse = { incidentId, req -> incidentsApi.createResponse(incidentId, req) },
        entityName = entityName,
        focusedIncidentId = focusedIncidentId,
        initialLat = initialLat,
        initialLon = initialLon,
        loadInitialTiles = true,
        dispatcher = dispatcher,
    )

    private val hasExplicitCoordinates =
        initialLat != null && initialLon != null && (initialLat != 0.0 || initialLon != 0.0)

    private var tilesJob: Job? = null
    private var incidentsJob: Job? = null
    private var detailJob: Job? = null
    private var hasAutoCentered = hasExplicitCoordinates
    private var hasAppliedInitialFocus = false
    private val _uiState = MutableStateFlow(
        ManagerMapState(
            entityName = entityName,
            currentLat = if (hasExplicitCoordinates) initialLat!!.coerceIn(-85.0, 85.0) else DEFAULT_LAT,
            currentLon = if (hasExplicitCoordinates) initialLon!!.coerceIn(-180.0, 180.0) else DEFAULT_LON,
            zoom = if (hasExplicitCoordinates) DETAIL_FOCUS_ZOOM else DEFAULT_ZOOM,
            includeClosed = focusedIncidentId != null,
        ),
    )
    val uiState: StateFlow<ManagerMapState> = _uiState.asStateFlow()

    init {
        if (loadInitialTiles) {
            loadTiles(_uiState.value.currentLat, _uiState.value.currentLon, _uiState.value.zoom)
        }
        loadTechnicians()
        loadIncidents()
    }

    private fun loadTechnicians() {
        scope.launch {
            when (val result = listTechnicians()) {
                is AppResult.Success -> {
                    val techs = result.data.page.items
                    _uiState.update { current ->
                        current.copy(
                            technicians = techs,
                            selectedTechnicianIdToAssign = current.selectedTechnicianIdToAssign
                                ?: techs.firstOrNull()?.id,
                        )
                    }
                }
                is AppResult.Error -> Unit
            }
        }
    }

    fun loadIncidents() {
        incidentsJob?.cancel()
        incidentsJob = scope.launch {
            val includeClosed = _uiState.value.includeClosed
            _uiState.update { it.copy(isLoadingIncidents = true, incidentsError = null) }
            when (val result = getEntityIncidents(IncidentFilter(includeClosed = includeClosed))) {
                is AppResult.Success -> {
                    val items = result.data.page.items.map(IncidentMapper::toFeedItem)
                    val focusedMatch = if (!hasAppliedInitialFocus && focusedIncidentId != null) {
                        items.firstOrNull { it.id == focusedIncidentId }
                    } else {
                        null
                    }
                    if (!hasAppliedInitialFocus && focusedIncidentId != null) {
                        hasAppliedInitialFocus = true
                    }

                    val firstLocated = items.firstOrNull { it.x != 0.0 || it.y != 0.0 }
                    val centerTarget = when {
                        focusedMatch != null && (focusedMatch.x != 0.0 || focusedMatch.y != 0.0) -> focusedMatch
                        !hasAutoCentered && firstLocated != null -> firstLocated
                        else -> null
                    }
                    val targetZoom = when {
                        focusedMatch != null && (focusedMatch.x != 0.0 || focusedMatch.y != 0.0) -> DETAIL_FOCUS_ZOOM
                        centerTarget != null -> FOCUSED_ZOOM
                        else -> _uiState.value.zoom
                    }
                    if (centerTarget != null) {
                        hasAutoCentered = true
                    }

                    val refreshedSelection = focusedMatch ?: _uiState.value.selectedIncident?.let { selected ->
                        items.firstOrNull { it.id == selected.id }
                    }
                    _uiState.update { current ->
                        current.copy(
                            incidents = items,
                            selectedIncident = refreshedSelection,
                            selectedDetail = if (refreshedSelection == null) null else current.selectedDetail,
                            currentLat = centerTarget?.y ?: current.currentLat,
                            currentLon = centerTarget?.x ?: current.currentLon,
                            zoom = targetZoom,
                            isLoadingIncidents = false,
                            incidentsError = null,
                        )
                    }
                    if (centerTarget != null && loadInitialTiles) {
                        loadTiles(centerTarget.y, centerTarget.x, targetZoom)
                    }
                    if (refreshedSelection != null) {
                        loadSelectedDetail(refreshedSelection.id)
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoadingIncidents = false, incidentsError = result.message) }
                }
            }
        }
    }

    fun onToggleIncludeClosed() {
        _uiState.update { it.copy(includeClosed = !it.includeClosed, actionMessage = null) }
        loadIncidents()
    }

    fun zoomIn() {
        val currentZoom = _uiState.value.zoom
        val newZoom = (currentZoom + 1).coerceAtMost(MAX_ZOOM)
        if (newZoom != currentZoom) {
            _uiState.update { it.copy(zoom = newZoom, tiles = emptyMap()) }
            loadTiles(_uiState.value.currentLat, _uiState.value.currentLon, newZoom)
        }
    }

    fun zoomOut() {
        val currentZoom = _uiState.value.zoom
        val newZoom = (currentZoom - 1).coerceAtLeast(MIN_ZOOM)
        if (newZoom != currentZoom) {
            _uiState.update { it.copy(zoom = newZoom, tiles = emptyMap()) }
            loadTiles(_uiState.value.currentLat, _uiState.value.currentLon, newZoom)
        }
    }

    fun zoomInAt(lat: Double, lon: Double) {
        val currentZoom = _uiState.value.zoom
        val newZoom = (currentZoom + 1).coerceAtMost(MAX_ZOOM)
        _uiState.update {
            it.copy(
                currentLat = lat,
                currentLon = lon,
                zoom = newZoom,
                tiles = if (newZoom != currentZoom) emptyMap() else it.tiles,
            )
        }
        loadTiles(lat, lon, newZoom)
    }

    fun onLocationUpdated(lat: Double, lon: Double) {
        _uiState.update { it.copy(currentLat = lat, currentLon = lon) }
        loadTiles(lat, lon, _uiState.value.zoom)
    }

    fun selectIncident(incident: IncidentFeedItem?) {
        _uiState.update {
            it.copy(
                selectedIncident = incident,
                selectedDetail = if (incident == null || it.selectedDetail?.id != incident.id) null else it.selectedDetail,
                responseText = "",
                incidentsError = null,
                actionMessage = null,
            )
        }
        if (incident != null) {
            loadSelectedDetail(incident.id)
        } else {
            detailJob?.cancel()
        }
    }

    fun onTechnicianToAssignSelected(technicianId: Int?) {
        _uiState.update { it.copy(selectedTechnicianIdToAssign = technicianId, incidentsError = null) }
    }

    fun onAssignTechnicianClick() {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return
        val techId = state.selectedTechnicianIdToAssign
        if (techId == null) {
            _uiState.update { it.copy(incidentsError = "Seleciona um técnico para atribuir.") }
            return
        }

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, incidentsError = null, actionMessage = null) }
            val request = TransitionIncidentRequest(
                state = IncidentStates.ASSIGNED_TECHNICIAN,
                technicianId = techId,
            )
            when (val result = transitionIncident(incident.id, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Técnico atribuído à ocorrência #${incident.id}.",
                        )
                    }
                    loadIncidents()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, incidentsError = result.message) }
                }
            }
        }
    }

    fun onUnassignTechnicianClick(technicianId: Int) {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, incidentsError = null, actionMessage = null) }
            when (val result = unassignTechnician(incident.id, technicianId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Técnico removido da ocorrência #${incident.id}.",
                        )
                    }
                    loadIncidents()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, incidentsError = result.message) }
                }
            }
        }
    }

    fun onCloseIncidentClick() {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, incidentsError = null, actionMessage = null) }
            val request = TransitionIncidentRequest(state = IncidentStates.CLOSED)
            when (val result = transitionIncident(incident.id, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Ocorrência #${incident.id} fechada.",
                        )
                    }
                    loadIncidents()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, incidentsError = result.message) }
                }
            }
        }
    }

    fun onResponseTextChanged(text: String) {
        _uiState.update { it.copy(responseText = text, incidentsError = null, actionMessage = null) }
    }

    fun onSendResponseClick() {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return
        val text = state.responseText.trim()
        if (text.isBlank()) {
            _uiState.update { it.copy(incidentsError = "Escreve o texto da resposta.") }
            return
        }

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, incidentsError = null, actionMessage = null) }
            val request = CreateResponseRequest(
                description = text,
                clientId = UUID.randomUUID().toString(),
            )
            when (val result = createResponse(incident.id, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            responseText = "",
                            actionMessage = "Resposta enviada com sucesso.",
                        )
                    }
                    loadSelectedDetail(incident.id)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, incidentsError = result.message) }
                }
            }
        }
    }

    private fun loadSelectedDetail(id: Int) {
        detailJob?.cancel()
        detailJob = scope.launch {
            _uiState.update { it.copy(isLoadingDetail = true) }
            when (val result = getIncidentDetail(id)) {
                is AppResult.Success -> {
                    _uiState.update { current ->
                        if (current.selectedIncident?.id == id) {
                            current.copy(selectedDetail = result.data, isLoadingDetail = false)
                        } else {
                            current.copy(isLoadingDetail = false)
                        }
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoadingDetail = false) }
                }
            }
        }
    }

    private fun loadTiles(lat: Double, lon: Double, zoom: Int) {
        val clampedZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        tilesJob?.cancel()
        tilesJob = scope.launch {
            val centerWorldX = (lon + 180.0) / 360.0 * (1 shl clampedZoom)
            val latRad = lat * PI / 180.0
            val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * (1 shl clampedZoom)

            val centerTx = floor(centerWorldX).toInt()
            val centerTy = floor(centerWorldY).toInt()

            val gridRadius = 3
            val newTiles = mutableMapOf<Pair<Int, Int>, ImageBitmap>()
            var hadError = false
            var errorMessage: String? = null

            for (dx in -gridRadius..gridRadius) {
                for (dy in -gridRadius..gridRadius) {
                    val tx = centerTx + dx
                    val ty = centerTy + dy

                    if (tx >= 0 && tx < (1 shl clampedZoom) && ty >= 0 && ty < (1 shl clampedZoom)) {
                        val existing = _uiState.value.tiles[Pair(tx, ty)]
                        if (existing != null) {
                            newTiles[Pair(tx, ty)] = existing
                        } else {
                            when (val result = getTile(clampedZoom, tx, ty)) {
                                is AppResult.Success -> {
                                    try {
                                        val bitmap = org.jetbrains.skia.Image.makeFromEncoded(result.data).toComposeImageBitmap()
                                        newTiles[Pair(tx, ty)] = bitmap
                                    } catch (_: Exception) {
                                        hadError = true
                                        errorMessage = "Erro a descodificar imagem do tile"
                                    }
                                }
                                is AppResult.Error -> {
                                    hadError = true
                                    errorMessage = result.message
                                }
                            }
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(
                    tiles = newTiles,
                    tileLoadError = if (newTiles.isEmpty() && hadError) errorMessage else null,
                )
            }
        }
    }

    companion object {
        const val MIN_ZOOM = 0
        const val MAX_ZOOM = 18
        const val DEFAULT_LAT = 40.6405
        const val DEFAULT_LON = -8.6538
        const val DEFAULT_ZOOM = 11
        const val FOCUSED_ZOOM = 13
        const val DETAIL_FOCUS_ZOOM = 16
    }
}
