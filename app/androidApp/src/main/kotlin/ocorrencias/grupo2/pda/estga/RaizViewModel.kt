package ocorrencias.grupo2.pda.estga

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.offline.PendingSubmission
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.IncidentDetailViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.MyIncidentsViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.TechnicianIncidentViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.AppViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentEdit
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentViewModel
import ocorrencias.grupo2.pda.estga.technician.TechResponseViewModel
import ocorrencias.grupo2.pda.estga.users.UserRoles
import java.io.IOException

/** Recursos da app que sobrevivem à recriação da Activity, incluindo a rotação. */
class RaizViewModel(application: Application) : AndroidViewModel(application) {
    init {
        // Mantém a configuração usada pelos componentes ainda não migrados para injeção.
        configureAndroidServerBaseUrl(BuildConfig.SERVIDOR_URL)
    }

    private val pda = application as PdaApplication
    private val locationTracker = LocationTracker(pda)
    val app = AppViewModel(
        pda.apis,
        pda.sessao,
        sincronizar = { sessao -> pda.filaOffline.synchronize(sessao.user.id) },
    )
    private var tarefaSair: Job? = null
    private val _erroAoSair = MutableStateFlow(false)
    internal val erroAoSair = _erroAoSair.asStateFlow()
    internal val modelosDeEcra = ModelosDeEcra()
    private val _ocorrenciaPendente = MutableStateFlow<Int?>(null)
    internal val ocorrenciaPendente = _ocorrenciaPendente.asStateFlow()

    init {
        viewModelScope.launch { pda.registoDispositivo.observeSession() }
        if (BuildConfig.DEBUG) Log.d(TAG, "Raiz Android criada")
    }

    internal fun criarFeedViewModel() = FeedViewModel(
        api = pda.apis.incidents,
        listCategories = pda.categorias::load,
        lastKnownLocation = locationTracker::lastKnownLocation,
        pendingCount = pda.filaOffline.pendingCount,
    )

    // O mapa só mostra as páginas carregadas: com o máximo por página e as abertas primeiro, chega.
    internal fun criarTechnicianTasksViewModel() = FeedViewModel(
        listIncidents = pda.apis.incidents::getTechnicianTasks,
        listCategories = pda.categorias::load,
        lastKnownLocation = locationTracker::lastKnownLocation,
        pendingCount = pda.filaOffline.pendingCount,
        pageSize = IncidentFilter.MAX_PAGE_SIZE,
    )

    internal fun criarTechnicianIncidentViewModel(incidentId: Int?, onIncidentChanged: () -> Unit) =
        TechnicianIncidentViewModel(
            incidentId = incidentId,
            getIncident = pda.apis.incidents::getIncident,
            transitionIncident = pda.apis.entity::transitionIncident,
            currentUserId = { pda.sessao.session.value?.user?.id },
            pendingCount = pda.filaOffline.pendingCount,
            onIncidentChanged = onIncidentChanged,
        )

    internal fun criarTechResponseViewModel(incidentId: Int) = TechResponseViewModel(
        sendResponse = { pedido, fotos -> pda.apis.incidents.createResponse(incidentId, pedido, fotos) },
        saveForLater = { pedido, fotos ->
            guardarParaDepois(UserRoles.TECHNICIAN, PendingSubmission.Response(incidentId, pedido), fotos)
        },
    )

    internal fun criarMyIncidentsViewModel() = MyIncidentsViewModel(api = pda.apis.incidents)

    internal fun criarEditIncidentViewModel(incidentId: Int, onIncidentChanged: () -> Unit) =
        criarReportIncidentViewModel(
            IncidentEdit(
                loadIncident = { pda.apis.incidents.getIncident(incidentId) },
                updateIncident = { pda.apis.incidents.updateIncident(incidentId, it) },
                onIncidentChanged = onIncidentChanged,
            ),
        )

    internal fun criarReportIncidentViewModel(edit: IncidentEdit? = null) = ReportIncidentViewModel(
        listCategories = pda.categorias::load,
        currentLocation = { locationTracker.currentLocation(requirePrecise = true) },
        createIncident = pda.apis.incidents::createIncident,
        saveForLater = { pedido, fotos ->
            guardarParaDepois(UserRoles.CITIZEN, PendingSubmission.Incident(pedido), fotos)
        },
        edit = edit,
    )

    internal fun criarIncidentDetailViewModel(incidentId: Int?) = IncidentDetailViewModel(
        incidentId = incidentId,
        incidentsApi = pda.apis.incidents,
        session = { pda.sessao.session.value },
        currentLocationResult = { locationTracker.currentLocation(requirePrecise = true) },
        lastKnownLocationResult = locationTracker::lastKnownLocation,
    )

    private suspend fun guardarParaDepois(papel: String, envio: PendingSubmission, fotos: List<LocalPhoto>): Boolean {
        // Só guarda para o [papel] que o servidor aceita neste envio: o de qualquer outra conta seria recusado.
        val utilizador = pda.sessao.read()?.user?.takeIf { it.role == papel } ?: return false
        return try {
            pda.filaOffline.add(utilizador.id, envio, fotos)
            true
        } catch (erro: IOException) {
            Log.w(TAG, "Envio não guardado na fila", erro)
            false
        }
    }

    internal fun abrirOcorrencia(id: Int) {
        _ocorrenciaPendente.value = id
    }

    internal fun consumirOcorrencia(id: Int) {
        _ocorrenciaPendente.update { if (it == id) null else it }
    }

    internal fun terminarSessao() {
        _ocorrenciaPendente.value = null
        if (tarefaSair?.isActive == true) return
        tarefaSair = viewModelScope.launch {
            try {
                if (pda.sessao.read() == null) {
                    withContext(Dispatchers.IO) { app.terminarSessao() }
                } else {
                    pda.registoDispositivo.signOut()
                }
            } catch (_: IllegalStateException) {
                _erroAoSair.value = true
            }
        }
    }

    internal fun fecharErroAoSair() {
        _erroAoSair.value = false
    }

    override fun onCleared() {
        try {
            modelosDeEcra.limpar()
            app.limpar()
        } finally {
            if (BuildConfig.DEBUG) Log.d(TAG, "Raiz Android libertada")
            super.onCleared()
        }
    }

    private companion object {
        const val TAG = "RaizViewModel"
    }
}
