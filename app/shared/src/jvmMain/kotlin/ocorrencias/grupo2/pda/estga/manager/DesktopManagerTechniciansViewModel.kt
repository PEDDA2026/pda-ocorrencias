package ocorrencias.grupo2.pda.estga.manager

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateTechnicianRequest
import ocorrencias.grupo2.pda.estga.api.EntityApi
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.api.UpdateTechnicianRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentMapper
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

sealed class RightPanelState {
    data object Create : RightPanelState()
    data class Details(val technician: EntityTechnicianSummaryDto) : RightPanelState()
    data class Assign(val technician: EntityTechnicianSummaryDto) : RightPanelState()
}

data class ManagerTechniciansState(
    val entityName: String = "Gestor de Entidade",
    val searchQuery: String = "",
    val activeFilter: TechnicianAvailabilityFilter = TechnicianAvailabilityFilter.ALL,
    val technicians: List<EntityTechnicianSummaryDto> = emptyList(),
    val countTotal: Long = 0,
    val countAvailable: Long = 0,
    val countInField: Long = 0,
    val rightPanelState: RightPanelState = RightPanelState.Create,
    val selectedDetail: EntityTechnicianDetailDto? = null,
    val isLoadingDetail: Boolean = false,
    val openIncidentsToAssign: List<IncidentFeedItem> = emptyList(),
    val isLoadingOpenIncidents: Boolean = false,
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopManagerTechniciansViewModel(
    private val listTechnicians: suspend (q: String?, filter: TechnicianAvailabilityFilter) -> AppResult<EntityTechniciansPageDto>,
    private val getTechnicianDetail: suspend (Int) -> AppResult<EntityTechnicianDetailDto>,
    private val createTechnician: suspend (CreateTechnicianRequest) -> AppResult<EntityMemberDto>,
    private val updateTechnician: suspend (Int, UpdateTechnicianRequest) -> AppResult<EntityMemberDto>,
    private val listUnassignedIncidents: suspend () -> AppResult<EntityIncidentsPageDto>,
    private val assignIncident: suspend (Int, TransitionIncidentRequest) -> AppResult<Unit>,
    entityName: String = "Gestor de Entidade",
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        entityApi: EntityApi = EntityApi(),
        incidentsApi: IncidentsApi = IncidentsApi(),
        entityName: String = "Gestor de Entidade",
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listTechnicians = { q, filter -> entityApi.listTechnicians(q = q, filter = filter) },
        getTechnicianDetail = entityApi::getTechnicianDetail,
        createTechnician = entityApi::createTechnician,
        updateTechnician = entityApi::updateTechnician,
        listUnassignedIncidents = {
            incidentsApi.getEntityIncidents(
                filter = IncidentFilter(withoutTechnician = true, includeClosed = false),
                page = 1,
                pageSize = IncidentFilter.MAX_PAGE_SIZE,
            )
        },
        assignIncident = entityApi::transitionIncident,
        entityName = entityName,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private var openIncidentsJob: Job? = null
    private val _uiState = MutableStateFlow(ManagerTechniciansState(entityName = entityName))
    val uiState: StateFlow<ManagerTechniciansState> = _uiState.asStateFlow()

    init {
        loadTechnicians()
    }

    fun loadTechnicians() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val state = _uiState.value
            val query = state.searchQuery.takeIf { it.isNotBlank() }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listTechnicians(query, state.activeFilter)) {
                is AppResult.Success -> {
                    val items = result.data.page.items
                    val counts = result.data.counts
                    _uiState.update { current ->
                        val updatedPanel = when (val panel = current.rightPanelState) {
                            is RightPanelState.Details -> {
                                items.firstOrNull { it.id == panel.technician.id }
                                    ?.let { RightPanelState.Details(it) }
                                    ?: panel
                            }
                            is RightPanelState.Assign -> {
                                items.firstOrNull { it.id == panel.technician.id }
                                    ?.let { RightPanelState.Assign(it) }
                                    ?: panel
                            }
                            RightPanelState.Create -> RightPanelState.Create
                        }
                        current.copy(
                            technicians = items,
                            countTotal = counts.total,
                            countAvailable = counts.available,
                            countInField = counts.inField,
                            rightPanelState = updatedPanel,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, actionMessage = null) }
        loadTechnicians()
    }

    fun setFilter(filter: TechnicianAvailabilityFilter) {
        if (_uiState.value.activeFilter == filter) return
        _uiState.update { it.copy(activeFilter = filter, actionMessage = null) }
        loadTechnicians()
    }

    fun onShowDetails(technician: EntityTechnicianSummaryDto) {
        _uiState.update {
            it.copy(
                rightPanelState = RightPanelState.Details(technician),
                selectedDetail = null,
                formName = technician.name,
                formEmail = technician.email,
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null,
                actionMessage = null,
            )
        }
        loadTechnicianDetail(technician.id)
    }

    fun onShowAssign(technician: EntityTechnicianSummaryDto) {
        _uiState.update {
            it.copy(
                rightPanelState = RightPanelState.Assign(technician),
                errorMessage = null,
                actionMessage = null,
            )
        }
        loadUnassignedIncidents()
    }

    fun resetToCreateMode() {
        detailJob?.cancel()
        openIncidentsJob?.cancel()
        _uiState.update {
            it.copy(
                rightPanelState = RightPanelState.Create,
                selectedDetail = null,
                formName = "",
                formEmail = "",
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName, errorMessage = null, actionMessage = null) }
    }

    fun onFormEmailChanged(newEmail: String) {
        _uiState.update { it.copy(formEmail = newEmail, errorMessage = null, actionMessage = null) }
    }

    fun onFormPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(formPassword = newPassword, errorMessage = null, actionMessage = null) }
    }

    fun onFormConfirmPasswordChanged(newConfirmPassword: String) {
        _uiState.update { it.copy(formConfirmPassword = newConfirmPassword, errorMessage = null, actionMessage = null) }
    }

    fun submitCreateTechnician() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val name = state.formName.trim()
        val email = state.formEmail.trim()
        val password = state.formPassword
        val confirm = state.formConfirmPassword
        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Preenche nome, email e password.") }
            return
        }
        if (password != confirm) {
            _uiState.update { it.copy(errorMessage = "As passwords não coincidem.") }
            return
        }

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val request = CreateTechnicianRequest(
                name = name,
                email = email,
                password = password,
                confirmPassword = confirm,
            )
            when (val result = createTechnician(request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formName = "",
                            formEmail = "",
                            formPassword = "",
                            formConfirmPassword = "",
                            actionMessage = "Conta de técnico criada com sucesso.",
                            errorMessage = null,
                        )
                    }
                    loadTechnicians()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun submitUpdateTechnician() {
        val state = _uiState.value
        val editing = (state.rightPanelState as? RightPanelState.Details)?.technician ?: return
        if (state.isSubmitting) return

        val name = state.formName.trim()
        val email = state.formEmail.trim()
        val newPassword = state.formPassword.takeIf { it.isNotBlank() }
        val newConfirm = state.formConfirmPassword.takeIf { it.isNotBlank() }
        if (name.isBlank() || email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Preenche nome e email.") }
            return
        }
        if (newPassword != null && newPassword != newConfirm) {
            _uiState.update { it.copy(errorMessage = "As passwords não coincidem.") }
            return
        }

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val request = UpdateTechnicianRequest(
                name = name,
                email = email,
                password = newPassword,
                confirmPassword = if (newPassword != null) newConfirm else null,
            )
            when (val result = updateTechnician(editing.id, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formPassword = "",
                            formConfirmPassword = "",
                            actionMessage = "Dados do técnico atualizados.",
                            errorMessage = null,
                        )
                    }
                    loadTechnicians()
                    loadTechnicianDetail(editing.id)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun assignIncidentToCurrentTechnician(incidentId: Int) {
        val state = _uiState.value
        val technician = (state.rightPanelState as? RightPanelState.Assign)?.technician ?: return
        if (state.isSubmitting) return

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val request = TransitionIncidentRequest(
                state = IncidentStates.ASSIGNED_TECHNICIAN,
                technicianId = technician.id,
            )
            when (val result = assignIncident(incidentId, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Ocorrência #$incidentId atribuída a ${technician.name}.",
                        )
                    }
                    loadUnassignedIncidents()
                    loadTechnicians()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    private fun loadTechnicianDetail(technicianId: Int) {
        detailJob?.cancel()
        detailJob = scope.launch {
            _uiState.update { it.copy(isLoadingDetail = true) }
            when (val result = getTechnicianDetail(technicianId)) {
                is AppResult.Success -> {
                    _uiState.update { current ->
                        val panel = current.rightPanelState as? RightPanelState.Details
                        if (panel != null && panel.technician.id == technicianId) {
                            current.copy(selectedDetail = result.data, isLoadingDetail = false)
                        } else {
                            current.copy(isLoadingDetail = false)
                        }
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoadingDetail = false, errorMessage = result.message) }
                }
            }
        }
    }

    private fun loadUnassignedIncidents() {
        openIncidentsJob?.cancel()
        openIncidentsJob = scope.launch {
            _uiState.update { it.copy(isLoadingOpenIncidents = true) }
            when (val result = listUnassignedIncidents()) {
                is AppResult.Success -> {
                    val items = result.data.page.items.map(IncidentMapper::toFeedItem)
                    _uiState.update {
                        it.copy(
                            openIncidentsToAssign = items,
                            isLoadingOpenIncidents = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoadingOpenIncidents = false, errorMessage = result.message) }
                }
            }
        }
    }
}
