package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

enum class ContaPropriaCampo {
    NOME,
    EMAIL,
    PASSWORD_ATUAL,
    NOVA_PASSWORD,
    CONFIRMACAO,
}

data class ContaPropriaEstado(
    val nome: String = "",
    val email: String = "",
    val passwordAtual: String = "",
    val novaPassword: String = "",
    val confirmacao: String = "",
    val aGuardar: Boolean = false,
    val erro: String? = null,
    val sucesso: Boolean = false,
)

class ContaPropriaViewModel(
    private val updateProfile: suspend (name: String, email: String) -> AppResult<AuthUserResponse>,
    private val changePassword: suspend (currentPassword: String, newPassword: String) -> AppResult<Unit>,
    initialName: String = "",
    initialEmail: String = "",
    private val onProfileUpdated: (AuthUserResponse) -> Unit = {},
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        api: AuthApi,
        sessionStore: SessionStore? = null,
        initialName: String = sessionStore?.read()?.user?.name.orEmpty(),
        initialEmail: String = sessionStore?.read()?.user?.email.orEmpty(),
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        updateProfile = api::updateProfile,
        changePassword = api::changePassword,
        initialName = initialName,
        initialEmail = initialEmail,
        onProfileUpdated = { updatedUser ->
            sessionStore?.read()?.let { current ->
                sessionStore.save(current.copy(user = updatedUser))
            }
        },
        dispatcher = dispatcher,
    )

    private var savedName: String = initialName
    private var savedEmail: String = initialEmail

    private val _estado = MutableStateFlow(
        ContaPropriaEstado(
            nome = initialName,
            email = initialEmail,
        )
    )
    val estado: StateFlow<ContaPropriaEstado> = _estado.asStateFlow()

    fun alterar(campo: ContaPropriaCampo, valor: String) {
        _estado.update { current ->
            val updated = when (campo) {
                ContaPropriaCampo.NOME -> current.copy(nome = valor)
                ContaPropriaCampo.EMAIL -> current.copy(email = valor)
                ContaPropriaCampo.PASSWORD_ATUAL -> current.copy(passwordAtual = valor)
                ContaPropriaCampo.NOVA_PASSWORD -> current.copy(novaPassword = valor)
                ContaPropriaCampo.CONFIRMACAO -> current.copy(confirmacao = valor)
            }
            updated.copy(erro = null, sucesso = false)
        }
    }

    fun cancelar() {
        if (_estado.value.aGuardar) return
        _estado.value = ContaPropriaEstado(
            nome = savedName,
            email = savedEmail,
        )
    }

    fun aplicar() {
        val current = _estado.value
        if (current.aGuardar) return

        val nome = current.nome.trim()
        val email = current.email.trim()
        val wantsPasswordChange =
            current.passwordAtual.isNotEmpty() ||
                current.novaPassword.isNotEmpty() ||
                current.confirmacao.isNotEmpty()

        val validationError = validate(
            nome = nome,
            email = email,
            wantsPasswordChange = wantsPasswordChange,
            passwordAtual = current.passwordAtual,
            novaPassword = current.novaPassword,
            confirmacao = current.confirmacao,
        )
        if (validationError != null) {
            _estado.update { it.copy(erro = validationError, sucesso = false) }
            return
        }

        _estado.update { it.copy(aGuardar = true, erro = null, sucesso = false) }
        scope.launch {
            try {
                when (val profileResult = updateProfile(nome, email)) {
                    is AppResult.Success -> {
                        val updated = profileResult.data
                        savedName = updated.name
                        savedEmail = updated.email
                        onProfileUpdated(updated)
                        _estado.update {
                            it.copy(
                                nome = updated.name,
                                email = updated.email,
                            )
                        }
                    }
                    is AppResult.NoConnection -> {
                        _estado.update { it.copy(erro = "Sem ligação ao servidor.", sucesso = false) }
                        return@launch
                    }
                    is AppResult.Error -> {
                        _estado.update { it.copy(erro = profileResult.message, sucesso = false) }
                        return@launch
                    }
                }

                if (wantsPasswordChange) {
                    when (val passwordResult = changePassword(current.passwordAtual, current.novaPassword)) {
                        is AppResult.Success -> {
                            _estado.update {
                                it.copy(
                                    passwordAtual = "",
                                    novaPassword = "",
                                    confirmacao = "",
                                    erro = null,
                                    sucesso = true,
                                )
                            }
                        }
                        is AppResult.NoConnection -> {
                            _estado.update { it.copy(erro = "Sem ligação ao servidor.", sucesso = false) }
                        }
                        is AppResult.Error -> {
                            _estado.update { it.copy(erro = passwordResult.message, sucesso = false) }
                        }
                    }
                } else {
                    _estado.update { it.copy(erro = null, sucesso = true) }
                }
            } finally {
                _estado.update { it.copy(aGuardar = false) }
            }
        }
    }

    private fun validate(
        nome: String,
        email: String,
        wantsPasswordChange: Boolean,
        passwordAtual: String,
        novaPassword: String,
        confirmacao: String,
    ): String? {
        AccountValidation.validateProfile(nome, email)?.let { return it }
        if (wantsPasswordChange) {
            return AccountValidation.validatePasswordChange(
                currentPassword = passwordAtual,
                newPassword = novaPassword,
                confirmPassword = confirmacao,
            )
        }
        return null
    }
}
