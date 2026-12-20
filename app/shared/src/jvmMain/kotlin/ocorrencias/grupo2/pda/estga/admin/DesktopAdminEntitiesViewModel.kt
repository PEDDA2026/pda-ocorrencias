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
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.EntityAreaRequest
import ocorrencias.grupo2.pda.estga.api.GeoApi
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class SelectedEntityArea(
    val request: EntityAreaRequest,
    val distritoName: String,
    val concelhoName: String,
    val freguesiaName: String,
)

sealed class AdminEntitiesRightPanelState {
    data object Create : AdminEntitiesRightPanelState()
    data class Edit(val entity: ManagedEntityDto) : AdminEntitiesRightPanelState()
}

data class AdminEntitiesState(
    val searchQuery: String = "",
    val entities: List<ManagedEntitySummaryDto> = emptyList(),
    val rightPanelState: AdminEntitiesRightPanelState = AdminEntitiesRightPanelState.Create,
    val availableCategories: List<CategoryDto> = emptyList(),
    val distritos: List<GeoItemDto> = emptyList(),
    val concelhos: List<GeoItemDto> = emptyList(),
    val freguesias: List<GeoItemDto> = emptyList(),
    val selectedDistrito: GeoItemDto? = null,
    val selectedConcelho: GeoItemDto? = null,
    val selectedFreguesia: GeoItemDto? = null,
    val formName: String = "",
    val formSelectedCategoryIds: Set<Int> = emptySet(),
    val formAreas: List<SelectedEntityArea> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingEntity: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
)

