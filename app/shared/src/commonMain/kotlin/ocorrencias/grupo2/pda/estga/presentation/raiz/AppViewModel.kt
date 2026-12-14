package ocorrencias.grupo2.pda.estga.presentation.raiz

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

/**
 * Raiz de apresentação Android. Recebe as APIs e a sessão do proprietário Android.
 * A operação periódica é opcional até estar disponível a sincronização.
 */
class AppViewModel(
    val apis: Apis,
    private val sessao: SessionStore,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    sincronizar: (suspend (Session) -> Unit)? = null,
) : ViewModelBase(dispatcher) {
    private val _destino = MutableStateFlow(destinoPara(sessao.read()))
    val destino = _destino.asStateFlow()

    // Cada nova entrada em primeiro plano recebe uma identidade própria.
    private val visibilidade = MutableStateFlow<Any?>(null)

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            sessao.session.collect { _destino.value = destinoPara(it) }
        }
        sincronizar?.let { operacao ->
            scope.launch {
                combine(visibilidade, sessao.session, ::Pair).collectLatest { (visivel, sessaoAtual) ->
                    if (visivel == null || sessaoAtual == null) return@collectLatest
                    val papel = sessaoAtual.user.role
                    if (papel != Papeis.CIDADAO && papel != Papeis.TECNICO) return@collectLatest

                    while (true) {
                        operacao(sessaoAtual)
                        delay(INTERVALO_SINCRONIZACAO_MS)
                    }
                }
            }
        }
    }

    fun retomar() {
        visibilidade.update { it ?: Any() }
    }

    fun pausar() {
        visibilidade.value = null
    }

    /** A área pública também pode ser consultada sem autenticação. */
    fun continuarComoVisitante() {
        if (sessao.read() == null) _destino.value = DestinoApp.Publico
    }

    fun terminarSessao() {
        sessao.clear()
        _destino.value = DestinoApp.Login
    }

    private fun destinoPara(session: Session?): DestinoApp = when (session?.user?.role) {
        null -> DestinoApp.Login
        Papeis.CIDADAO -> DestinoApp.Publico
        Papeis.TECNICO -> DestinoApp.Tecnico
        Papeis.GESTOR_ENTIDADE, Papeis.GESTOR_PLATAFORMA -> DestinoApp.SoDesktop
        else -> DestinoApp.Login
    }

    private companion object {
        const val INTERVALO_SINCRONIZACAO_MS = 20_000L
    }
}
