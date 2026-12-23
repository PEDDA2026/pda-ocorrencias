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
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.rules.StateMachine
import ocorrencias.grupo2.pda.estga.rules.Transition
import ocorrencias.grupo2.pda.estga.users.UserRoles

data class TechnicianIncidentState(
    val incident: IncidentDetailDto? = null,
    val transitions: List<Transition> = emptyList(),
    val canRespond: Boolean = false,
    val isLoading: Boolean = false,
    val isChangingState: Boolean = false,
    val errorMessage: String? = null, // carregamento
    val actionMessage: String? = null,
    val actionErrorMessage: String? = null,
    val isResponsePending: Boolean = false, // resposta na fila
)

/** Detalhe de uma tarefa do técnico: transições de estado permitidas e acompanhamento da resposta. */
class TechnicianIncidentViewModel(
    private val incidentId: Int?,
    private val getIncident: suspend (Int) -> AppResult<IncidentDetailDto>,
    private val transitionIncident: suspend (Int, TransitionIncidentRequest) -> AppResult<Unit>,
    private val currentUserId: () -> Int?,
    private val pendingCount: StateFlow<Int>,
    private val onIncidentChanged: () -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    private val _uiState = MutableStateFlow(TechnicianIncidentState())
    val uiState: StateFlow<TechnicianIncidentState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        if (incidentId == null) {
            _uiState.update { it.copy(errorMessage = NOT_FOUND_MESSAGE) }
        } else {
            reload()
        }
        scope.launch {
            var previous = pendingCount.value
            pendingCount.collect { count ->
                if (_uiState.value.isResponsePending) {
                    if (count < previous) reload()
                    if (count == 0) _uiState.update { it.copy(isResponsePending = false) }
                }
                previous = count
            }
        }
    }

    fun reload() {
        val id = incidentId ?: return
        loadJob?.cancel()
        loadJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getIncident(id)) {
                is AppResult.Success -> {
                    val dto = result.data
                    val userId = currentUserId()
                    val isAssigned = dto.assignedTechnicians.any { it.technicianId == userId }
                    _uiState.update {
                        it.copy(
                            incident = dto,
                            // Uma notificação antiga pode abrir uma ocorrência de que já foi retirado.
                            transitions = if (isAssigned) {
                                StateMachine.allowedTransitions(dto.state.state, UserRoles.TECHNICIAN)
                            } else {
                                emptyList()
                            },
                            canRespond = isAssigned && !StateMachine.isClosed(dto.state.state),
                            isLoading = false,
                        )
                    }
                }

                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun changeState(to: String) {
        val id = incidentId ?: return
        val state = _uiState.value
        if (state.isChangingState || state.transitions.none { it.to == to }) return
        _uiState.update { it.copy(isChangingState = true, actionMessage = null, actionErrorMessage = null) }

        scope.launch {
            when (val result = transitionIncident(id, TransitionIncidentRequest(state = to))) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isChangingState = false, actionMessage = STATE_CHANGED_MESSAGE) }
                    reload()
                    onIncidentChanged()
                }

                is AppResult.Error -> {
                    _uiState.update { it.copy(isChangingState = false, actionErrorMessage = result.message) }
                    // Numa recusa, alguém pode ter mudado o estado entretanto.
                    if (result is AppResult.Rejected) {
                        reload()
                        onIncidentChanged()
                    }
                }
            }
        }
    }

    fun onResponseSent() {
        _uiState.update { it.copy(actionMessage = RESPONSE_SENT_MESSAGE, actionErrorMessage = null) }
        reload()
    }

    fun onResponseSaved() {
        val isPending = pendingCount.value > 0
        _uiState.update { it.copy(isResponsePending = isPending, actionMessage = null, actionErrorMessage = null) }
        if (!isPending) reload() // a fila já esvaziou
    }

    companion object {
        const val NOT_FOUND_MESSAGE = "Ocorrência não encontrada."
        const val STATE_CHANGED_MESSAGE = "Estado atualizado."
        const val RESPONSE_SENT_MESSAGE = "Resposta enviada."
    }
}
