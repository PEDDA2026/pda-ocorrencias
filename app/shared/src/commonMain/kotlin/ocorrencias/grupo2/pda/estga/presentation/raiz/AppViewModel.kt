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
    private val _destino = MutableStateFlow<DestinoApp>(DestinoApp.Login)
    val destino = _destino.asStateFlow()
    private val _erro = MutableStateFlow<String?>(null)
    val erro = _erro.asStateFlow()

    // Cada nova entrada em primeiro plano recebe uma identidade própria.
    private val visibilidade = MutableStateFlow<Any?>(null)

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            sessao.session.collect { atualizarDestino(it) }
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
        if (sessao.read() == null) {
            _erro.value = null
            _destino.value = DestinoApp.Publico
        }
    }

    fun terminarSessao() {
        sessao.clear()
        _destino.value = DestinoApp.Login
        _erro.value = null
    }

    fun limparErro() {
        _erro.value = null
    }

    private fun atualizarDestino(session: Session?) {
        _destino.value = when (session?.user?.role) {
            null -> DestinoApp.Login
            Papeis.CIDADAO -> {
                _erro.value = null
                DestinoApp.Publico
            }
            Papeis.TECNICO -> {
                _erro.value = null
                DestinoApp.Tecnico
            }
            else -> {
                _erro.value = when (session.user.role) {
                    Papeis.GESTOR_ENTIDADE, Papeis.GESTOR_PLATAFORMA -> "Esta conta usa a aplicação desktop."
                    else -> "Papel de utilizador não reconhecido."
                }
                sessao.clear()
                DestinoApp.Login
            }
        }
    }

    private companion object {
        const val INTERVALO_SINCRONIZACAO_MS = 20_000L
    }
}
