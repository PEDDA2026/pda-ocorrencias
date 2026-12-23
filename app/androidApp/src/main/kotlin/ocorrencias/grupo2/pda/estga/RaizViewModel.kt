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
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.offline.PendingSubmission
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.IncidentDetailViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.MyIncidentsViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.AppViewModel
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentViewModel
import ocorrencias.grupo2.pda.estga.users.UserRoles
import java.io.IOException

/** Recursos da app que sobrevivem à recriação da Activity, incluindo a rotação. */
class RaizViewModel(application: Application) : AndroidViewModel(application) {
    init {
        // Mantém a configuração usada pelos componentes ainda não migrados para injeção.
        configureAndroidServerBaseUrl(BuildConfig.SERVIDOR_URL)
    }

    private val pda = application as PdaApplication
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
        currentLocation = {
            LocationTracker(pda).currentLocation()?.let { Coordinate(it.latitude, it.longitude) }
        },
        pendingCount = pda.filaOffline.pendingCount,
    )

    internal fun criarMyIncidentsViewModel() = MyIncidentsViewModel(api = pda.apis.incidents)

    internal fun criarReportIncidentViewModel() = ReportIncidentViewModel(
        listCategories = pda.categorias::load,
        currentLocation = LocationTracker(pda)::currentLocation,
        createIncident = pda.apis.incidents::createIncident,
        saveForLater = ::guardarParaDepois,
    )

    internal fun criarIncidentDetailViewModel(
        incidentId: Int?,
        onEdit: (Int) -> Unit = {},
    ) = IncidentDetailViewModel(
        incidentId = incidentId,
        incidentsApi = pda.apis.incidents,
        session = { pda.sessao.session.value },
        currentLocation = {
            LocationTracker(pda).currentLocation()?.let { Coordinate(it.latitude, it.longitude) }
        },
        onEdit = onEdit,
    )

    private suspend fun guardarParaDepois(pedido: CreateIncidentRequest, fotos: List<LocalPhoto>): Boolean {
        // Só os cidadãos podem criar ocorrências: o servidor recusaria o envio de qualquer outra conta.
        val utilizador = pda.sessao.read()?.user?.takeIf { it.role == UserRoles.CITIZEN } ?: return false
        return try {
            pda.filaOffline.add(utilizador.id, PendingSubmission.Incident(pedido), fotos)
            true
        } catch (erro: IOException) {
            Log.w(TAG, "Ocorrência não guardada na fila", erro)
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
