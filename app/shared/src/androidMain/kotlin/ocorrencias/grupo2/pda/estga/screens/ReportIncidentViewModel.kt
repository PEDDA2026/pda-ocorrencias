package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentResponse
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.photos.MAX_PHOTOS
import ocorrencias.grupo2.pda.estga.photos.remainingPhotoSlots
import ocorrencias.grupo2.pda.estga.rules.IncidentValidation
import java.util.UUID

data class ReportIncidentState(
    val title: String = "",
    val description: String = "",
    val categories: List<Category> = emptyList(),
    val selectedCategoryIds: Set<Int> = emptySet(),
    val photos: List<LocalPhoto> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val submitted: Boolean = false,
    val savedForLater: Boolean = false,
    val errorMessage: String? = null,
    val isEditing: Boolean = false,
    /** A editar, o formulário só está pronto depois de carregar a ocorrência. */
    val isReady: Boolean = true,
    val loadErrorMessage: String? = null,
) {
    val showsTitleError: Boolean get() = title.isNotBlank() && !IncidentValidation.isValidTitle(title)

    // A validação de uma edição aplica as regras do título e das categorias sem pedir a posição.
    val canSubmit: Boolean
        get() = isReady && !isSubmitting && !submitted &&
            IncidentValidation.validate(
                UpdateIncidentRequest(title = title, categoryIds = selectedCategoryIds.toList()),
            ).isEmpty()
}

/** O que o formulário precisa para editar uma ocorrência já reportada, em vez de criar uma nova. */
class IncidentEdit(
    val loadIncident: suspend () -> AppResult<IncidentDetailDto>,
    val updateIncident: suspend (UpdateIncidentRequest) -> AppResult<Unit>,
    val onIncidentChanged: () -> Unit,
)

/**
 * Formulário de reportar ou, com [edit], de editar. [saveForLater] guarda o pedido para envio posterior
 * e devolve `false` se não o conseguir guardar.
 */
