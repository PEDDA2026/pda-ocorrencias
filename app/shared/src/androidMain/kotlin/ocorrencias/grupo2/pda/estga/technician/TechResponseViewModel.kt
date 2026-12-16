package ocorrencias.grupo2.pda.estga.technician

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.photos.MAX_PHOTOS
import ocorrencias.grupo2.pda.estga.photos.remainingPhotoSlots
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase

data class TechResponseState(
    val technicianName: String = "João Técnico",
    val responseText: String = "Olá! Obrigado pelo alerta. A nossa equipa já esteve no local e o buraco já foi arranjado. Obrigado pela colaboração!",
    val photos: List<LocalPhoto> = emptyList(),
)

class TechResponseViewModel : ViewModelBase() {
    private val _uiState = MutableStateFlow(TechResponseState())
    val uiState: StateFlow<TechResponseState> = _uiState.asStateFlow()

    fun onTechnicianNameChanged(name: String) {
        _uiState.update { it.copy(technicianName = name) }
    }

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
}
