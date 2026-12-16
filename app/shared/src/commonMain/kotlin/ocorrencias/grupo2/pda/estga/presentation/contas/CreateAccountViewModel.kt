package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.toSessionResult
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

enum class CreateAccountField {
    NAME,
    EMAIL,
    PASSWORD,
    CONFIRM_PASSWORD,
}

data class CreateAccountState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val fieldErrors: Map<CreateAccountField, String> = emptyMap(),
    val isSubmitting: Boolean = false,
    val generalError: String? = null,
)

class CreateAccountViewModel(
    private val register: suspend (name: String, email: String, password: String) -> AppResult<Session>,
    private val onAccountCreated: suspend (Session) -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        api: AuthApi,
        onAccountCreated: suspend (Session) -> Unit,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        register = { name, email, password -> api.register(name, email, password).toSessionResult() },
        onAccountCreated = onAccountCreated,
        dispatcher = dispatcher,
    )

    private val _state = MutableStateFlow(CreateAccountState())
    val state: StateFlow<CreateAccountState> = _state.asStateFlow()

    fun updateField(field: CreateAccountField, value: String) {
        _state.update { current ->
            val updatedErrors = current.fieldErrors.toMutableMap().apply {
                remove(field)
                if (field == CreateAccountField.PASSWORD) {
                    remove(CreateAccountField.CONFIRM_PASSWORD)
                }
            }
            val updated = when (field) {
                CreateAccountField.NAME -> current.copy(name = value)
                CreateAccountField.EMAIL -> current.copy(email = value)
                CreateAccountField.PASSWORD -> current.copy(password = value)
                CreateAccountField.CONFIRM_PASSWORD -> current.copy(confirmPassword = value)
            }
            updated.copy(fieldErrors = updatedErrors, generalError = null)
        }
    }

    fun createAccount() {
        val current = _state.value
        if (current.isSubmitting) return

        val trimmedName = current.name.trim()
        val trimmedEmail = current.email.trim()
        val errors = validate(
            name = trimmedName,
            email = trimmedEmail,
            password = current.password,
            confirmPassword = current.confirmPassword,
        )
        if (errors.isNotEmpty()) {
            _state.update { it.copy(fieldErrors = errors, generalError = null) }
            return
        }

        _state.update { it.copy(isSubmitting = true, fieldErrors = emptyMap(), generalError = null) }
        scope.launch {
            try {
                val error = when (val result = register(trimmedName, trimmedEmail, current.password)) {
                    is AppResult.Success -> handleAccountCreated(result.data)
                    is AppResult.NoConnection -> "Sem ligação ao servidor."
                    is AppResult.Error -> result.message
                }
                _state.update {
                    if (error == null) {
                        it.copy(password = "", confirmPassword = "", generalError = null)
                    } else {
                        it.copy(generalError = error)
                    }
                }
            } finally {
                _state.update { it.copy(isSubmitting = false) }
            }
        }
    }

    private suspend fun handleAccountCreated(session: Session): String? = try {
        onAccountCreated(session)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalArgumentException) {
        "O servidor devolveu uma sessão inválida."
    } catch (_: IllegalStateException) {
        "Não foi possível guardar a sessão neste dispositivo."
    }

    private fun validate(
        name: String,
        email: String,
        password: String,
        confirmPassword: String,
    ): Map<CreateAccountField, String> = buildMap {
        AccountValidation.validateName(name)?.let { put(CreateAccountField.NAME, it) }
        AccountValidation.validateEmail(email)?.let { put(CreateAccountField.EMAIL, it) }
        AccountValidation.validateNewPassword(password)?.let { put(CreateAccountField.PASSWORD, it) }
        AccountValidation.validatePasswordConfirmation(password, confirmPassword)?.let {
            put(CreateAccountField.CONFIRM_PASSWORD, it)
        }
    }
}