class ReportIncidentViewModel(
    private val listCategories: suspend () -> AppResult<List<CategoryDto>>,
    private val currentLocation: suspend () -> LocationResult,
    private val createIncident: suspend (CreateIncidentRequest, List<LocalPhoto>) -> AppResult<CreateIncidentResponse>,
    private val saveForLater: suspend (CreateIncidentRequest, List<LocalPhoto>) -> Boolean,
    private val edit: IncidentEdit? = null,
) : ViewModelBase() {

    // O mesmo em todas as tentativas deste formulário e na fila, para o servidor não criar duplicados.
    private val clientId = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(ReportIncidentState(isEditing = edit != null, isReady = edit == null))
    val uiState: StateFlow<ReportIncidentState> = _uiState.asStateFlow()

    // A ocorrência como veio do servidor, para só enviar o que mudou.
    private var original: IncidentDetailDto? = null

    init {
        loadCategories()
        loadIncident()
    }

    fun loadIncident() {
        val edit = edit ?: return
        if (_uiState.value.isReady) return
        scope.launch {
            _uiState.update { it.copy(loadErrorMessage = null) }
            when (val result = edit.loadIncident()) {
                is AppResult.Success -> {
                    val incident = result.data
                    original = incident
                    _uiState.update { state ->
                        state.copy(
                            isReady = true,
                            title = incident.title,
                            description = incident.description,
                            selectedCategoryIds = incident.categories.map { it.id }.toSet(),
                        )
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(loadErrorMessage = result.message) }
            }
        }
    }

    fun loadCategories() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = listCategories()) {
                is AppResult.Success -> {
                    val categories = result.data.map { Category(it.id, it.category, it.validationRadius) }
                    _uiState.update { it.copy(categories = categories, isLoading = false) }
                }
                is AppResult.Error ->
                    _uiState.update { it.copy(errorMessage = result.message, isLoading = false) }
            }
        }
    }

    fun onTitleChanged(newTitle: String) {
        _uiState.update { it.copy(title = newTitle) }
    }

    fun onDescriptionChanged(newDescription: String) {
        _uiState.update { it.copy(description = newDescription) }
    }

    fun onCategoryToggled(categoryId: Int) {
        _uiState.update { state ->
            val newSelected = if (categoryId in state.selectedCategoryIds) {
                state.selectedCategoryIds - categoryId
            } else {
                state.selectedCategoryIds + categoryId
            }
            state.copy(selectedCategoryIds = newSelected)
        }
    }

    fun addPhoto(photo: LocalPhoto) {
        addPhotos(listOf(photo))
    }

    fun addPhotos(newPhotos: List<LocalPhoto>) {
        if (newPhotos.isEmpty()) return
        _uiState.update { state ->
            val slots = remainingPhotoSlots(state.photos.size, MAX_PHOTOS)
            if (slots <= 0) state else state.copy(photos = state.photos + newPhotos.take(slots))
        }
    }

    fun removePhotoAt(index: Int) {
        _uiState.update { state ->
            if (index !in state.photos.indices) {
                state
            } else {
                state.copy(photos = state.photos.filterIndexed { i, _ -> i != index })
            }
        }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun reportIncident() = send { submit() }

    fun saveChanges() {
        val edit = edit ?: return
        val incident = original ?: return
        send { update(edit, incident) }
    }

    private fun send(attempt: suspend () -> Outcome) {
        if (_uiState.value.isSubmitting || _uiState.value.submitted) return
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val outcome = attempt()
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    submitted = outcome !is Outcome.Failed,
                    savedForLater = outcome is Outcome.SavedForLater,
                    errorMessage = (outcome as? Outcome.Failed)?.message,
                )
            }
        }
    }

    private suspend fun submit(): Outcome {
        val state = _uiState.value
        val draft = CreateIncidentRequest(
            title = state.title.trim(),
            description = state.description.trim(),
            x = 0.0,
            y = 0.0,
            categoryIds = state.selectedCategoryIds.toList(),
            clientId = clientId,
        )
        // Antes da localização, que pode demorar: 0,0 é uma posição válida e só aqui é usada.
        val errors = IncidentValidation.validate(draft, state.photos.size)
        if (errors.isNotEmpty()) return Outcome.Failed(errors.joinToString(" ") { it.message })

        val location = when (val result = currentLocation()) {
            is LocationResult.Success -> result.coordinate
            else -> return Outcome.Failed(result.toErrorMessage())
        }
        val request = draft.copy(x = location.lon, y = location.lat)

        return when (val result = createIncident(request, state.photos)) {
            is AppResult.Success -> Outcome.Sent
            is AppResult.NoConnection ->
                if (saveForLater(request, state.photos)) Outcome.SavedForLater else Outcome.Failed(result.message)
            is AppResult.Error -> Outcome.Failed(result.message)
        }
    }

    private suspend fun update(edit: IncidentEdit, incident: IncidentDetailDto): Outcome {
        val state = _uiState.value
        val title = state.title.trim()
        val description = state.description.trim()
        val request = UpdateIncidentRequest(
            title = title.takeIf { it != incident.title },
            description = description.takeIf { it != incident.description.trim() },
            categoryIds = state.selectedCategoryIds
                .takeIf { selected -> selected != incident.categories.map { it.id }.toSet() }
                ?.toList(),
        )
        if (request == UpdateIncidentRequest()) return Outcome.Sent
        val errors = IncidentValidation.validate(request)
        if (errors.isNotEmpty()) return Outcome.Failed(errors.joinToString(" ") { it.message })

        return when (val result = edit.updateIncident(request)) {
            is AppResult.Success -> {
                edit.onIncidentChanged()
                Outcome.Sent
            }
            is AppResult.Rejected -> {
                // Por exemplo, a ocorrência já foi assumida: o detalhe tem de deixar de mostrar "Editar".
                edit.onIncidentChanged()
                Outcome.Failed(result.message)
            }
            is AppResult.Error -> Outcome.Failed(result.message)
        }
    }

    private sealed interface Outcome {
        data object Sent : Outcome
        data object SavedForLater : Outcome
        data class Failed(val message: String) : Outcome
    }
}
