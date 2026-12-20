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
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.SaveCategoryRequest
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

sealed class AdminCategoriesRightPanelState {
    data object Create : AdminCategoriesRightPanelState()
    data class Edit(val category: CategoryDto) : AdminCategoriesRightPanelState()
}

data class AdminCategoriesState(
    val categories: List<CategoryDto> = emptyList(),
    val rightPanelState: AdminCategoriesRightPanelState = AdminCategoriesRightPanelState.Create,
    val formName: String = "",
    val formRadiusMeters: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopAdminCategoriesViewModel(
    private val listCategories: suspend () -> AppResult<List<CategoryDto>>,
    private val createCategory: suspend (SaveCategoryRequest) -> AppResult<CategoryDto>,
    private val updateCategory: suspend (Int, SaveCategoryRequest) -> AppResult<CategoryDto>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        adminApi: AdminApi = AdminApi(),
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listCategories = adminApi::listCategories,
        createCategory = adminApi::createCategory,
        updateCategory = adminApi::updateCategory,
        dispatcher = dispatcher,
    )

    private var loadJob: Job? = null
    private val _uiState = MutableStateFlow(AdminCategoriesState())
    val uiState: StateFlow<AdminCategoriesState> = _uiState.asStateFlow()

    init {
        loadCategories()
    }

    fun loadCategories() {
        loadJob?.cancel()
        loadJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listCategories()) {
                is AppResult.Success -> {
                    val items = result.data
                    _uiState.update { current ->
                        val updatedPanel = when (val panel = current.rightPanelState) {
                            is AdminCategoriesRightPanelState.Edit -> {
                                items.firstOrNull { it.id == panel.category.id }
                                    ?.let { AdminCategoriesRightPanelState.Edit(it) }
                                    ?: AdminCategoriesRightPanelState.Create
                            }
                            AdminCategoriesRightPanelState.Create -> AdminCategoriesRightPanelState.Create
                        }
                        current.copy(
                            categories = items,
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

    fun onCategorySelected(category: CategoryDto) {
        _uiState.update {
            it.copy(
                rightPanelState = AdminCategoriesRightPanelState.Edit(category),
                formName = category.category,
                formRadiusMeters = category.radiusMeters.toString(),
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = AdminCategoriesRightPanelState.Create,
                formName = "",
                formRadiusMeters = "",
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName, errorMessage = null, actionMessage = null) }
    }

    fun onFormRadiusMetersChanged(newRadius: String) {
        _uiState.update { it.copy(formRadiusMeters = newRadius, errorMessage = null, actionMessage = null) }
    }

    fun saveCategory() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val name = state.formName.trim()
        val radiusMeters = state.formRadiusMeters.trim().toIntOrNull()
        if (name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Indica o nome da categoria.") }
            return
        }
        if (radiusMeters == null || radiusMeters !in MIN_RADIUS_METERS..MAX_RADIUS_METERS) {
            _uiState.update {
                it.copy(errorMessage = "O raio tem de estar entre $MIN_RADIUS_METERS e $MAX_RADIUS_METERS metros.")
            }
            return
        }

        val request = SaveCategoryRequest(name = name, radiusMeters = radiusMeters)
        val editing = (state.rightPanelState as? AdminCategoriesRightPanelState.Edit)?.category

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val result = if (editing == null) {
                createCategory(request)
            } else {
                updateCategory(editing.id, request)
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            rightPanelState = if (editing == null) AdminCategoriesRightPanelState.Create else AdminCategoriesRightPanelState.Edit(result.data),
                            formName = if (editing == null) "" else result.data.category,
                            formRadiusMeters = if (editing == null) "" else result.data.radiusMeters.toString(),
                            actionMessage = if (editing == null) "Categoria criada com sucesso." else "Categoria atualizada com sucesso.",
                            errorMessage = null,
                        )
                    }
                    loadCategories()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    companion object {
        const val MIN_RADIUS_METERS = 100
        const val MAX_RADIUS_METERS = 100_000

        fun formatRadius(radiusMeters: Int): String =
            if (radiusMeters >= 1000 && radiusMeters % 1000 == 0) {
                "${radiusMeters / 1000} km"
            } else if (radiusMeters >= 1000) {
                String.format(java.util.Locale.ROOT, "%.1f km", radiusMeters / 1000.0)
            } else {
                "$radiusMeters m"
            }
    }
}
