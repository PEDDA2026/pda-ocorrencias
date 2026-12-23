package ocorrencias.grupo2.pda.estga.presentation.incidents

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentMapper
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class MyIncidentsState(
    val incidents: List<IncidentFeedItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
)

class MyIncidentsViewModel(
    private val listMyIncidents: suspend (Int, Int) -> AppResult<Page<IncidentSummaryDto>>,
    private val pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        api: IncidentsApi,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listMyIncidents = { page, size -> api.getMyIncidents(page = page, pageSize = size) },
        pageSize = pageSize,
        dispatcher = dispatcher,
    )

    private val _uiState = MutableStateFlow(MyIncidentsState())
    val uiState: StateFlow<MyIncidentsState> = _uiState.asStateFlow()

    private var loadedPages = 0
    private var generation = 0L
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        loadJob?.cancel()
        loadMoreJob?.cancel()
        val currentGen = ++generation
        loadJob = scope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    errorMessage = null,
                )
            }

            val result = listMyIncidents(IncidentFilter.DEFAULT_PAGE, pageSize)
            if (currentGen != generation) return@launch

            when (result) {
                is AppResult.Success -> {
                    loadedPages = IncidentFilter.DEFAULT_PAGE
                    _uiState.update {
                        it.copy(
                            incidents = result.data.items.map(IncidentMapper::toFeedItem),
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
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore || loadedPages <= 0) return

        val currentGen = generation
        val nextPage = loadedPages + 1

        loadMoreJob = scope.launch {
            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            val result = listMyIncidents(nextPage, pageSize)
            if (currentGen != generation) return@launch

            when (result) {
                is AppResult.Success -> {
                    val newItems = result.data.items.map(IncidentMapper::toFeedItem)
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

    private fun AppResult.Error.toDisplayMessage(): String = when (this) {
        is AppResult.NoConnection -> NO_CONNECTION_MESSAGE
        else -> message
    }

    companion object {
        const val NO_CONNECTION_MESSAGE = "Sem ligação ao servidor."
    }
}
