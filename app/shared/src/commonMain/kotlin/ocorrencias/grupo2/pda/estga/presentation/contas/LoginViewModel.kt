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

data class LoginState(
    val email: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
) {
    val canSubmit: Boolean
        get() = email.isNotBlank() && password.isNotBlank() && !isSubmitting
}

class LoginViewModel(
    private val signIn: suspend (email: String, password: String) -> AppResult<Session>,
    private val onLoginSuccess: suspend (Session) -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()

    fun onEmailChanged(value: String) {
        _state.update { it.copy(email = value, error = null) }
    }

    fun onPasswordChanged(value: String) {
        _state.update { it.copy(password = value, error = null) }
    }

    fun submitLogin() {
        val current = _state.value
        if (current.isSubmitting) return
        if (!current.canSubmit) {
            _state.update { it.copy(error = "Introduz o email e a palavra-passe.") }
            return
        }

        _state.update { it.copy(isSubmitting = true, error = null) }
        scope.launch {
            try {
                val error = when (val result = signIn(current.email.trim(), current.password)) {
                    is AppResult.Success -> handleLoginSuccess(result.data)
                    is AppResult.NoConnection -> "Sem ligação ao servidor"
                    is AppResult.Error -> result.message
                }
                _state.update {
                    it.copy(error = error, password = if (error == null) "" else it.password)
                }
            } finally {
                _state.update { it.copy(isSubmitting = false) }
            }
        }
    }

    private suspend fun handleLoginSuccess(session: Session): String? = try {
        onLoginSuccess(session)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalArgumentException) {
        "O servidor devolveu uma sessão inválida."
    } catch (_: IllegalStateException) {
        "Não foi possível guardar a sessão neste dispositivo."
    }
}
