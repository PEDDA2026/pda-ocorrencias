package ocorrencias.grupo2.pda.estga.screens

import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.incidents.StateRepository

data class ReportIncidentState(
    val title: String = "",
    val description: String = "",
    val categories: List<Category> = emptyList(),
    val selectedCategoryIds: Set<Int> = emptySet(),
    val photos: List<String> = emptyList(), // Máximo 6 fotos (URIs/caminhos)
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val submitted: Boolean = false,
    val errorMessage: String? = null,
)

class ReportIncidentViewModel(
    private val stateRepository: StateRepository = ApiStateRepository(),
) : ViewModelBase() {

    private val _uiState = MutableStateFlow(ReportIncidentState())
    val uiState: StateFlow<ReportIncidentState> = _uiState.asStateFlow()

    init {
        loadCategories()
    }

    fun loadCategories() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val states = stateRepository.getStates()
            // Carregar categorias simuladas ou da BD conforme disponivel
            val categories = listOf(
                Category(id = 1, category = "🔥 Nome da categoria", validationRadius = 1000.0),
            )
            _uiState.update { it.copy(categories = categories, isLoading = false) }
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

    fun addPhoto(photoUri: String) {
        _uiState.update { state ->
            if (state.photos.size < 6) {
                state.copy(photos = state.photos + photoUri)
            } else {
                state
            }
        }
    }

    fun removePhoto(photoUri: String) {
        _uiState.update { state ->
            state.copy(photos = state.photos - photoUri)
        }
    }

    fun reportIncident() {
        if (_uiState.value.isSubmitting || _uiState.value.submitted) return
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            // Simular submissão
            kotlinx.coroutines.delay(1000)
            _uiState.update { it.copy(isSubmitting = false, submitted = true) }
        }
    }
}
