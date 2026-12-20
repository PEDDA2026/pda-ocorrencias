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
import ocorrencias.grupo2.pda.estga.api.CreateTeamMemberRequest
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.UpdateTeamMemberRequest
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.users.UserRoles

sealed class AdminTeamRightPanelState {
    data object Create : AdminTeamRightPanelState()
    data class Edit(val member: EntityTeamMemberDto) : AdminTeamRightPanelState()
}

data class AdminTeamState(
    val entityId: Int,
    val entityName: String,
    val searchQuery: String = "",
    val members: List<EntityTeamMemberDto> = emptyList(),
    val selectedTab: Int = 0, // 0 = Gestores, 1 = Técnicos
    val rightPanelState: AdminTeamRightPanelState = AdminTeamRightPanelState.Create,
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val formRole: String = UserRoles.ENTITY_MANAGER,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopAdminTeamViewModel(
    val entityId: Int,
    val entityName: String,
    private val listTeam: suspend (entityId: Int, role: String?, q: String?) -> AppResult<Page<EntityTeamMemberDto>>,
    private val createMember: suspend (entityId: Int, CreateTeamMemberRequest) -> AppResult<EntityMemberDto>,
    private val updateMember: suspend (entityId: Int, memberId: Int, UpdateTeamMemberRequest) -> AppResult<EntityMemberDto>,
    private val setUserBlocked: suspend (Int, Boolean) -> AppResult<Unit>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        entityId: Int,
        entityName: String,
        adminApi: AdminApi = AdminApi(),
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        entityId = entityId,
        entityName = entityName,
        listTeam = { id, role, q -> adminApi.listEntityTeam(id, role = role, q = q) },
        createMember = adminApi::createEntityTeamMember,
        updateMember = adminApi::updateEntityTeamMember,
        setUserBlocked = adminApi::setUserBlocked,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private val _uiState = MutableStateFlow(AdminTeamState(entityId = entityId, entityName = entityName))
    val uiState: StateFlow<AdminTeamState> = _uiState.asStateFlow()

    init {
        loadMembers()
    }

    fun loadMembers() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val state = _uiState.value
            val role = if (state.selectedTab == 0) UserRoles.ENTITY_MANAGER else UserRoles.TECHNICIAN
            val query = state.searchQuery.takeIf { it.isNotBlank() }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listTeam(entityId, role, query)) {
                is AppResult.Success -> {
                    val items = result.data.items
                    _uiState.update { current ->
                        val updatedPanel = when (val panel = current.rightPanelState) {
                            is AdminTeamRightPanelState.Edit -> {
                                items.firstOrNull { it.id == panel.member.id }
                                    ?.let { AdminTeamRightPanelState.Edit(it) }
                                    ?: AdminTeamRightPanelState.Create
                            }
                            AdminTeamRightPanelState.Create -> AdminTeamRightPanelState.Create
                        }
                        current.copy(
                            members = items,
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
        loadMembers()
    }

    fun onTabSelected(index: Int) {
        val defaultRole = if (index == 0) UserRoles.ENTITY_MANAGER else UserRoles.TECHNICIAN
        _uiState.update { current ->
            current.copy(
                selectedTab = index,
                formRole = if (current.rightPanelState is AdminTeamRightPanelState.Create) defaultRole else current.formRole,
                actionMessage = null,
            )
        }
        loadMembers()
    }

    fun onMemberSelected(member: EntityTeamMemberDto) {
        _uiState.update {
            it.copy(
                rightPanelState = AdminTeamRightPanelState.Edit(member),
                formName = member.name,
                formEmail = member.email,
                formPassword = "",
                formConfirmPassword = "",
                formRole = UserRoles.normalize(member.role),
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun resetToCreateMode() {
        val defaultRole = if (_uiState.value.selectedTab == 0) UserRoles.ENTITY_MANAGER else UserRoles.TECHNICIAN
        _uiState.update {
            it.copy(
                rightPanelState = AdminTeamRightPanelState.Create,
                formName = "",
                formEmail = "",
                formPassword = "",
                formConfirmPassword = "",
                formRole = defaultRole,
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

    fun onFormRoleChanged(newRole: String) {
        _uiState.update { it.copy(formRole = newRole, errorMessage = null, actionMessage = null) }
    }

    fun saveMember() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val name = state.formName.trim()
        val email = state.formEmail.trim()
        val password = state.formPassword
        val confirm = state.formConfirmPassword
        val editing = (state.rightPanelState as? AdminTeamRightPanelState.Edit)?.member

        if (editing == null) {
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
                val request = CreateTeamMemberRequest(
                    role = state.formRole,
                    name = name,
                    email = email,
                    password = password,
                    confirmPassword = confirm,
                )
                when (val result = createMember(entityId, request)) {
                    is AppResult.Success -> {
                        val targetTab = if (state.formRole == UserRoles.ENTITY_MANAGER) 0 else 1
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                selectedTab = targetTab,
                                formName = "",
                                formEmail = "",
                                formPassword = "",
                                formConfirmPassword = "",
                                actionMessage = "Conta criada com sucesso.",
                                errorMessage = null,
                            )
                        }
                        loadMembers()
                    }
                    is AppResult.Error -> {
                        _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                    }
                }
            }
        } else {
            val newPassword = password.takeIf { it.isNotBlank() }
            val newConfirm = confirm.takeIf { it.isNotBlank() }
            if (name.isBlank() || email.isBlank()) {
                _uiState.update { it.copy(errorMessage = "Preenche nome e email.") }
                return
            }
            if (newPassword != null && newPassword != newConfirm) {
                _uiState.update { it.copy(errorMessage = "As passwords não coincidem.") }
                return
            }
            scope.launch {
                _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
                val request = UpdateTeamMemberRequest(
                    role = UserRoles.normalize(editing.role),
                    name = name,
                    email = email,
                    password = newPassword,
                    confirmPassword = if (newPassword != null) newConfirm else null,
                )
                when (val result = updateMember(entityId, editing.id, request)) {
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                formPassword = "",
                                formConfirmPassword = "",
                                actionMessage = "Membro atualizado com sucesso.",
                                errorMessage = null,
                            )
                        }
                        loadMembers()
                    }
                    is AppResult.Error -> {
                        _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                    }
                }
            }
        }
    }

    fun onToggleBlockMember(member: EntityTeamMemberDto) {
        if (_uiState.value.isSubmitting) return
        val targetBlocked = !member.isBlocked
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            when (val result = setUserBlocked(member.id, targetBlocked)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = if (targetBlocked) {
                                "${member.name} bloqueado(a)."
                            } else {
                                "${member.name} desbloqueado(a)."
                            },
                        )
                    }
                    loadMembers()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }
}
