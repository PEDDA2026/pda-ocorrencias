package ocorrencias.grupo2.pda.estga.manager

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.api.EntityApi
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.StatesApi
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentMapper
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import java.util.UUID
import kotlin.time.Instant

private const val DEFAULT_REFRESH_INTERVAL_MS = 60_000L

/**
 * What the last answer for [filter] held. [oldest] is only set when the server cut the list, so that an older
 * incident moving up into the page is not taken for a new one, whatever order the items come in.
 */
private class ListRound(val filter: IncidentFilter, val ids: Set<Int>, val oldest: Pair<Instant, Int>?)

private val IncidentSummaryDto.age: Pair<Instant, Int>
    get() = Instant.parse(dateIso8601) to id

private val olderFirst = compareBy<Pair<Instant, Int>>({ it.first }, { it.second })

data class ManagerIncidentsState(
    val entityName: String = "Gestor de Entidade",
    val searchQuery: String = "",
    val states: List<StateDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val technicians: List<EntityTechnicianSummaryDto> = emptyList(),
    val selectedStateId: Int? = null,
    val selectedCategoryId: Int? = null,
    val withoutTechnicianOnly: Boolean = false,
    val includeClosed: Boolean = true,
    val incidents: List<IncidentFeedItem> = emptyList(),
    val newIncidentIds: Set<Int> = emptySet(),
    val selectedIncident: IncidentFeedItem? = null,
    val selectedDetail: IncidentDetailDto? = null,
    val selectedTechnicianIdToAssign: Int? = null,
    val responseText: String = "",
    val countTotal: Long = 0,
    val countPorTratar: Long = 0,
    val countEmAnalise: Long = 0,
    val countResolvidas: Long = 0,
    val isLoading: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopManagerIncidentsViewModel(
    private val getEntityIncidents: suspend (IncidentFilter) -> AppResult<EntityIncidentsPageDto>,
    private val getIncidentDetail: suspend (Int) -> AppResult<IncidentDetailDto>,
    private val listStates: suspend () -> AppResult<List<StateDto>>,
    private val listCategories: suspend () -> AppResult<List<CategoryDto>>,
    private val listTechnicians: suspend () -> AppResult<EntityTechniciansPageDto>,
    private val transitionIncident: suspend (Int, TransitionIncidentRequest) -> AppResult<Unit>,
    private val unassignTechnician: suspend (Int, Int) -> AppResult<Unit> = { _, _ -> AppResult.Success(Unit) },
    private val createResponse: suspend (Int, CreateResponseRequest) -> AppResult<CreateResponseResponse>,
    entityName: String = "Gestor de Entidade",
    refreshIntervalMs: Long = DEFAULT_REFRESH_INTERVAL_MS,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        incidentsApi: IncidentsApi = IncidentsApi(),
        entityApi: EntityApi = EntityApi(),
        statesApi: StatesApi = StatesApi(),
        entityName: String = "Gestor de Entidade",
        refreshIntervalMs: Long = DEFAULT_REFRESH_INTERVAL_MS,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        getEntityIncidents = { filter ->
            incidentsApi.getEntityIncidents(filter = filter, page = 1, pageSize = IncidentFilter.MAX_PAGE_SIZE)
        },
        getIncidentDetail = incidentsApi::getIncident,
        listStates = statesApi::listStates,
        listCategories = incidentsApi::listCategories,
        listTechnicians = { entityApi.listTechnicians(page = 1, pageSize = IncidentFilter.MAX_PAGE_SIZE) },
        transitionIncident = entityApi::transitionIncident,
        unassignTechnician = entityApi::unassignTechnician,
        createResponse = { incidentId, req -> incidentsApi.createResponse(incidentId, req) },
        entityName = entityName,
        refreshIntervalMs = refreshIntervalMs,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private var refreshJob: Job? = null
    private var lastRound: ListRound? = null
    /** The message the last failed [loadData] put on screen, so that a later refresh can take it back. */
    private var listError: String? = null
    private val _uiState = MutableStateFlow(ManagerIncidentsState(entityName = entityName))
    val uiState: StateFlow<ManagerIncidentsState> = _uiState.asStateFlow()

    init {
        loadReferenceData()
        loadData()
        if (refreshIntervalMs > 0L) {
            scope.launch {
                while (true) {
                    delay(refreshIntervalMs)
                    refreshSilently()
                }
            }
        }
    }

    private fun loadReferenceData() {
        scope.launch {
            when (val statesRes = listStates()) {
                is AppResult.Success -> _uiState.update { it.copy(states = statesRes.data) }
                is AppResult.Error -> Unit
            }
            when (val catsRes = listCategories()) {
                is AppResult.Success -> _uiState.update { it.copy(categories = catsRes.data) }
                is AppResult.Error -> Unit
            }
            when (val techsRes = listTechnicians()) {
                is AppResult.Success -> {
                    val techs = techsRes.data.page.items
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

    fun loadData() {
        loadJob?.cancel()
        refreshJob?.cancel()
        listError = null
        val filter = currentFilter()
        if (filter != lastRound?.filter) {
            lastRound = null
            _uiState.update { it.copy(newIncidentIds = emptySet()) }
        }
        loadJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            when (val result = getEntityIncidents(filter)) {
                is AppResult.Success -> {
                    val arrived = registerRound(filter, result.data.page)
                    val previousSelection = _uiState.value.selectedIncident
                    _uiState.update { state ->
                        val shown = state.withPage(result.data, arrived)
                        val refreshedSelection = shown.incidents.firstOrNull { it.id == previousSelection?.id }
                        shown.copy(
                            selectedIncident = refreshedSelection,
                            selectedDetail = if (refreshedSelection == null) null else state.selectedDetail,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    _uiState.value.selectedIncident?.let { loadSelectedDetail(it.id) }
                }
                is AppResult.Error -> {
                    val message = if (result is AppResult.NoConnection) "Sem ligação ao servidor." else result.message
                    listError = message
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
            }
        }
    }

    /** Updates the list and the counts, and takes back a list loading error. Nothing else on screen changes. */
    private fun refreshSilently() {
        if (_uiState.value.isSubmitting || loadJob?.isActive == true || refreshJob?.isActive == true) return
        refreshJob = scope.launch {
            val filter = currentFilter()
            val result = getEntityIncidents(filter)
            // A load or a submission started meanwhile: this answer is older than what they will show.
            ensureActive()
            if (result is AppResult.Success) {
                val arrived = registerRound(filter, result.data.page)
                _uiState.update {
                    val shown = it.withPage(result.data, arrived)
                    if (shown.errorMessage == listError) shown.copy(errorMessage = null) else shown
                }
                listError = null
            }
        }
    }

    private fun currentFilter(): IncidentFilter {
        val current = _uiState.value
        return IncidentFilter(
            text = current.searchQuery.takeIf { it.isNotBlank() }?.trim(),
            categoryId = current.selectedCategoryId,
            stateId = current.selectedStateId,
            withoutTechnician = if (current.withoutTechnicianOnly) true else null,
            includeClosed = current.includeClosed,
        )
    }

    /** Keeps this answer for the next one and returns the ids that arrived since the previous one. */
    private fun registerRound(filter: IncidentFilter, page: Page<IncidentSummaryDto>): Set<Int> {
        val previous = lastRound?.takeIf { it.filter == filter }
        lastRound = ListRound(
            filter = filter,
            ids = page.items.map { it.id }.toSet(),
            oldest = if (page.hasMore) page.items.map { it.age }.minWithOrNull(olderFirst) else null,
        )
        if (previous == null) return emptySet()
        return page.items
            .filter { item ->
                item.id !in previous.ids &&
                    (previous.oldest == null || olderFirst.compare(item.age, previous.oldest) > 0)
            }
            .map { it.id }
            .toSet()
    }

    private fun ManagerIncidentsState.withPage(data: EntityIncidentsPageDto, arrived: Set<Int>): ManagerIncidentsState {
        val countsByState = data.counts.associate { IncidentStates.normalize(it.state) to it.total }
        return copy(
            incidents = data.page.items.map(IncidentMapper::toFeedItem),
            newIncidentIds = newIncidentIds + arrived.filter { it != selectedIncident?.id },
            countTotal = data.counts.sumOf { it.total },
            countPorTratar = (countsByState[IncidentStates.REPORTED] ?: 0L) +
                (countsByState[IncidentStates.ASSIGNED_TECHNICIAN] ?: 0L),
            countEmAnalise = countsByState[IncidentStates.IN_ANALYSIS] ?: 0L,
            countResolvidas = countsByState[IncidentStates.CLOSED] ?: 0L,
        )
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, actionMessage = null) }
        loadData()
    }

    fun onStateSelected(stateId: Int?) {
        if (_uiState.value.selectedStateId == stateId) return
        val closedStateId = _uiState.value.states
            .firstOrNull { IncidentStates.normalize(it.state) == IncidentStates.CLOSED }
            ?.id
        _uiState.update { current ->
            current.copy(
                selectedStateId = stateId,
                includeClosed = if (stateId != null && stateId == closedStateId) true else current.includeClosed,
                actionMessage = null,
            )
        }
        loadData()
    }

    fun onCategorySelected(categoryId: Int?) {
        if (_uiState.value.selectedCategoryId == categoryId) return
        _uiState.update { it.copy(selectedCategoryId = categoryId, actionMessage = null) }
        loadData()
    }

    fun onToggleWithoutTechnician() {
        _uiState.update { it.copy(withoutTechnicianOnly = !it.withoutTechnicianOnly, actionMessage = null) }
        loadData()
    }

    fun onToggleIncludeClosed() {
        _uiState.update { it.copy(includeClosed = !it.includeClosed, actionMessage = null) }
        loadData()
    }

    fun onIncidentSelected(incident: IncidentFeedItem) {
        _uiState.update {
            it.copy(
                selectedIncident = incident,
                newIncidentIds = it.newIncidentIds - incident.id,
                selectedDetail = if (it.selectedDetail?.id == incident.id) it.selectedDetail else null,
                responseText = "",
                errorMessage = null,
                actionMessage = null,
            )
        }
        loadSelectedDetail(incident.id)
    }

    fun onTechnicianToAssignSelected(technicianId: Int?) {
        _uiState.update { it.copy(selectedTechnicianIdToAssign = technicianId, errorMessage = null) }
    }

    fun onAssignTechnicianClick() {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return
        val techId = state.selectedTechnicianIdToAssign
        if (techId == null) {
            _uiState.update { it.copy(errorMessage = "Seleciona um técnico para atribuir.") }
            return
        }

        refreshJob?.cancel()
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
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
                    loadData()
                }
                is AppResult.Error -> onActionFailed(incident.id, result)
            }
        }
    }

    fun onUnassignTechnicianClick(technicianId: Int) {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return

        refreshJob?.cancel()
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            when (val result = unassignTechnician(incident.id, technicianId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Técnico removido da ocorrência #${incident.id}.",
                        )
                    }
                    loadData()
                }
                is AppResult.Error -> onActionFailed(incident.id, result)
            }
        }
    }

    fun onCloseIncidentClick() {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return

        refreshJob?.cancel()
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val request = TransitionIncidentRequest(state = IncidentStates.CLOSED)
            when (val result = transitionIncident(incident.id, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Ocorrência #${incident.id} fechada.",
                        )
                    }
                    loadData()
                }
                is AppResult.Error -> onActionFailed(incident.id, result)
            }
        }
    }

    fun onResponseTextChanged(text: String) {
        _uiState.update { it.copy(responseText = text, errorMessage = null, actionMessage = null) }
    }

    fun onSendResponseClick() {
        val state = _uiState.value
        val incident = state.selectedIncident ?: return
        if (state.isSubmitting) return
        val text = state.responseText.trim()
        if (text.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Escreve o texto da resposta.") }
            return
        }

        refreshJob?.cancel()
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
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
                is AppResult.Error -> onActionFailed(incident.id, result)
            }
        }
    }

    private fun onActionFailed(incidentId: Int, error: AppResult.Error) {
        listError = null
        _uiState.update { it.copy(isSubmitting = false, errorMessage = error.message) }
        // A refusal means someone else may have changed the incident, so the offered actions can be out of date.
        if (error is AppResult.Rejected && _uiState.value.selectedIncident?.id == incidentId) {
            loadSelectedDetail(incidentId)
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
