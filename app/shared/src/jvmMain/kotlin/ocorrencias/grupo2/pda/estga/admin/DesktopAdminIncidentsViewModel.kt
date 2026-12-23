package ocorrencias.grupo2.pda.estga.admin

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AdminApi
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentMapper
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class AdminManagedIncidentItem(
    val feedItem: IncidentFeedItem,
    val isHidden: Boolean,
    val invalidationsCount: Int,
    val isPossibleFalseReport: Boolean = false,
) {
    val id: Int get() = feedItem.id
}

data class AdminIncidentsState(
    val searchQuery: String = "",
    val removed: Boolean? = null,
    val flagged: Boolean = false,
    val incidents: List<AdminManagedIncidentItem> = emptyList(),
    val selectedIncident: AdminManagedIncidentItem? = null,
    val selectedDetail: IncidentDetailDto? = null,
    val isLoading: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isModerating: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopAdminIncidentsViewModel(
    private val listIncidents: suspend (q: String?, removed: Boolean?, flagged: Boolean) -> AppResult<Page<ManagedIncidentDto>>,
    private val getIncidentDetail: suspend (Int) -> AppResult<IncidentDetailDto>,
    private val removeIncident: suspend (Int) -> AppResult<Unit>,
    private val restoreIncident: suspend (Int) -> AppResult<Unit>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        adminApi: AdminApi = AdminApi(),
        incidentsApi: IncidentsApi = IncidentsApi(),
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listIncidents = { q, removed, flagged ->
            adminApi.listIncidents(q = q, removed = removed, flagged = flagged)
        },
        getIncidentDetail = incidentsApi::getIncident,
        removeIncident = adminApi::removeIncident,
        restoreIncident = adminApi::restoreIncident,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private val _uiState = MutableStateFlow(AdminIncidentsState())
    val uiState: StateFlow<AdminIncidentsState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val state = _uiState.value
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            when (
                val result = listIncidents(
                    state.searchQuery.takeIf { it.isNotBlank() },
                    state.removed,
                    state.flagged,
                )
            ) {
                is AppResult.Success -> {
                    val items = result.data.items.map { managed ->
                        AdminManagedIncidentItem(
                            feedItem = IncidentMapper.toFeedItem(managed.incident),
                            isHidden = managed.incident.isHidden,
                            invalidationsCount = managed.invalidationsCount,
                            isPossibleFalseReport = managed.isPossibleFalseReport,
                        )
                    }
                    val refreshedSelection = _uiState.value.selectedIncident?.let { selected ->
                        items.firstOrNull { it.id == selected.id }
                    }
                    _uiState.update { current ->
                        current.copy(
                            incidents = items,
                            selectedIncident = refreshedSelection,
                            selectedDetail = if (refreshedSelection == null) null else current.selectedDetail,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    if (refreshedSelection != null) {
                        loadSelectedDetail(refreshedSelection.id)
                    }
                }
                is AppResult.NoConnection -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Sem ligação ao servidor.",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, actionMessage = null) }
        loadData()
    }

    fun onRemovedFilterChanged(removed: Boolean?) {
        if (_uiState.value.removed == removed) return
        _uiState.update { it.copy(removed = removed, actionMessage = null) }
        loadData()
    }

    fun onFlaggedToggled() {
        _uiState.update { it.copy(flagged = !it.flagged, actionMessage = null) }
        loadData()
    }

    fun onIncidentSelected(incident: AdminManagedIncidentItem) {
        _uiState.update {
            it.copy(
                selectedIncident = incident,
                selectedDetail = if (it.selectedDetail?.id == incident.id) it.selectedDetail else null,
                actionMessage = null,
                errorMessage = null,
            )
        }
        loadSelectedDetail(incident.id)
    }

    fun onRemoveIncidentClick(incident: AdminManagedIncidentItem) {
        if (_uiState.value.isModerating) return
        scope.launch {
            _uiState.update { it.copy(isModerating = true, errorMessage = null, actionMessage = null) }
            when (val result = removeIncident(incident.id)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isModerating = false,
                            actionMessage = "Ocorrência #${incident.id} removida.",
                        )
                    }
                    loadData()
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isModerating = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onRestoreIncidentClick(incident: AdminManagedIncidentItem) {
        if (_uiState.value.isModerating) return
        scope.launch {
            _uiState.update { it.copy(isModerating = true, errorMessage = null, actionMessage = null) }
            when (val result = restoreIncident(incident.id)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isModerating = false,
                            actionMessage = "Ocorrência #${incident.id} reposta.",
                        )
                    }
                    loadData()
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isModerating = false,
                            errorMessage = result.message,
                        )
                    }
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
}