class DesktopAdminEntitiesViewModel(
    private val listEntities: suspend (q: String?) -> AppResult<Page<ManagedEntitySummaryDto>>,
    private val getEntity: suspend (Int) -> AppResult<ManagedEntityDto>,
    private val createEntity: suspend (SaveEntityRequest) -> AppResult<ManagedEntityDto>,
    private val updateEntity: suspend (Int, SaveEntityRequest) -> AppResult<ManagedEntityDto>,
    private val setEntityBlocked: suspend (Int, Boolean) -> AppResult<Unit>,
    private val listCategories: suspend () -> AppResult<List<CategoryDto>>,
    private val listDistritos: suspend () -> AppResult<List<GeoItemDto>>,
    private val listConcelhos: suspend (String) -> AppResult<List<GeoItemDto>>,
    private val listFreguesias: suspend (String) -> AppResult<List<GeoItemDto>>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {
    constructor(
        adminApi: AdminApi = AdminApi(),
        geoApi: GeoApi = GeoApi(),
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        listEntities = { q -> adminApi.listEntities(q = q) },
        getEntity = adminApi::getEntity,
        createEntity = adminApi::createEntity,
        updateEntity = adminApi::updateEntity,
        setEntityBlocked = adminApi::setEntityBlocked,
        listCategories = adminApi::listCategories,
        listDistritos = geoApi::listDistritos,
        listConcelhos = geoApi::listConcelhos,
        listFreguesias = geoApi::listFreguesias,
        dispatcher = dispatcher,
    )

    private var loadEntitiesJob: Job? = null
    private var loadDetailJob: Job? = null
    private var concelhosJob: Job? = null
    private var freguesiasJob: Job? = null
    private val _uiState = MutableStateFlow(AdminEntitiesState())
    val uiState: StateFlow<AdminEntitiesState> = _uiState.asStateFlow()

    init {
        loadEntities()
        loadReferenceData()
    }

    private fun loadReferenceData() {
        scope.launch {
            when (val cats = listCategories()) {
                is AppResult.Success -> _uiState.update { it.copy(availableCategories = cats.data) }
                is AppResult.Error -> Unit
            }
            when (val dists = listDistritos()) {
                is AppResult.Success -> _uiState.update { it.copy(distritos = dists.data) }
                is AppResult.Error -> Unit
            }
        }
    }

    fun loadEntities() {
        loadEntitiesJob?.cancel()
        loadEntitiesJob = scope.launch {
            val query = _uiState.value.searchQuery.takeIf { it.isNotBlank() }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listEntities(query)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            entities = result.data.items,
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
        loadEntities()
    }

    fun onEntitySelected(entity: ManagedEntitySummaryDto) {
        loadDetailJob?.cancel()
        loadDetailJob = scope.launch {
            _uiState.update { it.copy(isLoadingEntity = true, errorMessage = null, actionMessage = null) }
            when (val result = getEntity(entity.id)) {
                is AppResult.Success -> {
                    applyLoadedEntity(result.data)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoadingEntity = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun resetToCreateMode() {
        _uiState.update {
            it.copy(
                rightPanelState = AdminEntitiesRightPanelState.Create,
                formName = "",
                formSelectedCategoryIds = emptySet(),
                formAreas = emptyList(),
                selectedDistrito = null,
                selectedConcelho = null,
                selectedFreguesia = null,
                concelhos = emptyList(),
                freguesias = emptyList(),
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun onFormNameChanged(newName: String) {
        _uiState.update { it.copy(formName = newName, errorMessage = null, actionMessage = null) }
    }

    fun toggleCategory(categoryId: Int) {
        _uiState.update { state ->
            val updated = if (categoryId in state.formSelectedCategoryIds) {
                state.formSelectedCategoryIds - categoryId
            } else {
                state.formSelectedCategoryIds + categoryId
            }
            state.copy(formSelectedCategoryIds = updated, errorMessage = null, actionMessage = null)
        }
    }

    fun selectDistrito(distrito: GeoItemDto?) {
        concelhosJob?.cancel()
        freguesiasJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDistrito = distrito,
                selectedConcelho = null,
                selectedFreguesia = null,
                concelhos = emptyList(),
                freguesias = emptyList(),
            )
        }
        if (distrito == null) return
        concelhosJob = scope.launch {
            when (val result = listConcelhos(distrito.id)) {
                is AppResult.Success -> _uiState.update { it.copy(concelhos = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun selectConcelho(concelho: GeoItemDto?) {
        freguesiasJob?.cancel()
        _uiState.update {
            it.copy(
                selectedConcelho = concelho,
                selectedFreguesia = null,
                freguesias = emptyList(),
            )
        }
        if (concelho == null) return
        freguesiasJob = scope.launch {
            when (val result = listFreguesias(concelho.id)) {
                is AppResult.Success -> _uiState.update { it.copy(freguesias = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun selectFreguesia(freguesia: GeoItemDto?) {
        _uiState.update { it.copy(selectedFreguesia = freguesia) }
    }

    fun addSelectedArea() {
        val state = _uiState.value
        val distrito = state.selectedDistrito
        if (distrito == null) {
            _uiState.update { it.copy(errorMessage = "Seleciona pelo menos um distrito.") }
            return
        }
        val concelho = state.selectedConcelho
        val freguesia = state.selectedFreguesia

        val area = when {
            freguesia != null && concelho != null -> SelectedEntityArea(
                request = EntityAreaRequest(AlertAreaRequest.TYPE_FREGUESIA, freguesia.id),
                distritoName = distrito.name,
                concelhoName = concelho.name,
                freguesiaName = freguesia.name,
            )
            concelho != null -> SelectedEntityArea(
                request = EntityAreaRequest(AlertAreaRequest.TYPE_CONCELHO, concelho.id),
                distritoName = distrito.name,
                concelhoName = concelho.name,
                freguesiaName = "Todas",
            )
            else -> SelectedEntityArea(
                request = EntityAreaRequest(AlertAreaRequest.TYPE_DISTRITO, distrito.id),
                distritoName = distrito.name,
                concelhoName = "Todos",
                freguesiaName = "Todas",
            )
        }

        if (state.formAreas.any { it.request == area.request }) {
            return
        }
        _uiState.update {
            it.copy(
                formAreas = it.formAreas + area,
                errorMessage = null,
                actionMessage = null,
            )
        }
    }

    fun removeArea(area: SelectedEntityArea) {
        _uiState.update {
            it.copy(formAreas = it.formAreas.filterNot { existing -> existing.request == area.request })
        }
    }

    fun saveEntity() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val name = state.formName.trim()
        if (name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Indica o nome da entidade.") }
            return
        }
        if (state.formSelectedCategoryIds.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Seleciona pelo menos uma categoria.") }
            return
        }
        if (state.formAreas.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Adiciona pelo menos uma área de atuação.") }
            return
        }

        val request = SaveEntityRequest(
            name = name,
            categoryIds = state.formSelectedCategoryIds.sorted(),
            areas = state.formAreas.map { it.request },
        )
        val editing = (state.rightPanelState as? AdminEntitiesRightPanelState.Edit)?.entity

        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            val result = if (editing == null) {
                createEntity(request)
            } else {
                updateEntity(editing.id, request)
            }
            when (result) {
                is AppResult.Success -> {
                    if (editing == null) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                rightPanelState = AdminEntitiesRightPanelState.Create,
                                formName = "",
                                formSelectedCategoryIds = emptySet(),
                                formAreas = emptyList(),
                                actionMessage = "Entidade criada com sucesso.",
                                errorMessage = null,
                            )
                        }
                    } else {
                        applyLoadedEntity(result.data, actionMessage = "Entidade atualizada com sucesso.")
                    }
                    loadEntities()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun onToggleBlockEntity(entity: ManagedEntitySummaryDto) {
        if (_uiState.value.isSubmitting) return
        val targetBlocked = !entity.isBlocked
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, actionMessage = null) }
            when (val result = setEntityBlocked(entity.id, targetBlocked)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = if (targetBlocked) {
                                "Entidade ${entity.name} bloqueada."
                            } else {
                                "Entidade ${entity.name} desbloqueada."
                            },
                        )
                    }
                    loadEntities()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                }
            }
        }
    }

    private fun applyLoadedEntity(entity: ManagedEntityDto, actionMessage: String? = null) {
        val loadedAreas = entity.areas.map { area ->
            SelectedEntityArea(
                request = EntityAreaRequest(AlertAreaRequest.TYPE_FREGUESIA, area.freguesiaId),
                distritoName = area.distritoName,
                concelhoName = area.concelhoName,
                freguesiaName = area.freguesiaName,
            )
        }
        _uiState.update {
            it.copy(
                rightPanelState = AdminEntitiesRightPanelState.Edit(entity),
                formName = entity.name,
                formSelectedCategoryIds = entity.categories.map { cat -> cat.id }.toSet(),
                formAreas = loadedAreas,
                isLoadingEntity = false,
                isSubmitting = false,
                errorMessage = null,
                actionMessage = actionMessage,
            )
        }
    }
}
