package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentsApi
import ocorrencias.grupo2.pda.estga.api.InteractionsCountDto
import ocorrencias.grupo2.pda.estga.api.InvalidationsCountDto
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.ValidationsCountDto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.distanceMeters
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.users.UserRoles
import java.util.Locale
import kotlin.math.roundToInt

data class IncidentDetailState(
    val incidentId: Int? = null,
    val title: String = "",
    val categoryName: String = "",
    val stateLabel: String = "",
    val description: String = "",
    val location: String = "",
    val reportedBy: String = "",
    val forwardedTo: String = "Entidade responsável da zona",
    val validationsCount: Int = 0,
    val invalidationsCount: Int = 0,
    val minRadiusMeters: Int? = null,
    val incidentLat: Double? = null,
    val incidentLon: Double? = null,
    val distanceMeters: Double? = null,
    val validationText: String = "",
    val votesCount: Int = 0,
    val responsesCount: Int = 0,
    val distanceText: String = "",
    val isOwnIncident: Boolean = false,
    val isCitizenSession: Boolean = false,
    val canVoteState: Boolean = false,
    val userValidated: Boolean = false,
    val userInvalidated: Boolean = false,
    val userInteracted: Boolean = false,
    val isLoading: Boolean = false,
    val isSubmittingVote: Boolean = false,
    val isUpdatingRelevance: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val actionErrorMessage: String? = null,
    val photoRefs: List<String> = emptyList(),
) {
    val hasResponses: Boolean get() = responsesCount > 0
    val canInteract: Boolean
        get() = (incidentId != null) && isCitizenSession && !isOwnIncident && !isLoading && !isUpdatingRelevance
    val canVote: Boolean
        get() = (incidentId != null) &&
            isCitizenSession &&
            !isOwnIncident &&
            canVoteState &&
            !userValidated &&
            !userInvalidated &&
            !isLoading &&
            !isSubmittingVote
}

