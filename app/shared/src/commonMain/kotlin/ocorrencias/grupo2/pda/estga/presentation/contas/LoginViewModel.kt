package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class LoginEstado(
    val email: String = "",
    val password: String = "",
    val aEnviar: Boolean = false,
    val erro: String? = null,
) {
    val podeEntrar: Boolean
        get() = email.isNotBlank() && password.isNotBlank() && !aEnviar
}

class LoginViewModel(
    private val entrar: suspend (email: String, password: String) -> AppResult<Session>,
    private val aoEntrar: suspend (Session) -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    private val _estado = MutableStateFlow(LoginEstado())
    val estado = _estado.asStateFlow()

    fun alterarEmail(valor: String) {
        _estado.update { it.copy(email = valor, erro = null) }
    }

    fun alterarPassword(valor: String) {
        _estado.update { it.copy(password = valor, erro = null) }
    }

    fun entrar() {
        val atual = _estado.value
        if (atual.aEnviar) return
        if (!atual.podeEntrar) {
            _estado.update { it.copy(erro = "Introduz o email e a palavra-passe.") }
            return
        }

        _estado.update { it.copy(aEnviar = true, erro = null) }
        scope.launch {
            try {
                val erro = when (val resultado = entrar(atual.email.trim(), atual.password)) {
                    is AppResult.Success -> concluirLogin(resultado.data)
                    is AppResult.NoConnection -> "Sem ligação ao servidor"
                    is AppResult.Error -> resultado.message
                }
                _estado.update {
                    it.copy(erro = erro, password = if (erro == null) "" else it.password)
                }
            } finally {
                _estado.update { it.copy(aEnviar = false) }
            }
        }
    }

    private suspend fun concluirLogin(sessao: Session): String? = try {
        aoEntrar(sessao)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalArgumentException) {
        "O servidor devolveu uma sessão inválida."
    } catch (_: IllegalStateException) {
        "Não foi possível guardar a sessão neste dispositivo."
    }
}
