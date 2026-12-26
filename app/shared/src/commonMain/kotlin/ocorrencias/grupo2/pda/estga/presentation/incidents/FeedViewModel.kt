package ocorrencias.grupo2.pda.estga.presentation.incidents

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentMapper
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

enum class FeedMode {
    LIST,
    MAP,
}

data class FeedState(
    val incidents: List<IncidentFeedItem> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val searchQuery: String = "",
    val filter: IncidentFilter = IncidentFilter(),
    val mode: FeedMode = FeedMode.LIST,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val pendingCount: Int = 0,
    val errorMessage: String? = null,
)

/**
 * Shared feed ViewModel (Android & Desktop) supporting pagination, debounced search,
 * filters (category, near me with location, include closed), list/map toggle,
 * offline pending counter, and periodic refresh preserving loaded pages.
 */
class FeedViewModel(
    private val listIncidents: suspend (IncidentFilter, Int, Int) -> AppResult<Page<IncidentSummaryDto>>,
    private val listCategories: suspend () -> AppResult<List<CategoryDto>> = { AppResult.Success(emptyList()) },
    private val currentLocation: suspend () -> Coordinate? = { null },
    private val lastKnownLocation: (suspend () -> LocationResult)? = null,
    pendingCount: StateFlow<Int> = MutableStateFlow(0),
    private val pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    private val searchDebounceMs: Long = DEFAULT_SEARCH_DEBOUNCE_MS,
    private val refreshIntervalMs: Long = DEFAULT_REFRESH_INTERVAL_MS,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        api: IncidentsApi,
        listCategories: suspend () -> AppResult<List<CategoryDto>> = api::listCategories,
        currentLocation: suspend () -> Coordinate? = { null },
        lastKnownLocation: (suspend () -> LocationResult)? = null,
        pendingCount: StateFlow<Int> = MutableStateFlow(0),
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
        searchDebounceMs: Long = DEFAULT_SEARCH_DEBOUNCE_MS,
        refreshIntervalMs: Long = DEFAULT_REFRESH_INTERVAL_MS,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listIncidents = api::getIncidents,
        listCategories = listCategories,
        currentLocation = currentLocation,
        lastKnownLocation = lastKnownLocation,
        pendingCount = pendingCount,
        pageSize = pageSize,
        searchDebounceMs = searchDebounceMs,
        refreshIntervalMs = refreshIntervalMs,
        dispatcher = dispatcher,
    )

    private val _uiState = MutableStateFlow(FeedState(pendingCount = pendingCount.value))
    val uiState: StateFlow<FeedState> = _uiState.asStateFlow()

    private var loadedPages = 0
    private var generation = 0L
    private var userLocation: Coordinate? = null
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var searchJob: Job? = null

    init {
        scope.launch {
            pendingCount.collect { count ->
                _uiState.update { it.copy(pendingCount = count) }
            }
        }
        scope.launch {
            val result = listCategories()
            if (result is AppResult.Success) {
                _uiState.update { it.copy(categories = result.data) }
            }
        }
        scope.launch {
            val location = readLocationOrNull()
            if (location != null && userLocation == null) {
                updateUserLocation(location)
            }
        }
        reload()
        if (refreshIntervalMs > 0L) {
            scope.launch {
                while (true) {
                    delay(refreshIntervalMs)
                    refreshLoadedPages()
                }
            }
        }
    }

    fun updateUserLocation(location: Coordinate) {
        userLocation = location
        _uiState.update { current ->
            if (current.incidents.isEmpty()) {
                current
            } else {
                current.copy(
                    incidents = current.incidents.map { item ->
                        item.copy(
                            distanceMeters = IncidentMapper.computeDistanceMeters(
                                incidentLat = item.y,
                                incidentLon = item.x,
                                userLocation = location,
                                fallbackDistanceMeters = item.distanceMeters,
                            ),
                        )
                    },
                )
            }
        }
    }

    fun search(text: String) {
        _uiState.update { it.copy(searchQuery = text) }
        searchJob?.cancel()
        searchJob = scope.launch {
            if (searchDebounceMs > 0L) {
                delay(searchDebounceMs)
            }
            val normalized = text.trim().ifBlank { null }
            val currentFilter = _uiState.value.filter
            if (currentFilter.text == normalized) return@launch
            loadFirstPage(currentFilter.copy(text = normalized))
        }
    }

    fun updateFilter(newFilter: IncidentFilter) {
        searchJob?.cancel()
        loadJob?.cancel()
        loadMoreJob?.cancel()

        val previousFilter = _uiState.value.filter
        val currentGen = ++generation

        loadJob = scope.launch {
            val resolvedFilter = when {
                !newFilter.nearMe &&
                    previousFilter.nearMe &&
                    newFilter.lat == previousFilter.lat &&
                    newFilter.lon == previousFilter.lon -> {
                    newFilter.copy(
                        lat = null,
                        lon = null,
                        radiusMeters = null,
                        order = IncidentSortOrder.RECENT,
                    )
                }

                newFilter.nearMe || newFilter.radiusMeters != null -> {
                    val filterLat = newFilter.lat
                    val filterLon = newFilter.lon
                    if (filterLat != null && filterLon != null) {
                        userLocation = Coordinate(lat = filterLat, lon = filterLon)
                        newFilter.copy(
                            nearMe = true,
                            order = IncidentSortOrder.DISTANCE,
                        )
                    } else {
                        val location = userLocation ?: when (val result = readLocationForFilter()) {
                            is FilterLocationOutcome.Resolved -> result.coordinate
                            is FilterLocationOutcome.Unavailable -> {
                                if (currentGen != generation) return@launch
                                _uiState.update {
                                    it.copy(
                                        isLoading = false,
                                        isLoadingMore = false,
                                        errorMessage = result.message,
                                    )
                                }
                                return@launch
                            }
                        }
                        if (currentGen != generation) return@launch
                        userLocation = location
                        newFilter.copy(
                            nearMe = true,
                            lat = location.lat,
                            lon = location.lon,
                            order = IncidentSortOrder.DISTANCE,
                        )
                    }
                }

                else -> newFilter
            }

            fetchFirstPage(resolvedFilter, currentGen)
        }
    }

    fun selectCategory(categoryId: Int?) {
        updateFilter(_uiState.value.filter.copy(categoryId = categoryId))
    }

    fun selectRadiusMeters(radiusMeters: Int?) {
        val current = _uiState.value.filter
        val next = if (radiusMeters == null) {
            current.copy(radiusMeters = null)
        } else {
            current.copy(nearMe = true, radiusMeters = radiusMeters)
        }
        updateFilter(next)
    }

    fun toggleNearMe() {
        val current = _uiState.value.filter
        val next = if (current.nearMe) {
            current.copy(nearMe = false, radiusMeters = null)
        } else {
            current.copy(nearMe = true)
        }
        updateFilter(next)
    }

    fun toggleIncludeClosed() {
        val current = _uiState.value.filter
        updateFilter(current.copy(includeClosed = !current.includeClosed))
    }

    fun reload() {
        searchJob?.cancel()
        loadFirstPage(_uiState.value.filter)
    }

    /** Atualiza já as páginas carregadas, por exemplo depois de uma tarefa mudar de estado. */
    fun refresh() {
        val state = _uiState.value
        if (loadJob?.isActive == true && !state.isLoading) return // à espera da localização: o pedido ainda vai sair
        if (loadedPages <= 0 || state.isLoading || state.isLoadingMore) {
            loadFirstPage(state.filter)
            return
        }
        ++generation // descarta uma atualização periódica pedida antes da mudança
        scope.launch { refreshLoadedPages() }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore || loadedPages <= 0) return

        val currentGen = generation
        val nextPage = loadedPages + 1
        val activeFilter = state.filter

        loadMoreJob = scope.launch {
            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            val result = listIncidents(activeFilter, nextPage, pageSize)
            if (currentGen != generation) return@launch

            when (result) {
                is AppResult.Success -> {
                    val newItems = result.data.items.map { IncidentMapper.toFeedItem(it, userLocation) }
                    loadedPages = nextPage
                    _uiState.update { current ->
                        val seenIds = current.incidents.mapTo(HashSet()) { it.id }
                        val merged = current.incidents + newItems.filter { it.id !in seenIds }
                        current.copy(
                            incidents = merged,
                            hasMore = result.data.hasMore,
                            isLoadingMore = false,
                            errorMessage = null,
                        )
                    }
                }

                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            errorMessage = result.toDisplayMessage(),
                        )
                    }
                }
            }
        }
    }

    fun toggleMode() {
        _uiState.update { current ->
            current.copy(
                mode = if (current.mode == FeedMode.LIST) FeedMode.MAP else FeedMode.LIST,
            )
        }
    }

    fun setMode(mode: FeedMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    private fun loadFirstPage(filter: IncidentFilter) {
        loadJob?.cancel()
        loadMoreJob?.cancel()
        val currentGen = ++generation
        loadJob = scope.launch {
            fetchFirstPage(filter, currentGen)
        }
    }

    private suspend fun fetchFirstPage(filter: IncidentFilter, currentGen: Long) {
        _uiState.update {
            it.copy(
                filter = filter,
                searchQuery = filter.text.orEmpty(),
                isLoading = true,
                isLoadingMore = false,
                errorMessage = null,
            )
        }

        val result = listIncidents(filter, IncidentFilter.DEFAULT_PAGE, pageSize)
        if (currentGen != generation) return

        when (result) {
            is AppResult.Success -> {
                loadedPages = IncidentFilter.DEFAULT_PAGE
                _uiState.update {
                    it.copy(
                        incidents = result.data.items.map { dto -> IncidentMapper.toFeedItem(dto, userLocation) },
                        hasMore = result.data.hasMore,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }

            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.toDisplayMessage(),
                    )
                }
            }
        }
    }

    private suspend fun refreshLoadedPages() {
        val pagesToRefresh = loadedPages
        val state = _uiState.value
        if (pagesToRefresh <= 0 || state.isLoading || state.isLoadingMore) return

        val currentGen = generation
        val activeFilter = state.filter
        val refreshed = mutableListOf<IncidentFeedItem>()
        val seenIds = HashSet<Int>()
        var lastHasMore = false
        var refreshedPages = 0

        for (page in IncidentFilter.DEFAULT_PAGE..pagesToRefresh) {
            if (currentGen != generation) return
            when (val result = listIncidents(activeFilter, page, pageSize)) {
                is AppResult.Success -> {
                    if (currentGen != generation) return
                    for (dto in result.data.items) {
                        if (seenIds.add(dto.id)) {
                            refreshed += IncidentMapper.toFeedItem(dto, userLocation)
                        }
                    }
                    refreshedPages = page
                    lastHasMore = result.data.hasMore
                    if (!result.data.hasMore) break
                }

                is AppResult.Error -> {
                    if (currentGen != generation) return
                    _uiState.update { it.copy(errorMessage = result.toDisplayMessage()) }
                    return
                }
            }
        }

        if (currentGen != generation) return
        loadedPages = refreshedPages.coerceAtLeast(IncidentFilter.DEFAULT_PAGE)
        _uiState.update {
            it.copy(
                incidents = refreshed,
                hasMore = lastHasMore,
                errorMessage = null,
            )
        }
    }

    private suspend fun readLocationOrNull(): Coordinate? =
        if (lastKnownLocation != null) {
            (lastKnownLocation.invoke() as? LocationResult.Success)?.coordinate
        } else {
            currentLocation()
        }

    private suspend fun readLocationForFilter(): FilterLocationOutcome {
        val provider = lastKnownLocation
        if (provider != null) {
            return when (val result = provider()) {
                is LocationResult.Success -> FilterLocationOutcome.Resolved(result.coordinate)
                else -> FilterLocationOutcome.Unavailable(result.toErrorMessage())
            }
        }
        val coord = currentLocation()
        return if (coord != null) {
            FilterLocationOutcome.Resolved(coord)
        } else {
            FilterLocationOutcome.Unavailable(LOCATION_UNAVAILABLE_MESSAGE)
        }
    }

    private sealed interface FilterLocationOutcome {
        data class Resolved(val coordinate: Coordinate) : FilterLocationOutcome
        data class Unavailable(val message: String) : FilterLocationOutcome
    }

    private fun AppResult.Error.toDisplayMessage(): String = when (this) {
        is AppResult.NoConnection -> NO_CONNECTION_MESSAGE
        else -> message
    }

    companion object {
        const val DEFAULT_SEARCH_DEBOUNCE_MS = 300L
        const val DEFAULT_REFRESH_INTERVAL_MS = 30_000L
        const val NO_CONNECTION_MESSAGE = "Sem ligação ao servidor."
        const val LOCATION_UNAVAILABLE_MESSAGE = "Não foi possível obter a tua localização."
    }
}
