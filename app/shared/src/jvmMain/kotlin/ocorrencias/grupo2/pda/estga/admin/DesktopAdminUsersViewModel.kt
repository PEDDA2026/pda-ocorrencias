package ocorrencias.grupo2.pda.estga.admin

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AdminApi
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.UpdateCitizenRequest
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.users.UserRoles

sealed class AdminUsersRightPanelState {
    data object Create : AdminUsersRightPanelState()
    data class Edit(val user: ManagedUserDto) : AdminUsersRightPanelState()
    data class Incidents(
        val user: ManagedUserDto,
        val incidents: List<IncidentSummaryDto> = emptyList(),
        val isLoading: Boolean = false,
        val errorMessage: String? = null,
    ) : AdminUsersRightPanelState()
}

data class AdminUsersState(
    val searchQuery: String = "",
    val users: List<ManagedUserDto> = emptyList(),
    val rightPanelState: AdminUsersRightPanelState = AdminUsersRightPanelState.Create,
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopAdminUsersViewModel(
    private val listUsers: suspend (q: String?) -> AppResult<Page<ManagedUserDto>>,
    private val listUserIncidents: suspend (Int) -> AppResult<Page<IncidentSummaryDto>>,
    private val createCitizen: suspend (CreateAccountRequest) -> AppResult<AuthUserResponse>,
    private val updateCitizen: suspend (Int, UpdateCitizenRequest) -> AppResult<AuthUserResponse>,
    private val setUserBlocked: suspend (Int, Boolean) -> AppResult<Unit>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        adminApi: AdminApi = AdminApi(),
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listUsers = { q -> adminApi.listUsers(q = q) },
        listUserIncidents = { userId -> adminApi.listUserIncidents(userId) },
        createCitizen = adminApi::createCitizen,
        updateCitizen = adminApi::updateCitizen,
        setUserBlocked = adminApi::setUserBlocked,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private var incidentsJob: Job? = null
    private val _uiState = MutableStateFlow(AdminUsersState())
    val uiState: StateFlow<AdminUsersState> = _uiState.asStateFlow()

    init {
        loadUsers()
    }

    fun loadUsers() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val query = _uiState.value.searchQuery.takeIf { it.isNotBlank() }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listUsers(query)) {
                is AppResult.Success -> {
                    val users = result.data.items
                    _uiState.update { current ->
                        val updatedPanel = when (val panel = current.rightPanelState) {
                            is AdminUsersRightPanelState.Edit -> {
                                users.firstOrNull { it.id == panel.user.id }
                                    ?.let { AdminUsersRightPanelState.Edit(it) }
                                    ?: AdminUsersRightPanelState.Create
                            }
                            is AdminUsersRightPanelState.Incidents -> {
                                users.firstOrNull { it.id == panel.user.id }
                                    ?.let { panel.copy(user = it) }
                                    ?: AdminUsersRightPanelState.Create
                            }
                            AdminUsersRightPanelState.Create -> AdminUsersRightPanelState.Create
                        }
                        current.copy(
                            users = users,
                            rightPanelState = updatedPanel,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, actionMessage = null) }
        loadUsers()
    }

    fun onUserSelected(user: ManagedUserDto) {
        _uiState.update {
            it.copy(
                rightPanelState = AdminUsersRightPanelState.Edit(user),
                formName = user.name,
                formEmail = user.email,
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun onShowUserIncidents(user: ManagedUserDto) {
        incidentsJob?.cancel()
        _uiState.update {
            it.copy(
                rightPanelState = AdminUsersRightPanelState.Incidents(user = user, isLoading = true),
                errorMessage = null,
                actionMessage = null,
            )
        }
        incidentsJob = scope.launch {
            when (val result = listUserIncidents(user.id)) {
                is AppResult.Success -> {
                    _uiState.update { current ->
                        val panel = current.rightPanelState as? AdminUsersRightPanelState.Incidents
                        if (panel != null && panel.user.id == user.id) {
                            current.copy(
                                rightPanelState = panel.copy(
                                    incidents = result.data.items,
                                    isLoading = false,
                                    errorMessage = null,
                                ),
                            )
                        } else {
                            current
                        }
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { current ->
                        val panel = current.rightPanelState as? AdminUsersRightPanelState.Incidents
                        if (panel != null && panel.user.id == user.id) {
                            current.copy(
                                rightPanelState = panel.copy(
                                    isLoading = false,
                                    errorMessage = result.message,
                                ),
                            )
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = AdminUsersRightPanelState.Create,
                formName = "",
                formEmail = "",
                formPassword = "",
                formConfirmPassword = "",
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName, errorMessage = null, actionMessage = null) }
    }

    fun onFormEmailChanged(newEmail: String) {
        _uiState.update { it.copy(formEmail = newEmail, errorMessage = null, actionMessage = null) }
    }

    fun onFormPasswordChanged(newPassword: String) {
        _uiState.update { it.copy(formPassword = newPassword, errorMessage = null, actionMessage = null) }
    }

    fun onFormConfirmPasswordChanged(newConfirmPassword: String) {
        _uiState.update { it.copy(formConfirmPassword = newConfirmPassword, errorMessage = null, actionMessage = null) }
    }

    fun submitCreateCitizen() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val name = state.formName.trim()
        val email = state.formEmail.trim()
        val password = state.formPassword
        val confirm = state.formConfirmPassword
        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Preenche nome, email e password.") }
            return
        }
        if (password != confirm) {
            _uiState.update { it.copy(errorMessage = "As passwords não coincidem.") }
            return
        }

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val request = CreateAccountRequest(
                name = name,
                email = email,
                password = password,
                confirmPassword = confirm,
            )
            when (val result = createCitizen(request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formName = "",
                            formEmail = "",
                            formPassword = "",
                            formConfirmPassword = "",
                            actionMessage = "Conta de cidadão criada com sucesso.",
                            errorMessage = null,
                        )
                    }
                    loadUsers()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun submitEditCitizen() {
        val state = _uiState.value
        val editing = (state.rightPanelState as? AdminUsersRightPanelState.Edit)?.user ?: return
        if (state.isSubmitting) return
        if (UserRoles.normalize(editing.role) != UserRoles.CITIZEN) {
            _uiState.update {
                it.copy(errorMessage = "Apenas contas de cidadão podem ser editadas aqui. Usa Entidades → Equipa para gestores e técnicos.")
            }
            return
        }

        val name = state.formName.trim()
        val email = state.formEmail.trim()
        val newPassword = state.formPassword.takeIf { it.isNotBlank() }
        val confirmPassword = state.formConfirmPassword.takeIf { it.isNotBlank() }
        if (name.isBlank() || email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Preenche nome e email.") }
            return
        }
        if (newPassword != null && newPassword != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "As passwords não coincidem.") }
            return
        }

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val request = UpdateCitizenRequest(
                name = name,
                email = email,
                password = newPassword,
                confirmPassword = if (newPassword != null) confirmPassword else null,
            )
            when (val result = updateCitizen(editing.id, request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formPassword = "",
                            formConfirmPassword = "",
                            actionMessage = "Conta atualizada com sucesso.",
                            errorMessage = null,
                        )
                    }
                    loadUsers()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onToggleBlockUser(user: ManagedUserDto) {
        if (_uiState.value.isSubmitting) return
        if (UserRoles.normalize(user.role) == UserRoles.PLATFORM_MANAGER) return
        val targetBlocked = !user.isBlocked
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            when (val result = setUserBlocked(user.id, targetBlocked)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = if (targetBlocked) {
                                "Conta de ${user.name} bloqueada."
                            } else {
                                "Conta de ${user.name} desbloqueada."
                            },
                        )
                    }
                    loadUsers()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    companion object {
        fun roleLabel(role: String): String = when (UserRoles.normalize(role)) {
            UserRoles.CITIZEN -> "Cidadão"
            UserRoles.ENTITY_MANAGER -> "Gestor de Entidade"
            UserRoles.TECHNICIAN -> "Técnico"
            UserRoles.PLATFORM_MANAGER -> "Gestor de Plataforma"
            else -> role
        }
    }
}
