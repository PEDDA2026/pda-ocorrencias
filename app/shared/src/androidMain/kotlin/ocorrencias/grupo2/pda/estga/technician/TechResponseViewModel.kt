package ocorrencias.grupo2.pda.estga.technician

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.photos.MAX_PHOTOS
import ocorrencias.grupo2.pda.estga.photos.remainingPhotoSlots
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import java.util.UUID

data class TechResponseState(
    val responseText: String = "",
    val photos: List<LocalPhoto> = emptyList(),
    val isSubmitting: Boolean = false,
    val submitted: Boolean = false,
    val savedForLater: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Formulário de resposta do técnico. [saveForLater] guarda o pedido para envio posterior e devolve
 * `false` se não o conseguir guardar.
 */
class TechResponseViewModel(
    private val sendResponse: suspend (CreateResponseRequest, List<LocalPhoto>) -> AppResult<CreateResponseResponse>,
    private val saveForLater: suspend (CreateResponseRequest, List<LocalPhoto>) -> Boolean,
) : ViewModelBase() {

    // O mesmo em todas as tentativas deste formulário e na fila, para o servidor não criar duplicados.
    private val clientId = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(TechResponseState())
    val uiState: StateFlow<TechResponseState> = _uiState.asStateFlow()

    fun onResponseTextChanged(text: String) {
        _uiState.update { it.copy(responseText = text) }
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

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.submitted) return
        val description = state.responseText.trim()
        if (description.isEmpty()) {
            _uiState.update { it.copy(errorMessage = EMPTY_TEXT_MESSAGE) }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val outcome = send(CreateResponseRequest(description, clientId), state.photos)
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

    private suspend fun send(request: CreateResponseRequest, photos: List<LocalPhoto>): Outcome =
        when (val result = sendResponse(request, photos)) {
            is AppResult.Success -> Outcome.Sent
            is AppResult.NoConnection ->
                if (saveForLater(request, photos)) Outcome.SavedForLater else Outcome.Failed(result.message)
            is AppResult.Error -> Outcome.Failed(result.message)
        }

    private sealed interface Outcome {
        data object Sent : Outcome
        data object SavedForLater : Outcome
        data class Failed(val message: String) : Outcome
    }

    companion object {
        const val EMPTY_TEXT_MESSAGE = "O texto da resposta é obrigatório."
    }
}
