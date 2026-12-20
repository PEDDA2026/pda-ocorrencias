package ocorrencias.grupo2.pda.estga.manager

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.api.EntityApi
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class ManagerGestoresState(
    val entityName: String = "Gestor de Entidade",
    val searchQuery: String = "",
    val gestores: List<EntityTeamMemberDto> = emptyList(),
    val formName: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formConfirmPassword: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopManagerGestoresViewModel(
    private val listManagers: suspend (q: String?) -> AppResult<Page<EntityTeamMemberDto>>,
    private val createManager: suspend (CreateAccountRequest) -> AppResult<EntityMemberDto>,
    entityName: String = "Gestor de Entidade",
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        entityApi: EntityApi = EntityApi(),
        entityName: String = "Gestor de Entidade",
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listManagers = { q -> entityApi.listManagers(q = q) },
        createManager = entityApi::createManager,
        entityName = entityName,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private val _uiState = MutableStateFlow(ManagerGestoresState(entityName = entityName))
    val uiState: StateFlow<ManagerGestoresState> = _uiState.asStateFlow()

    init {
        loadManagers()
    }

    fun loadManagers() {
        loadJob?.cancel()
        loadJob = scope.launch {
            val query = _uiState.value.searchQuery.takeIf { it.isNotBlank() }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listManagers(query)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            gestores = result.data.items,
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
        loadManagers()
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

    fun createGestor() {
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
            when (val result = createManager(request)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formName = "",
                            formEmail = "",
                            formPassword = "",
                            formConfirmPassword = "",
                            actionMessage = "Gestor da entidade criado com sucesso.",
                            errorMessage = null,
                        )
                    }
                    loadManagers()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }
}
