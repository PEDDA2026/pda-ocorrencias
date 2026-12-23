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
import ocorrencias.grupo2.pda.estga.common.RelativeTimeFormatter
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.distanceMeters
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.users.UserRoles
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

enum class VoteAction {
    VALIDATE,
    INVALIDATE,
}

enum class ProximityStatus {
    WITHIN_RADIUS,
    OUTSIDE_RADIUS,
    LOCATION_REQUIRED,
    ALREADY_VALIDATED,
    ALREADY_INVALIDATED,
    OWN_INCIDENT,
    SIGN_IN_REQUIRED,
    STATE_CLOSED,
    DISTANCE_KNOWN,
}

data class IncidentDetailState(
    val incidentId: Int? = null,
    val hasLoaded: Boolean = false,
    val title: String = "",
    val categoryName: String = "",
    val categories: List<String> = emptyList(),
    val stateLabel: String = "",
    val state: IncidentStateUi? = null,
    val description: String = "",
    val location: String = "",
    val reportedAtText: String = "",
    val reportedBy: String = "",
    val forwardedTo: String = "Entidade responsável da zona",
    val assignedTechnicians: List<String> = emptyList(),
    val validationsCount: Int = 0,
    val invalidationsCount: Int = 0,
    val minRadiusMeters: Int? = null,
    val radiusText: String? = null,
    val incidentLat: Double? = null,
    val incidentLon: Double? = null,
    val distanceMeters: Double? = null,
    val distanceBadgeText: String? = null,
    val proximityStatus: ProximityStatus = ProximityStatus.LOCATION_REQUIRED,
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
    val submittingVoteAction: VoteAction? = null,
    val isUpdatingRelevance: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val actionErrorMessage: String? = null,
    val photoRefs: List<String> = emptyList(),
    val hasRealPhotos: Boolean = false,
) {
    val isSubmittingVote: Boolean get() = submittingVoteAction != null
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
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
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

    fun reload() {
        uiState.value.incidentId?.let(::loadDetail)
    }

    fun loadDetail(id: Int) {
        scope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    actionMessage = null,
                    actionErrorMessage = null,
                )
            }
            when (val result = getIncident(id)) {
                is AppResult.Success -> {
                    val dto = result.data
                    val locationStr = listOfNotNull(
                        dto.freguesia?.name,
                        dto.freguesia?.concelhoName,
                        dto.freguesia?.distritoName,
                    ).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Localização não indicada" }

                    val categoryList = dto.categories.map { it.category }.filter { it.isNotBlank() }
                    val categoriesLabel = categoryList.joinToString(" · ").ifBlank { "Ocorrência" }
                    val minRadius = dto.categories.map { it.radiusMeters }.filter { it > 0 }.minOrNull()
                    val hasRealPhotos = dto.photos.isNotEmpty()
                    val photos = dto.photos.ifEmpty { listOf(PhotosApi.DEFAULT_REF) }
                    val isCitizen = currentUserRole() == UserRoles.CITIZEN
                    val isOwn = currentUserId() == dto.reporterId
                    val canVoteState = IncidentStates.normalize(dto.state.state) == IncidentStates.REPORTED
                    val stateUi = IncidentStateUi.fromDto(dto.state)
                    val reportedAt = formatReportedAt(dto.dateIso8601, nowMillis())
                    val technicians = dto.assignedTechnicians.map { it.technicianName }.filter { it.isNotBlank() }
                    val radiusText = minRadius?.let { formatMeters(it.toDouble()) }

                    _uiState.update { current ->
                        val preservedDistance = if (current.incidentId == dto.id) current.distanceMeters else null
                        val status = resolveProximityStatus(
                            distanceMeters = preservedDistance,
                            minRadiusMeters = minRadius,
                            isCitizenSession = isCitizen,
                            isOwnIncident = isOwn,
                            canVoteState = canVoteState,
                            userValidated = dto.userValidated,
                            userInvalidated = dto.userInvalidated,
                        )
                        current.copy(
                            incidentId = dto.id,
                            hasLoaded = true,
                            title = dto.title,
                            categoryName = categoriesLabel,
                            categories = categoryList,
                            stateLabel = dto.state.state,
                            state = stateUi,
                            description = dto.description,
                            location = locationStr,
                            reportedAtText = reportedAt,
                            reportedBy = dto.reporterName,
                            assignedTechnicians = technicians,
                            validationsCount = dto.validationsCount,
                            invalidationsCount = dto.invalidationsCount,
                            minRadiusMeters = minRadius,
                            radiusText = radiusText,
                            incidentLat = dto.y,
                            incidentLon = dto.x,
                            distanceMeters = preservedDistance,
                            distanceBadgeText = preservedDistance?.let(::formatMeters),
                            proximityStatus = status,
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
                                status = status,
                                distanceMeters = preservedDistance,
                                minRadiusMeters = minRadius,
                            ),
                            photoRefs = photos,
                            hasRealPhotos = hasRealPhotos,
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

    fun validateIncident() = runVoteAction(VoteAction.VALIDATE) { id, position ->
        when (val result = submitValidation(id, position)) {
            is AppResult.Success -> {
                val total = result.data.validationsCount
                _uiState.update { current ->
                    val status = resolveProximityStatus(
                        distanceMeters = current.distanceMeters,
                        minRadiusMeters = current.minRadiusMeters,
                        isCitizenSession = current.isCitizenSession,
                        isOwnIncident = current.isOwnIncident,
                        canVoteState = current.canVoteState,
                        userValidated = true,
                        userInvalidated = current.userInvalidated,
                    )
                    current.copy(
                        validationsCount = total,
                        validationText = formatValidationSummary(
                            validations = total,
                            invalidations = current.invalidationsCount,
                            minRadiusMeters = current.minRadiusMeters,
                        ),
                        userValidated = true,
                        proximityStatus = status,
                        distanceText = formatDistanceMessage(
                            status = status,
                            distanceMeters = current.distanceMeters,
                            minRadiusMeters = current.minRadiusMeters,
                        ),
                        submittingVoteAction = null,
                        actionMessage = "Ocorrência validada com sucesso.",
                        actionErrorMessage = null,
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        submittingVoteAction = null,
                        actionErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun invalidateIncident() = runVoteAction(VoteAction.INVALIDATE) { id, position ->
        when (val result = submitInvalidation(id, position)) {
            is AppResult.Success -> {
                val total = result.data.invalidationsCount
                _uiState.update { current ->
                    val status = resolveProximityStatus(
                        distanceMeters = current.distanceMeters,
                        minRadiusMeters = current.minRadiusMeters,
                        isCitizenSession = current.isCitizenSession,
                        isOwnIncident = current.isOwnIncident,
                        canVoteState = current.canVoteState,
                        userValidated = current.userValidated,
                        userInvalidated = true,
                    )
                    current.copy(
                        invalidationsCount = total,
                        validationText = formatValidationSummary(
                            validations = current.validationsCount,
                            invalidations = total,
                            minRadiusMeters = current.minRadiusMeters,
                        ),
                        userInvalidated = true,
                        proximityStatus = status,
                        distanceText = formatDistanceMessage(
                            status = status,
                            distanceMeters = current.distanceMeters,
                            minRadiusMeters = current.minRadiusMeters,
                        ),
                        submittingVoteAction = null,
                        actionMessage = "Ocorrência invalidada com sucesso.",
                        actionErrorMessage = null,
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        submittingVoteAction = null,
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

    private fun runVoteAction(
        action: VoteAction,
        send: suspend (Int, ValidateIncidentRequest) -> Unit,
    ) {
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
                    submittingVoteAction = action,
                    actionErrorMessage = null,
                    actionMessage = null,
                )
            }

            val loc = currentLocation()
            if (loc == null) {
                _uiState.update {
                    it.copy(
                        submittingVoteAction = null,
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
            val status = resolveProximityStatus(
                distanceMeters = distance,
                minRadiusMeters = current.minRadiusMeters,
                isCitizenSession = current.isCitizenSession,
                isOwnIncident = current.isOwnIncident,
                canVoteState = current.canVoteState,
                userValidated = current.userValidated,
                userInvalidated = current.userInvalidated,
            )
            current.copy(
                distanceMeters = distance,
                distanceBadgeText = formatMeters(distance),
                proximityStatus = status,
                distanceText = formatDistanceMessage(
                    status = status,
                    distanceMeters = distance,
                    minRadiusMeters = current.minRadiusMeters,
                ),
            )
        }
    }

    private companion object {
        fun formatReportedAt(dateIso8601: String, nowMillis: Long): String =
            runCatching {
                val instantMillis = Instant.parse(dateIso8601).toEpochMilliseconds()
                RelativeTimeFormatter.Default.format(instantMillis, nowMillis)
            }.getOrDefault("")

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

        fun resolveProximityStatus(
            distanceMeters: Double?,
            minRadiusMeters: Int?,
            isCitizenSession: Boolean,
            isOwnIncident: Boolean,
            canVoteState: Boolean,
            userValidated: Boolean,
            userInvalidated: Boolean,
        ): ProximityStatus = when {
            !isCitizenSession -> ProximityStatus.SIGN_IN_REQUIRED
            isOwnIncident -> ProximityStatus.OWN_INCIDENT
            userValidated -> ProximityStatus.ALREADY_VALIDATED
            userInvalidated -> ProximityStatus.ALREADY_INVALIDATED
            !canVoteState -> ProximityStatus.STATE_CLOSED
            distanceMeters == null -> ProximityStatus.LOCATION_REQUIRED
            minRadiusMeters != null && distanceMeters <= minRadiusMeters -> ProximityStatus.WITHIN_RADIUS
            minRadiusMeters != null -> ProximityStatus.OUTSIDE_RADIUS
            else -> ProximityStatus.DISTANCE_KNOWN
        }

        fun formatDistanceMessage(
            status: ProximityStatus,
            distanceMeters: Double?,
            minRadiusMeters: Int?,
        ): String = when (status) {
            ProximityStatus.SIGN_IN_REQUIRED -> "Inicia sessão como cidadão para validar ou invalidar esta ocorrência."
            ProximityStatus.OWN_INCIDENT -> "Esta ocorrência foi reportada por ti."
            ProximityStatus.ALREADY_VALIDATED -> "Já validaste esta ocorrência."
            ProximityStatus.ALREADY_INVALIDATED -> "Já invalidaste esta ocorrência."
            ProximityStatus.STATE_CLOSED -> "A ocorrência já está em tratamento ou foi fechada."
            ProximityStatus.LOCATION_REQUIRED -> "Ativa a localização para validar ou invalidar."
            ProximityStatus.WITHIN_RADIUS ->
                "Estás a ${formatMeters(distanceMeters ?: 0.0)} — podes confirmar ou invalidar esta ocorrência."
            ProximityStatus.OUTSIDE_RADIUS ->
                "Estás a ${formatMeters(distanceMeters ?: 0.0)} (fora do raio de ${formatMeters((minRadiusMeters ?: 0).toDouble())})."
            ProximityStatus.DISTANCE_KNOWN -> "Estás a ${formatMeters(distanceMeters ?: 0.0)}."
        }

        fun formatMeters(meters: Double): String =
            if (meters < 1000.0) {
                "${meters.roundToInt()} m"
            } else {
                String.format(Locale.forLanguageTag("pt-PT"), "%.1f km", meters / 1000.0)
            }
    }
}