class IncidentDetailViewModel(
    incidentId: Int? = null,
    private val getIncident: suspend (Int) -> AppResult<IncidentDetailDto>,
    private val submitValidation: suspend (Int, ValidateIncidentRequest) -> AppResult<ValidationsCountDto>,
    private val submitInvalidation: suspend (Int, ValidateIncidentRequest) -> AppResult<InvalidationsCountDto>,
    private val submitInteraction: suspend (Int, Boolean) -> AppResult<InteractionsCountDto>,
    private val currentLocation: suspend () -> UserLocation? = { null },
    private val currentUserId: () -> Int? = { null },
    private val currentUserRole: () -> String? = { null },
) : ViewModelBase() {
    constructor(
        incidentId: Int? = null,
        incidentsApi: IncidentsApi = IncidentsApi(ApiClient.default),
        currentLocation: suspend () -> UserLocation? = { null },
        currentUserId: () -> Int? = { null },
        currentUserRole: () -> String? = { null },
    ) : this(
        incidentId = incidentId,
        getIncident = incidentsApi::getIncident,
        submitValidation = incidentsApi::validateIncident,
        submitInvalidation = incidentsApi::invalidateIncident,
        submitInteraction = incidentsApi::setInteraction,
        currentLocation = currentLocation,
        currentUserId = currentUserId,
        currentUserRole = currentUserRole,
    )

    private val _uiState = MutableStateFlow(IncidentDetailState(incidentId = incidentId))
    val uiState: StateFlow<IncidentDetailState> = _uiState.asStateFlow()

    init {
        if (incidentId != null) {
            loadDetail(incidentId)
        }
    }

    fun loadDetail(id: Int) {
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getIncident(id)) {
                is AppResult.Success -> {
                    val dto = result.data
                    val locationStr = listOfNotNull(
                        dto.freguesia?.name,
                        dto.freguesia?.concelhoName,
                        dto.freguesia?.distritoName,
                    ).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Localização não indicada" }

                    val categoriesLabel = dto.categories.joinToString(" · ") { it.category }
                        .ifBlank { "Ocorrência" }
                    val minRadius = dto.categories.map { it.radiusMeters }.filter { it > 0 }.minOrNull()
                    val photos = dto.photos.ifEmpty { listOf(PhotosApi.DEFAULT_REF) }
                    val isCitizen = currentUserRole() == UserRoles.CITIZEN
                    val isOwn = currentUserId() == dto.reporterId
                    val canVoteState = IncidentStates.normalize(dto.state.state) == IncidentStates.REPORTED

                    _uiState.update { current ->
                        current.copy(
                            incidentId = dto.id,
                            title = dto.title,
                            categoryName = categoriesLabel,
                            stateLabel = dto.state.state,
                            description = dto.description,
                            location = locationStr,
                            reportedBy = dto.reporterName,
                            validationsCount = dto.validationsCount,
                            invalidationsCount = dto.invalidationsCount,
                            minRadiusMeters = minRadius,
                            incidentLat = dto.y,
                            incidentLon = dto.x,
                            validationText = formatValidationSummary(
                                validations = dto.validationsCount,
                                invalidations = dto.invalidationsCount,
                                minRadiusMeters = minRadius,
                            ),
                            votesCount = dto.interactionsCount,
                            responsesCount = dto.responses.size,
                            isOwnIncident = isOwn,
                            isCitizenSession = isCitizen,
                            canVoteState = canVoteState,
                            userValidated = dto.userValidated,
                            userInvalidated = dto.userInvalidated,
                            userInteracted = dto.userInteracted,
                            distanceText = formatDistanceMessage(
                                distanceMeters = current.distanceMeters,
                                minRadiusMeters = minRadius,
                                isCitizenSession = isCitizen,
                                isOwnIncident = isOwn,
                                canVoteState = canVoteState,
                                userValidated = dto.userValidated,
                                userInvalidated = dto.userInvalidated,
                            ),
                            photoRefs = photos,
                            isLoading = false,
                        )
                    }
                    refreshDistance()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun refreshDistance() {
        val state = _uiState.value
        val lat = state.incidentLat ?: return
        val lon = state.incidentLon ?: return

        scope.launch {
            val userLocation = currentLocation() ?: return@launch
            updateDistanceFrom(userLocation, lat, lon)
        }
    }

    fun validateIncident() = runVoteAction { id, position ->
        when (val result = submitValidation(id, position)) {
            is AppResult.Success -> {
                val total = result.data.validationsCount
                _uiState.update { current ->
                    current.copy(
                        validationsCount = total,
                        validationText = formatValidationSummary(
                            validations = total,
                            invalidations = current.invalidationsCount,
                            minRadiusMeters = current.minRadiusMeters,
                        ),
                        userValidated = true,
                        distanceText = formatDistanceMessage(
                            distanceMeters = current.distanceMeters,
                            minRadiusMeters = current.minRadiusMeters,
                            isCitizenSession = current.isCitizenSession,
                            isOwnIncident = current.isOwnIncident,
                            canVoteState = current.canVoteState,
                            userValidated = true,
                            userInvalidated = current.userInvalidated,
                        ),
                        isSubmittingVote = false,
                        actionMessage = "Ocorrência validada com sucesso.",
                        actionErrorMessage = null,
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        isSubmittingVote = false,
                        actionErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun invalidateIncident() = runVoteAction { id, position ->
        when (val result = submitInvalidation(id, position)) {
            is AppResult.Success -> {
                val total = result.data.invalidationsCount
                _uiState.update { current ->
                    current.copy(
                        invalidationsCount = total,
                        validationText = formatValidationSummary(
                            validations = current.validationsCount,
                            invalidations = total,
                            minRadiusMeters = current.minRadiusMeters,
                        ),
                        userInvalidated = true,
                        distanceText = formatDistanceMessage(
                            distanceMeters = current.distanceMeters,
                            minRadiusMeters = current.minRadiusMeters,
                            isCitizenSession = current.isCitizenSession,
                            isOwnIncident = current.isOwnIncident,
                            canVoteState = current.canVoteState,
                            userValidated = current.userValidated,
                            userInvalidated = true,
                        ),
                        isSubmittingVote = false,
                        actionMessage = "Ocorrência invalidada com sucesso.",
                        actionErrorMessage = null,
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        isSubmittingVote = false,
                        actionErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun toggleRelevant() {
        val state = _uiState.value
        val id = state.incidentId ?: return
        if (state.isUpdatingRelevance || state.isLoading) return
        if (!state.isCitizenSession) {
            _uiState.update {
                it.copy(actionErrorMessage = "Inicia sessão como cidadão para marcar como relevante.")
            }
            return
        }
        if (state.isOwnIncident) {
            _uiState.update {
                it.copy(actionErrorMessage = "Não podes marcar a tua própria ocorrência como relevante.")
            }
            return
        }

        val targetRelevant = !state.userInteracted
        scope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingRelevance = true,
                    actionErrorMessage = null,
                    actionMessage = null,
                )
            }
            when (val result = submitInteraction(id, targetRelevant)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            votesCount = result.data.interactionsCount,
                            userInteracted = targetRelevant,
                            isUpdatingRelevance = false,
                            actionErrorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingRelevance = false,
                            actionErrorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun runVoteAction(send: suspend (Int, ValidateIncidentRequest) -> Unit) {
        val state = _uiState.value
        val id = state.incidentId ?: return
        if (state.isSubmittingVote || state.isLoading) return
        if (!state.isCitizenSession) {
            _uiState.update {
                it.copy(actionErrorMessage = "Inicia sessão como cidadão para validar ou invalidar.")
            }
            return
        }
        if (state.isOwnIncident) {
            _uiState.update {
                it.copy(actionErrorMessage = "Não podes fazer isto na tua própria ocorrência.")
            }
            return
        }
        if (!state.canVoteState) {
            _uiState.update {
                it.copy(actionErrorMessage = "A ocorrência já está a ser tratada ou foi fechada.")
            }
            return
        }
        if (state.userValidated || state.userInvalidated) return

        scope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingVote = true,
                    actionErrorMessage = null,
                    actionMessage = null,
                )
            }

            val loc = currentLocation()
            if (loc == null) {
                _uiState.update {
                    it.copy(
                        isSubmittingVote = false,
                        actionErrorMessage = "Não foi possível obter a tua localização. Ativa o GPS e tenta novamente.",
                    )
                }
                return@launch
            }

            val incidentLat = _uiState.value.incidentLat
            val incidentLon = _uiState.value.incidentLon
            if (incidentLat != null && incidentLon != null) {
                updateDistanceFrom(loc, incidentLat, incidentLon)
            }

            send(id, ValidateIncidentRequest(x = loc.longitude, y = loc.latitude))
        }
    }

    private fun updateDistanceFrom(userLocation: UserLocation, incidentLat: Double, incidentLon: Double) {
        val distance = runCatching {
            distanceMeters(
                Coordinate(lat = userLocation.latitude, lon = userLocation.longitude),
                Coordinate(lat = incidentLat, lon = incidentLon),
            )
        }.getOrNull() ?: return

        _uiState.update { current ->
            current.copy(
                distanceMeters = distance,
                distanceText = formatDistanceMessage(
                    distanceMeters = distance,
                    minRadiusMeters = current.minRadiusMeters,
                    isCitizenSession = current.isCitizenSession,
                    isOwnIncident = current.isOwnIncident,
                    canVoteState = current.canVoteState,
                    userValidated = current.userValidated,
                    userInvalidated = current.userInvalidated,
                ),
            )
        }
    }

    private companion object {
        fun formatValidationSummary(
            validations: Int,
            invalidations: Int,
            minRadiusMeters: Int?,
        ): String {
            val base = "$validations validação(ões) · $invalidations invalidação(ões)"
            return if (minRadiusMeters != null) {
                "$base · raio ${formatMeters(minRadiusMeters.toDouble())}"
            } else {
                base
            }
        }

        fun formatDistanceMessage(
            distanceMeters: Double?,
            minRadiusMeters: Int?,
            isCitizenSession: Boolean,
            isOwnIncident: Boolean,
            canVoteState: Boolean,
            userValidated: Boolean,
            userInvalidated: Boolean,
        ): String = when {
            !isCitizenSession -> "Inicia sessão como cidadão para validar ou invalidar esta ocorrência."
            isOwnIncident -> "Esta ocorrência foi reportada por ti."
            userValidated -> "Já validaste esta ocorrência."
            userInvalidated -> "Já invalidaste esta ocorrência."
            !canVoteState -> "A ocorrência já está em tratamento ou foi fechada."
            distanceMeters == null -> "Ativa a localização para validar ou invalidar."
            minRadiusMeters != null && distanceMeters <= minRadiusMeters ->
                "Estás a ${formatMeters(distanceMeters)} — podes confirmar ou invalidar esta ocorrência."
            minRadiusMeters != null ->
                "Estás a ${formatMeters(distanceMeters)} (fora do raio de ${formatMeters(minRadiusMeters.toDouble())})."
            else -> "Estás a ${formatMeters(distanceMeters)}."
        }

        fun formatMeters(meters: Double): String =
            if (meters < 1000.0) {
                "${meters.roundToInt()} m"
            } else {
                String.format(Locale.forLanguageTag("pt-PT"), "%.1f km", meters / 1000.0)
            }
    }
}
