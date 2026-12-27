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
)

/**
 * Formulário de reportar. [saveForLater] guarda o pedido para envio posterior e devolve `false`
 * se não o conseguir guardar.
 */
class ReportIncidentViewModel(
    private val listCategories: suspend () -> AppResult<List<CategoryDto>>,
    private val currentLocation: suspend () -> LocationResult,
    private val createIncident: suspend (CreateIncidentRequest, List<LocalPhoto>) -> AppResult<CreateIncidentResponse>,
    private val saveForLater: suspend (CreateIncidentRequest, List<LocalPhoto>) -> Boolean,
) : ViewModelBase() {

    // O mesmo em todas as tentativas deste formulário e na fila, para o servidor não criar duplicados.
    private val clientId = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(ReportIncidentState())
    val uiState: StateFlow<ReportIncidentState> = _uiState.asStateFlow()

    init {
        loadCategories()
    }

    fun loadCategories() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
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

    fun reportIncident() {
        if (_uiState.value.isSubmitting || _uiState.value.submitted) return
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val outcome = submit()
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

    private sealed interface Outcome {
        data object Sent : Outcome
        data object SavedForLater : Outcome
        data class Failed(val message: String) : Outcome
    }
}
