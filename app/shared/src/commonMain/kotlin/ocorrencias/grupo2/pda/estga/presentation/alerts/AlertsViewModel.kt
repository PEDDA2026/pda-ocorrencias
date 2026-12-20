package ocorrencias.grupo2.pda.estga.presentation.alerts

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AlertsApi
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class AlertsState(
    val isAuthenticated: Boolean = false,
    val areaAlerts: List<NotificationDto> = emptyList(),
    val responses: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0,
    val isLoading: Boolean = false,
    /** Já houve uma lista do servidor: antes disso, "vazio" ainda não quer dizer nada. */
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Alertas das áreas seguidas e respostas às ocorrências do cidadão.
 *
 * Tudo corre no dispatcher do ViewModel (e do ecrã que chama [keepRefreshing]): o estado
 * local não tem outra sincronização.
 */
class AlertsViewModel(
    private val loadNotifications: suspend () -> AppResult<List<NotificationDto>>,
    private val markRead: suspend (id: Int, isRead: Boolean) -> AppResult<Unit>,
    isAuthenticated: Boolean,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        api: AlertsApi,
        sessionStore: SessionStore,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        // A lista completa, sem `desde`: assim vê-se o que foi lido noutro telemóvel.
        loadNotifications = { api.listNotifications(limit = MAX_NOTIFICATIONS) },
        markRead = { id, isRead -> api.markNotificationRead(id, isRead) },
        isAuthenticated = sessionStore.read() != null,
        dispatcher = dispatcher,
    )

    private val _state = MutableStateFlow(AlertsState(isAuthenticated = isAuthenticated))
    val state: StateFlow<AlertsState> = _state.asStateFlow()

    private var loading = false

    // Lidos neste dispositivo e ainda não confirmados pelo servidor numa lista.
    private val locallyRead = mutableSetOf<Int>()

    /** Carrega, espera 60 s e repete até o chamador ser cancelado (o ecrã sai de vista). */
    suspend fun keepRefreshing() {
        if (!_state.value.isAuthenticated) return
        while (true) {
            load()
            delay(REFRESH_INTERVAL_MILLIS)
        }
    }

    fun refresh() {
        scope.launch { load() }
    }

    /**
     * Marca como lida (no estado já, no servidor em segundo plano) e entrega o id da ocorrência
     * a [onOpenIncident]. O callback é argumento para o ViewModel não guardar o `navController`.
     */
    fun openAlert(notification: NotificationDto, onOpenIncident: (Int) -> Unit) {
        val unread = findNotification(notification.id)?.takeUnless { it.isRead }
        if (unread != null) {
            locallyRead += unread.id
            _state.update { applyReadState(it) }
            scope.launch { sendRead(unread.id) }
        }
        notification.incidentId?.let(onOpenIncident)
    }

    private suspend fun sendRead(id: Int) {
        val result = markRead(id, true)
        if (result is AppResult.Error) {
            locallyRead -= id
            _state.update { state ->
                applyReadState(state.withNotification(id) { it.copy(isRead = false) })
                    .copy(errorMessage = result.message)
            }
        }
    }

    private suspend fun load() {
        if (!_state.value.isAuthenticated || loading) return
        loading = true
        _state.update { it.copy(isLoading = true) }
        try {
            when (val result = loadNotifications()) {
                is AppResult.Success -> {
                    val list = result.data
                    // O servidor já devolve como lidas as que confirmou; as outras ficam no conjunto.
                    val confirmed = list.filter { it.isRead }.mapTo(mutableSetOf()) { it.id }
                    val present = list.mapTo(mutableSetOf()) { it.id }
                    locallyRead.retainAll { it in present && it !in confirmed }
                    _state.update { it.withList(list).copy(errorMessage = null, hasLoaded = true) }
                }
                is AppResult.Error -> _state.update { it.copy(errorMessage = result.message) }
            }
        } finally {
            loading = false
            _state.update { it.copy(isLoading = false) }
        }
    }

    private fun findNotification(id: Int): NotificationDto? =
        _state.value.areaAlerts.firstOrNull { it.id == id }
            ?: _state.value.responses.firstOrNull { it.id == id }

    private fun AlertsState.withList(list: List<NotificationDto>): AlertsState {
        val shown = list.map { if (it.id in locallyRead) it.copy(isRead = true) else it }
        return copy(
            areaAlerts = shown.filter { it.type == NotificationDto.TYPE_INCIDENT_ALERT },
            responses = shown.filter { it.type == NotificationDto.TYPE_INCIDENT_RESPONSE },
        ).withUnreadCount()
    }

    private fun applyReadState(state: AlertsState): AlertsState = state.copy(
        areaAlerts = state.areaAlerts.map(::withLocalRead),
        responses = state.responses.map(::withLocalRead),
    ).withUnreadCount()

    private fun withLocalRead(n: NotificationDto) = if (n.id in locallyRead) n.copy(isRead = true) else n

    private fun AlertsState.withNotification(id: Int, change: (NotificationDto) -> NotificationDto) = copy(
        areaAlerts = areaAlerts.map { if (it.id == id) change(it) else it },
        responses = responses.map { if (it.id == id) change(it) else it },
    )

    private fun AlertsState.withUnreadCount() =
        copy(unreadCount = areaAlerts.count { !it.isRead } + responses.count { !it.isRead })

    companion object {
        const val REFRESH_INTERVAL_MILLIS = 60_000L
        const val MAX_NOTIFICATIONS = 200
    }
}
