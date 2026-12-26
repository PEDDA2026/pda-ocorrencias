package ocorrencias.grupo2.pda.estga.presentation.incidents

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.ValidationsCountDto
import ocorrencias.grupo2.pda.estga.common.RelativeTimeFormatter
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.geo.distanceMeters
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.rules.StateMachine
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

enum class DetailAction {
    VALIDATE,
    INVALIDATE,
    VOTE,
    EDIT,
}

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
    val detail: IncidentDetailDto? = null,
    val actions: Set<DetailAction> = emptySet(),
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
    val forwardedEntities: List<String> = emptyList(),
    val forwardedTo: String = NO_FORWARDED_ENTITY_LABEL,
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
    val canEdit: Boolean get() = (DetailAction.EDIT in actions) && !isLoading
    val canInteract: Boolean
        get() = (incidentId != null) &&
            (DetailAction.VOTE in actions) &&
            !isLoading &&
            !isUpdatingRelevance
    val canVote: Boolean
        get() = (incidentId != null) &&
            (DetailAction.VALIDATE in actions || DetailAction.INVALIDATE in actions) &&
            !isLoading &&
            !isSubmittingVote

    companion object {
        const val NO_FORWARDED_ENTITY_LABEL = "Sem entidade encaminhada"
    }
}

class IncidentDetailViewModel(
    incidentId: Int? = null,
    private val getIncident: suspend (Int) -> AppResult<IncidentDetailDto>,
    private val submitValidation: suspend (Int, ValidateIncidentRequest) -> AppResult<ValidationsCountDto>,
    private val submitInvalidation: suspend (Int, ValidateIncidentRequest) -> AppResult<InvalidationsCountDto>,
    private val submitInteraction: suspend (Int, Boolean) -> AppResult<InteractionsCountDto>,
    private val currentLocation: suspend () -> Coordinate? = { null },
    private val currentLocationResult: (suspend () -> LocationResult)? = null,
    private val lastKnownLocationResult: (suspend () -> LocationResult)? = null,
    private val currentUserId: () -> Int? = { null },
    private val currentUserRole: () -> String? = { null },
    private val onEdit: (Int) -> Unit = {},
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModelBase(dispatcher) {

    constructor(
        incidentId: Int? = null,
        incidentsApi: IncidentsApi = IncidentsApi(ApiClient.default),
        session: () -> Session? = { null },
        currentLocation: suspend () -> Coordinate? = { null },
        currentLocationResult: (suspend () -> LocationResult)? = null,
        lastKnownLocationResult: (suspend () -> LocationResult)? = null,
        onEdit: (Int) -> Unit = {},
        nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    ) : this(
        incidentId = incidentId,
        getIncident = incidentsApi::getIncident,
        submitValidation = incidentsApi::validateIncident,
        submitInvalidation = incidentsApi::invalidateIncident,
        submitInteraction = incidentsApi::setInteraction,
        currentLocation = currentLocation,
        currentLocationResult = currentLocationResult,
        lastKnownLocationResult = lastKnownLocationResult,
        currentUserId = { session()?.user?.id },
        currentUserRole = { session()?.user?.role },
        onEdit = onEdit,
        nowMillis = nowMillis,
        dispatcher = dispatcher,
    )

    private val _uiState = MutableStateFlow(IncidentDetailState(incidentId = incidentId))
    val uiState: StateFlow<IncidentDetailState> = _uiState.asStateFlow()

    init {
        incidentId?.let(::loadDetail)
    }

    fun reload() {
        uiState.value.incidentId?.let(::loadDetail)
    }

    fun loadDetail(id: Int) {
        scope.launch {
            _uiState.update {
                it.copy(
                    incidentId = id,
                    isLoading = true,
                    errorMessage = null,
                    actionMessage = null,
                    actionErrorMessage = null,
                )
            }
            when (val result = getIncident(id)) {
                is AppResult.Success -> {
                    applyDetail(result.data)
                    refreshDistance()
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.toDisplayMessage(),
                        )
                    }
                }
            }
        }
    }

    fun editIncident() {
        val state = _uiState.value
        val id = state.incidentId ?: return
        if (DetailAction.EDIT !in state.actions) return
        onEdit(id)
    }

    fun showActionError(message: String) {
        _uiState.update {
            it.copy(
                actionMessage = null,
                actionErrorMessage = message,
            )
        }
    }

    fun refreshDistance(showErrorOnFailure: Boolean = false) {
        val state = _uiState.value
        if (state.incidentLat == null || state.incidentLon == null) return

        scope.launch {
            val provider = lastKnownLocationResult ?: currentLocationResult
            if (provider != null) {
                when (val result = provider()) {
                    is LocationResult.Success -> {
                        updateDistance(result.coordinate)
                        if (showErrorOnFailure) {
                            _uiState.update { it.copy(actionErrorMessage = null) }
                        }
                    }
                    else -> {
                        if (showErrorOnFailure) {
                            showActionError(result.toErrorMessage())
                        }
                    }
                }
            } else {
                val position = currentLocation() ?: return@launch
                updateDistance(position)
            }
        }
    }

    fun updateDistance(position: Coordinate) {
        val state = _uiState.value
        val lat = state.incidentLat ?: return
        val lon = state.incidentLon ?: return

        val distance = runCatching {
            distanceMeters(position, Coordinate(lat = lat, lon = lon))
        }.getOrNull() ?: return

        _uiState.update { current ->
            val isHidden = current.detail?.isHidden == true
            val status = resolveProximityStatus(
                distanceMeters = distance,
                minRadiusMeters = current.minRadiusMeters,
                isCitizenSession = current.isCitizenSession,
                isOwnIncident = current.isOwnIncident,
                canVoteState = current.canVoteState,
                isHidden = isHidden,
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
                    isHidden = isHidden,
                ),
            )
        }
    }

    fun validateIncident() = validateIncidentInternal(explicitPosition = null)

    fun validateIncident(position: Coordinate) = validateIncidentInternal(explicitPosition = position)

    fun invalidateIncident() = invalidateIncidentInternal(explicitPosition = null)

    fun invalidateIncident(position: Coordinate) = invalidateIncidentInternal(explicitPosition = position)

    fun toggleRelevant() = voteRelevance(!_uiState.value.userInteracted)

    fun voteRelevance(isRelevant: Boolean) {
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
        if (state.detail?.isHidden == true) {
            _uiState.update {
                it.copy(actionErrorMessage = "A ocorrência está oculta.")
            }
            return
        }

        scope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingRelevance = true,
                    actionErrorMessage = null,
                    actionMessage = null,
                )
            }
            when (val result = submitInteraction(id, isRelevant)) {
                is AppResult.Success -> {
                    reloadAfterAction(
                        id = id,
                        successMessage = null,
                    ) { current ->
                        val updatedDetail = current.detail?.copy(
                            interactionsCount = result.data.interactionsCount,
                            userInteracted = isRelevant,
                        )
                        current.copy(
                            detail = updatedDetail,
                            votesCount = result.data.interactionsCount,
                            userInteracted = isRelevant,
                            isUpdatingRelevance = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingRelevance = false,
                            actionErrorMessage = result.toDisplayMessage(),
                        )
                    }
                }
            }
        }
    }

    private fun validateIncidentInternal(explicitPosition: Coordinate?) =
        runVoteAction(VoteAction.VALIDATE, explicitPosition) { id, request ->
            when (val result = submitValidation(id, request)) {
                is AppResult.Success -> {
                    reloadAfterAction(
                        id = id,
                        successMessage = "Ocorrência validada com sucesso.",
                    ) { current ->
                        val total = result.data.validationsCount
                        val updatedDetail = current.detail?.copy(
                            validationsCount = total,
                            userValidated = true,
                        )
                        val isHidden = updatedDetail?.isHidden == true
                        val status = resolveProximityStatus(
                            distanceMeters = current.distanceMeters,
                            minRadiusMeters = current.minRadiusMeters,
                            isCitizenSession = current.isCitizenSession,
                            isOwnIncident = current.isOwnIncident,
                            canVoteState = current.canVoteState,
                            isHidden = isHidden,
                            userValidated = true,
                            userInvalidated = current.userInvalidated,
                        )
                        current.copy(
                            detail = updatedDetail,
                            actions = updatedDetail?.let { computeActions(it, currentUserId(), currentUserRole()) }
                                ?: (current.actions - DetailAction.VALIDATE - DetailAction.INVALIDATE),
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
                                isHidden = isHidden,
                            ),
                            submittingVoteAction = null,
                            actionMessage = "Ocorrência validada com sucesso.",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            submittingVoteAction = null,
                            actionMessage = null,
                            actionErrorMessage = result.toDisplayMessage(),
                        )
                    }
                }
            }
        }

    private fun invalidateIncidentInternal(explicitPosition: Coordinate?) =
        runVoteAction(VoteAction.INVALIDATE, explicitPosition) { id, request ->
            when (val result = submitInvalidation(id, request)) {
                is AppResult.Success -> {
                    reloadAfterAction(
                        id = id,
                        successMessage = "Ocorrência invalidada com sucesso.",
                    ) { current ->
                        val total = result.data.invalidationsCount
                        val updatedDetail = current.detail?.copy(
                            invalidationsCount = total,
                            userInvalidated = true,
                        )
                        val isHidden = updatedDetail?.isHidden == true
                        val status = resolveProximityStatus(
                            distanceMeters = current.distanceMeters,
                            minRadiusMeters = current.minRadiusMeters,
                            isCitizenSession = current.isCitizenSession,
                            isOwnIncident = current.isOwnIncident,
                            canVoteState = current.canVoteState,
                            isHidden = isHidden,
                            userValidated = current.userValidated,
                            userInvalidated = true,
                        )
                        current.copy(
                            detail = updatedDetail,
                            actions = updatedDetail?.let { computeActions(it, currentUserId(), currentUserRole()) }
                                ?: (current.actions - DetailAction.VALIDATE - DetailAction.INVALIDATE),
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
                                isHidden = isHidden,
                            ),
                            submittingVoteAction = null,
                            actionMessage = "Ocorrência invalidada com sucesso.",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            submittingVoteAction = null,
                            actionMessage = null,
                            actionErrorMessage = result.toDisplayMessage(),
                        )
                    }
                }
            }
        }

    private fun runVoteAction(
        action: VoteAction,
        explicitPosition: Coordinate?,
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
        if (state.detail?.isHidden == true) {
            _uiState.update {
                it.copy(actionErrorMessage = "A ocorrência está oculta.")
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

            val position = explicitPosition ?: run {
                val provider = currentLocationResult
                if (provider != null) {
                    when (val result = provider()) {
                        is LocationResult.Success -> result.coordinate
                        else -> {
                            _uiState.update {
                                it.copy(
                                    submittingVoteAction = null,
                                    actionErrorMessage = result.toErrorMessage(),
                                )
                            }
                            return@launch
                        }
                    }
                } else {
                    currentLocation() ?: run {
                        _uiState.update {
                            it.copy(
                                submittingVoteAction = null,
                                actionErrorMessage = "Não foi possível obter a tua localização. Ativa o GPS e tenta novamente.",
                            )
                        }
                        return@launch
                    }
                }
            }

            updateDistance(position)
            send(id, ValidateIncidentRequest(x = position.lon, y = position.lat))
        }
    }

    private suspend fun reloadAfterAction(
        id: Int,
        successMessage: String?,
        fallbackUpdate: (IncidentDetailState) -> IncidentDetailState,
    ) {
        when (val refreshed = getIncident(id)) {
            is AppResult.Success -> {
                applyDetail(
                    dto = refreshed.data,
                    actionMessage = successMessage,
                    actionErrorMessage = null,
                )
            }
            is AppResult.Error -> {
                _uiState.update { current ->
                    fallbackUpdate(current).copy(
                        submittingVoteAction = null,
                        isUpdatingRelevance = false,
                        errorMessage = refreshed.toDisplayMessage(),
                    )
                }
            }
        }
    }

    private fun applyDetail(
        dto: IncidentDetailDto,
        actionMessage: String? = _uiState.value.actionMessage,
        actionErrorMessage: String? = _uiState.value.actionErrorMessage,
    ) {
        val locationStr = listOfNotNull(
            dto.freguesia?.name,
            dto.freguesia?.concelhoName,
            dto.freguesia?.distritoName,
        ).asSequence().filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Localização não indicada" }

        val categoryList = dto.categories.map { it.category }.filter { it.isNotBlank() }
        val categoriesLabel = categoryList.joinToString(" · ").ifBlank { "Ocorrência" }
        val minRadius = dto.categories.map { it.radiusMeters }.filter { it > 0 }.minOrNull()
        val hasRealPhotos = dto.photos.isNotEmpty()
        val photos = dto.photos.ifEmpty { listOf(PhotosApi.DEFAULT_REF) }
        val userId = currentUserId()
        val userRole = currentUserRole()
        val isCitizen = userRole != null && UserRoles.normalize(userRole) == UserRoles.CITIZEN
        val isOwn = userId != null && userId == dto.reporterId
        val canVoteState = StateMachine.isEditable(dto.state.state)
        val actions = computeActions(dto, userId, userRole)
        val stateUi = IncidentStateUi.fromDto(dto.state)
        val reportedAt = formatReportedAt(dto.dateIso8601, nowMillis())
        val technicians = dto.assignedTechnicians.map { it.technicianName }.filter { it.isNotBlank() }
        val radiusText = minRadius?.let { formatMeters(it.toDouble()) }
        val forwarded = dto.forwardedEntities.filter { it.isNotBlank() }
        val forwardedText = forwarded.joinToString(", ").ifBlank { NO_FORWARDED_ENTITY_LABEL }

        _uiState.update { current ->
            val preservedDistance = if (current.incidentId == dto.id) current.distanceMeters else null
            val status = resolveProximityStatus(
                distanceMeters = preservedDistance,
                minRadiusMeters = minRadius,
                isCitizenSession = isCitizen,
                isOwnIncident = isOwn,
                canVoteState = canVoteState,
                isHidden = dto.isHidden,
                userValidated = dto.userValidated,
                userInvalidated = dto.userInvalidated,
            )
            current.copy(
                incidentId = dto.id,
                detail = dto,
                actions = actions,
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
                forwardedEntities = forwarded,
                forwardedTo = forwardedText,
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
                    isHidden = dto.isHidden,
                ),
                photoRefs = photos,
                hasRealPhotos = hasRealPhotos,
                isLoading = false,
                submittingVoteAction = null,
                isUpdatingRelevance = false,
                errorMessage = null,
                actionMessage = actionMessage,
                actionErrorMessage = actionErrorMessage,
            )
        }
    }

    private fun AppResult.Error.toDisplayMessage(): String = when (this) {
        is AppResult.Rejected -> message
        is AppResult.NoConnection -> NO_CONNECTION_MESSAGE
        is AppResult.ServerFailure -> SERVER_FAILURE_MESSAGE
    }

    companion object {
        const val NO_CONNECTION_MESSAGE = "Sem ligação ao servidor."
        const val SERVER_FAILURE_MESSAGE = "Servidor indisponível."
        const val NO_FORWARDED_ENTITY_LABEL = IncidentDetailState.NO_FORWARDED_ENTITY_LABEL

        fun computeActions(
            detail: IncidentDetailDto,
            currentUserId: Int?,
            currentUserRole: String?,
        ): Set<DetailAction> {
            if (currentUserId == null || currentUserRole == null) return emptySet()
            if (detail.isHidden) return emptySet()

            val isCitizen = UserRoles.normalize(currentUserRole) == UserRoles.CITIZEN
            if (!isCitizen) return emptySet()

            val isAuthor = currentUserId == detail.reporterId
            val isEditable = StateMachine.isEditable(detail.state.state)

            return buildSet {
                if (isAuthor) {
                    if (isEditable) add(DetailAction.EDIT)
                } else {
                    add(DetailAction.VOTE)
                    if (isEditable && !detail.userValidated && !detail.userInvalidated) {
                        add(DetailAction.VALIDATE)
                        add(DetailAction.INVALIDATE)
                    }
                }
            }
        }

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
            isHidden: Boolean = false,
            userValidated: Boolean,
            userInvalidated: Boolean,
        ): ProximityStatus = when {
            isHidden -> ProximityStatus.STATE_CLOSED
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
            isHidden: Boolean = false,
        ): String {
            if (isHidden) return "Esta ocorrência está oculta."
            return when (status) {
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
        }

        fun formatMeters(meters: Double): String {
            val rounded = meters.roundToInt()
            return if (rounded < 1000) {
                "$rounded m"
            } else {
                val tenthsTotal = (meters / 100.0).roundToInt()
                val wholeKm = tenthsTotal / 10
                val tenths = tenthsTotal % 10
                "$wholeKm,$tenths km"
            }
        }
    }
}
