package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class ProfileState(
    val isAuthenticated: Boolean = false,
    val savedName: String = "",
    val savedEmail: String = "",
    val name: String = "",
    val email: String = "",
    val isSavingProfile: Boolean = false,
    val profileError: String? = null,
    val profileSuccess: String? = null,
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isChangingPassword: Boolean = false,
    val passwordError: String? = null,
    val passwordChanged: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val deleteError: String? = null,
) {
    val hasProfileChanges: Boolean
        get() = name.trim() != savedName || email.trim() != savedEmail
}

class ProfileViewModel(
    private val updateProfile: suspend (name: String, email: String) -> AppResult<AuthUserResponse>,
    private val changePasswordRequest: suspend (currentPassword: String, newPassword: String) -> AppResult<Unit>,
    private val deleteAccountRequest: suspend () -> AppResult<Unit>,
    initialUser: AuthUserResponse? = null,
    private val onProfileUpdated: suspend (AuthUserResponse) -> Unit = {},
    private val onAccountDeleted: suspend () -> Unit = {},
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        api: AuthApi,
        sessionStore: SessionStore,
        onAccountDeleted: suspend () -> Unit = {
            withContext(Dispatchers.IO) { sessionStore.clear() }
        },
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        updateProfile = api::updateProfile,
        changePasswordRequest = api::changePassword,
        deleteAccountRequest = api::deleteAccount,
        initialUser = sessionStore.read()?.user,
        onProfileUpdated = { updatedUser ->
            withContext(ioDispatcher) {
                sessionStore.read()?.let { current ->
                    sessionStore.save(current.copy(user = updatedUser))
                }
            }
        },
        onAccountDeleted = onAccountDeleted,
        dispatcher = dispatcher,
    )

    private val _state = MutableStateFlow(
        ProfileState(
            isAuthenticated = initialUser != null,
            savedName = initialUser?.name.orEmpty(),
            savedEmail = initialUser?.email.orEmpty(),
            name = initialUser?.name.orEmpty(),
            email = initialUser?.email.orEmpty(),
        )
    )
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    fun onNameChanged(value: String) {
        _state.update { it.copy(name = value, profileError = null, profileSuccess = null) }
    }

    fun onEmailChanged(value: String) {
        _state.update { it.copy(email = value, profileError = null, profileSuccess = null) }
    }

    fun cancelProfileEdit() {
        if (_state.value.isSavingProfile) return
        _state.update {
            it.copy(
                name = it.savedName,
                email = it.savedEmail,
                profileError = null,
                profileSuccess = null,
            )
        }
    }

    fun saveProfile() {
        val current = _state.value
        if (!current.isAuthenticated || current.isSavingProfile) return

        val trimmedName = current.name.trim()
        val trimmedEmail = current.email.trim()
        val validationError = AccountValidation.validateProfile(trimmedName, trimmedEmail)
        if (validationError != null) {
            _state.update { it.copy(profileError = validationError, profileSuccess = null) }
            return
        }

        _state.update { it.copy(isSavingProfile = true, profileError = null, profileSuccess = null) }
        scope.launch {
            try {
                when (val result = updateProfile(trimmedName, trimmedEmail)) {
                    is AppResult.Success -> {
                        val updated = result.data
                        val persistError = persistProfileUpdate(updated)
                        _state.update {
                            it.copy(
                                savedName = updated.name,
                                savedEmail = updated.email,
                                name = updated.name,
                                email = updated.email,
                                profileError = persistError,
                                profileSuccess = if (persistError == null) {
                                    "Alterações guardadas com sucesso."
                                } else {
                                    null
                                },
                            )
                        }
                    }
                    is AppResult.NoConnection -> {
                        _state.update {
                            it.copy(profileError = "Sem ligação ao servidor.", profileSuccess = null)
                        }
                    }
                    is AppResult.Error -> {
                        _state.update {
                            it.copy(profileError = result.message, profileSuccess = null)
                        }
                    }
                }
            } finally {
                _state.update { it.copy(isSavingProfile = false) }
            }
        }
    }

    fun onCurrentPasswordChanged(value: String) {
        _state.update { it.copy(currentPassword = value, passwordError = null, passwordChanged = false) }
    }

    fun onNewPasswordChanged(value: String) {
        _state.update { it.copy(newPassword = value, passwordError = null, passwordChanged = false) }
    }

    fun onConfirmPasswordChanged(value: String) {
        _state.update { it.copy(confirmPassword = value, passwordError = null, passwordChanged = false) }
    }

    fun resetPasswordForm() {
        if (_state.value.isChangingPassword) return
        _state.update {
            it.copy(
                currentPassword = "",
                newPassword = "",
                confirmPassword = "",
                passwordError = null,
                passwordChanged = false,
            )
        }
    }

    fun consumePasswordChanged() {
        _state.update { it.copy(passwordChanged = false) }
    }

    fun changePassword() {
        val current = _state.value
        if (!current.isAuthenticated || current.isChangingPassword) return

        val validationError = AccountValidation.validatePasswordChange(
            currentPassword = current.currentPassword,
            newPassword = current.newPassword,
            confirmPassword = current.confirmPassword,
        )
        if (validationError != null) {
            _state.update { it.copy(passwordError = validationError, passwordChanged = false) }
            return
        }

        _state.update { it.copy(isChangingPassword = true, passwordError = null, passwordChanged = false) }
        scope.launch {
            try {
                when (val result = changePasswordRequest(current.currentPassword, current.newPassword)) {
                    is AppResult.Success -> {
                        _state.update {
                            it.copy(
                                currentPassword = "",
                                newPassword = "",
                                confirmPassword = "",
                                passwordError = null,
                                passwordChanged = true,
                                profileError = null,
                                profileSuccess = "Password alterada com sucesso.",
                            )
                        }
                    }
                    is AppResult.NoConnection -> {
                        _state.update {
                            it.copy(passwordError = "Sem ligação ao servidor.", passwordChanged = false)
                        }
                    }
                    is AppResult.Error -> {
                        _state.update {
                            it.copy(passwordError = result.message, passwordChanged = false)
                        }
                    }
                }
            } finally {
                _state.update { it.copy(isChangingPassword = false) }
            }
        }
    }

    fun clearDeleteError() {
        if (_state.value.isDeletingAccount) return
        _state.update { it.copy(deleteError = null) }
    }

    fun deleteAccount() {
        val current = _state.value
        if (!current.isAuthenticated || current.isDeletingAccount) return

        _state.update { it.copy(isDeletingAccount = true, deleteError = null) }
        scope.launch {
            try {
                when (val result = deleteAccountRequest()) {
                    is AppResult.Success -> {
                        val clearError = finishAccountDeletion()
                        if (clearError != null) {
                            _state.update { it.copy(deleteError = clearError) }
                        }
                    }
                    is AppResult.NoConnection -> {
                        _state.update { it.copy(deleteError = "Sem ligação ao servidor.") }
                    }
                    is AppResult.Error -> {
                        _state.update { it.copy(deleteError = result.message) }
                    }
                }
            } finally {
                _state.update { it.copy(isDeletingAccount = false) }
            }
        }
    }

    private suspend fun persistProfileUpdate(user: AuthUserResponse): String? = try {
        onProfileUpdated(user)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalStateException) {
        "Alterações guardadas no servidor, mas não foi possível atualizar a sessão local."
    }

    private suspend fun finishAccountDeletion(): String? = try {
        onAccountDeleted()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalStateException) {
        "Conta apagada, mas não foi possível limpar a sessão deste dispositivo."
    }
}
