package ocorrencias.grupo2.pda.estga.presentation.alerts

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.AlertsApi
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.DistritoDto
import ocorrencias.grupo2.pda.estga.api.GeoApi
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

/** As áreas seguidas de um concelho, pela ordem do servidor. */
data class AlertAreaGroup(
    val distritoName: String,
    val concelhoId: String,
    val concelhoName: String,
    val freguesias: List<AlertAreaDto>,
) {
    /** Remover o grupo todo: o concelho se tiver várias freguesias, senão a freguesia. */
    val removeType: String
        get() = if (freguesias.size > 1) AlertAreaRequest.TYPE_CONCELHO else AlertAreaRequest.TYPE_FREGUESIA
    val removeId: String
        get() = if (freguesias.size > 1) concelhoId else freguesias.first().freguesiaId
}

fun removalKey(type: String, areaId: String) = "$type:$areaId"

data class AlertAreasState(
    val isAuthenticated: Boolean = false,
    val groups: List<AlertAreaGroup> = emptyList(),
    val distritos: List<DistritoDto> = emptyList(),
    val concelhos: List<GeoItemDto> = emptyList(),
    val freguesias: List<GeoItemDto> = emptyList(),
    val selectedDistrito: DistritoDto? = null,
    val selectedConcelho: GeoItemDto? = null,
    /** Pela ordem em que foram marcadas; vazia é "Todas as freguesias". */
    val selectedFreguesias: List<GeoItemDto> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    /** Chaves [removalKey] dos pedidos de remoção em curso. */
    val removing: Set<String> = emptySet(),
    val listError: String? = null,
    val formError: String? = null,
    val saved: Boolean = false,
)

