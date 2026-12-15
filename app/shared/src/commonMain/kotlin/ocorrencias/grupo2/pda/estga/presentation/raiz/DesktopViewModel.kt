package ocorrencias.grupo2.pda.estga.presentation.raiz

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

/** Só as contas de gestão podem manter uma sessão no desktop. */
class DesktopViewModel(
    val apis: Apis,
    private val sessao: SessionStore,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    private val _destino = MutableStateFlow<DestinoDesktop>(DestinoDesktop.Login)
    val destino = _destino.asStateFlow()
    private val _erro = MutableStateFlow<String?>(null)
    val erro = _erro.asStateFlow()

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            sessao.session.collect { atualizarDestino(it) }
        }
    }

    fun terminarSessao() {
        sessao.clear()
        _destino.value = DestinoDesktop.Login
        _erro.value = null
    }

    fun limparErro() {
        _erro.value = null
    }

    private fun atualizarDestino(session: Session?) {
        _destino.value = when (session?.user?.role) {
            null -> DestinoDesktop.Login
            Papeis.GESTOR_ENTIDADE -> {
                _erro.value = null
                DestinoDesktop.Entidade
            }
            Papeis.GESTOR_PLATAFORMA -> {
                _erro.value = null
                DestinoDesktop.Gestor
            }
            else -> {
                _erro.value = when (session.user.role) {
                    Papeis.CIDADAO, Papeis.TECNICO -> "Esta conta usa a app Android"
                    else -> "Papel de utilizador não reconhecido."
                }
                sessao.clear()
                DestinoDesktop.Login
            }
        }
    }
}