/** Serve os ecrãs "Áreas" e "Adicionar área", que partilham a mesma instância. */
class AlertAreasViewModel(
    private val listAreas: suspend () -> AppResult<List<AlertAreaDto>>,
    private val followArea: suspend (type: String, areaId: String) -> AppResult<Unit>,
    private val unfollowArea: suspend (type: String, areaId: String) -> AppResult<Unit>,
    private val loadDistritos: suspend () -> AppResult<List<DistritoDto>>,
    private val loadConcelhos: suspend (distritoId: String) -> AppResult<List<GeoItemDto>>,
    private val loadFreguesias: suspend (concelhoId: String) -> AppResult<List<GeoItemDto>>,
    isAuthenticated: Boolean,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        alertsApi: AlertsApi,
        geoApi: GeoApi,
        sessionStore: SessionStore,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listAreas = alertsApi::listAlertAreas,
        followArea = alertsApi::followArea,
        unfollowArea = alertsApi::unfollowArea,
        loadDistritos = geoApi::getDistritos,
        // As rotas /geo/distritos/{id}/concelhos e /geo/concelhos/{id}/freguesias devolvem só {id, name}.
        loadConcelhos = geoApi::listConcelhos,
        loadFreguesias = geoApi::listFreguesias,
        isAuthenticated = sessionStore.read() != null,
        dispatcher = dispatcher,
    )

    private val _state = MutableStateFlow(AlertAreasState(isAuthenticated = isAuthenticated))
    val state: StateFlow<AlertAreasState> = _state.asStateFlow()

    private var areasRequest = 0
    private var distritosJob: Job? = null
    private var concelhosJob: Job? = null
    private var freguesiasJob: Job? = null

    init {
        if (isAuthenticated) reloadAreas()
    }

    fun reloadAreas() {
        if (!_state.value.isAuthenticated) return
        scope.launch { fetchAreas() }
    }

    fun consumeSaved() {
        _state.update { it.copy(saved = false) }
    }

    /** Abre o formulário limpo; só vai buscar os distritos se ainda não os tiver. */
    fun startNewArea() {
        if (!_state.value.isAuthenticated) return
        concelhosJob?.cancel()
        freguesiasJob?.cancel()
        _state.update {
            it.copy(
                selectedDistrito = null,
                selectedConcelho = null,
                selectedFreguesias = emptyList(),
                concelhos = emptyList(),
                freguesias = emptyList(),
                formError = null,
                saved = false,
            )
        }
        if (_state.value.distritos.isEmpty() && distritosJob?.isActive != true) {
            distritosJob = scope.launch {
                when (val result = loadDistritos()) {
                    is AppResult.Success -> _state.update { it.copy(distritos = result.data) }
                    is AppResult.Error -> _state.update { it.copy(formError = result.message) }
                }
            }
        }
    }

    fun selectDistrito(distrito: DistritoDto) {
        concelhosJob?.cancel()
        freguesiasJob?.cancel()
        _state.update {
            it.copy(
                selectedDistrito = distrito,
                selectedConcelho = null,
                selectedFreguesias = emptyList(),
                concelhos = emptyList(),
                freguesias = emptyList(),
                formError = null,
            )
        }
        concelhosJob = scope.launch {
            when (val result = loadConcelhos(distrito.id)) {
                is AppResult.Success -> _state.update {
                    // Uma resposta atrasada de outro distrito nunca entra na lista.
                    if (it.selectedDistrito?.id == distrito.id) it.copy(concelhos = result.data) else it
                }
                is AppResult.Error -> _state.update {
                    if (it.selectedDistrito?.id == distrito.id) it.copy(formError = result.message) else it
                }
            }
        }
    }

    /** `null` é "Todos os concelhos". */
    fun selectConcelho(concelho: GeoItemDto?) {
        freguesiasJob?.cancel()
        _state.update {
            it.copy(
                selectedConcelho = concelho,
                selectedFreguesias = emptyList(),
                freguesias = emptyList(),
                formError = null,
            )
        }
        if (concelho == null) return
        freguesiasJob = scope.launch {
            when (val result = loadFreguesias(concelho.id)) {
                is AppResult.Success -> _state.update {
                    if (it.selectedConcelho?.id == concelho.id) it.copy(freguesias = result.data) else it
                }
                is AppResult.Error -> _state.update {
                    if (it.selectedConcelho?.id == concelho.id) it.copy(formError = result.message) else it
                }
            }
        }
    }

    /** Marca a freguesia, ou desmarca-a se já estava marcada. */
    fun toggleFreguesia(freguesia: GeoItemDto) {
        _state.update { current ->
            val marked = current.selectedFreguesias.any { it.id == freguesia.id }
            current.copy(
                selectedFreguesias = if (marked) {
                    current.selectedFreguesias.filterNot { it.id == freguesia.id }
                } else {
                    current.selectedFreguesias + freguesia
                },
                formError = null,
            )
        }
    }

    fun selectAllFreguesias() {
        _state.update { it.copy(selectedFreguesias = emptyList(), formError = null) }
    }

    fun saveArea() {
        val current = _state.value
        if (!current.isAuthenticated || current.isSaving || current.saved) return
        val distrito = current.selectedDistrito
        if (distrito == null) {
            _state.update { it.copy(formError = "Escolhe um distrito.") }
            return
        }
        val freguesias = current.selectedFreguesias
        val concelho = current.selectedConcelho
        _state.update { it.copy(isSaving = true, formError = null) }
        scope.launch {
            try {
                if (freguesias.isEmpty()) {
                    val (type, areaId) = if (concelho != null) {
                        AlertAreaRequest.TYPE_CONCELHO to concelho.id
                    } else {
                        AlertAreaRequest.TYPE_DISTRITO to distrito.id
                    }
                    when (val result = followArea(type, areaId)) {
                        is AppResult.Success -> {
                            fetchAreas()
                            _state.update { it.copy(saved = true) }
                        }
                        is AppResult.Error -> _state.update { it.copy(formError = result.message) }
                    }
                    return@launch
                }
                saveFreguesias(freguesias)
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    /**
     * Não há rota para várias freguesias de uma vez: um pedido por freguesia, por ordem.
     * As que falharem ficam marcadas, para o "Guardar" seguinte só repetir essas.
     */
    private suspend fun saveFreguesias(freguesias: List<GeoItemDto>) {
        val failed = mutableListOf<GeoItemDto>()
        var lastError: String? = null
        for (freguesia in freguesias) {
            when (val result = followArea(AlertAreaRequest.TYPE_FREGUESIA, freguesia.id)) {
                is AppResult.Success -> Unit
                is AppResult.Error -> {
                    failed += freguesia
                    lastError = result.message
                }
            }
        }
        if (failed.size < freguesias.size) fetchAreas()
        if (failed.isEmpty()) {
            _state.update { it.copy(saved = true) }
            return
        }
        val message = if (freguesias.size == 1) {
            lastError
        } else {
            "Não foi possível guardar: ${failed.joinToString { it.name }}. $lastError"
        }
        _state.update { it.copy(selectedFreguesias = failed, formError = message) }
    }

    fun removeGroup(group: AlertAreaGroup) = remove(group.removeType, group.removeId)

    fun removeFreguesia(area: AlertAreaDto) = remove(AlertAreaRequest.TYPE_FREGUESIA, area.freguesiaId)

    // Um pedido de cada vez: as recargas não se atropelam e os toques repetidos não duplicam.
    private fun remove(type: String, areaId: String) {
        val current = _state.value
        if (!current.isAuthenticated || current.removing.isNotEmpty()) return
        _state.update { it.copy(removing = setOf(removalKey(type, areaId)), listError = null) }
        scope.launch {
            try {
                when (val result = unfollowArea(type, areaId)) {
                    is AppResult.Success -> fetchAreas()
                    is AppResult.Error -> _state.update { it.copy(listError = result.message) }
                }
            } finally {
                _state.update { it.copy(removing = emptySet()) }
            }
        }
    }

    /** Só o último pedido de áreas escreve no estado: um mais antigo, que chegue depois, é ignorado. */
    private suspend fun fetchAreas() {
        val mine = ++areasRequest
        _state.update { it.copy(isLoading = true) }
        try {
            val result = listAreas()
            if (mine != areasRequest) return
            when (result) {
                is AppResult.Success -> _state.update {
                    it.copy(groups = result.data.toGroups(), listError = null)
                }
                is AppResult.Error -> _state.update { it.copy(listError = result.message) }
            }
        } finally {
            if (mine == areasRequest) _state.update { it.copy(isLoading = false) }
        }
    }

    private fun List<AlertAreaDto>.toGroups(): List<AlertAreaGroup> =
        groupBy { it.concelhoId }.map { (concelhoId, areas) ->
            AlertAreaGroup(
                distritoName = areas.first().distritoName,
                concelhoId = concelhoId,
                concelhoName = areas.first().concelhoName,
                freguesias = areas,
            )
        }
}
