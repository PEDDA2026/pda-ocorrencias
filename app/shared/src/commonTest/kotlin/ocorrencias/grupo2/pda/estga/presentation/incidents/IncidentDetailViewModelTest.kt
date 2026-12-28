package ocorrencias.grupo2.pda.estga.presentation.incidents

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AssignedTechnicianDto
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.FreguesiaDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.InteractionsCountDto
import ocorrencias.grupo2.pda.estga.api.InvalidationsCountDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.ValidationsCountDto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class IncidentDetailViewModelTest {

    private var userLocation: Coordinate? = Coordinate(lat = 40.5744, lon = -8.4437)
    private var currentUserId: Int? = 20
    private var currentUserRole: String? = UserRoles.CITIZEN
    private var incidentDto: IncidentDetailDto = sampleIncident()
    private var getIncidentResultOverride: AppResult<IncidentDetailDto>? = null
    private var fixedNowMillis: Long = Instant.parse("2026-12-20T16:00:00Z").toEpochMilliseconds()

    private var getIncidentCalls = 0
    private val validationCalls = mutableListOf<Pair<Int, ValidateIncidentRequest>>()
    private val invalidationCalls = mutableListOf<Pair<Int, ValidateIncidentRequest>>()
    private val interactionCalls = mutableListOf<Pair<Int, Boolean>>()

    private var validationResult: AppResult<ValidationsCountDto> = AppResult.Success(ValidationsCountDto(2))
    private var invalidationResult: AppResult<InvalidationsCountDto> = AppResult.Success(InvalidationsCountDto(3))
    private var interactionResult: AppResult<InteractionsCountDto> = AppResult.Success(InteractionsCountDto(5))

    private fun currentLocationResult(): LocationResult =
        userLocation?.let { LocationResult.Success(it) } ?: LocationResult.NoSignal

    private fun createVm(
        autoSyncServerDetailOnSuccess: Boolean = true,
    ) = IncidentDetailViewModel(
        incidentId = incidentDto.id,
        getIncident = {
            getIncidentCalls++
            getIncidentResultOverride ?: AppResult.Success(incidentDto)
        },
        submitValidation = { id, pos ->
            validationCalls += id to pos
            validationResult.also { result ->
                if (autoSyncServerDetailOnSuccess && result is AppResult.Success) {
                    incidentDto = incidentDto.copy(
                        validationsCount = result.data.validationsCount,
                        userValidated = true,
                    )
                }
            }
        },
        submitInvalidation = { id, pos ->
            invalidationCalls += id to pos
            invalidationResult.also { result ->
                if (autoSyncServerDetailOnSuccess && result is AppResult.Success) {
                    incidentDto = incidentDto.copy(
                        invalidationsCount = result.data.invalidationsCount,
                        userInvalidated = true,
                    )
                }
            }
        },
        submitInteraction = { id, relevant ->
            interactionCalls += id to relevant
            interactionResult.also { result ->
                if (autoSyncServerDetailOnSuccess && result is AppResult.Success) {
                    incidentDto = incidentDto.copy(
                        interactionsCount = result.data.interactionsCount,
                        userInteracted = relevant,
                    )
                }
            }
        },
        currentLocation = ::currentLocationResult,
        currentUserId = { currentUserId },
        currentUserRole = { currentUserRole },
        nowMillis = { fixedNowMillis },
        dispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `citizen validates incident using current GPS coordinates and reloads detail`() {
        val vm = createVm()
        assertEquals(1, getIncidentCalls)
        assertEquals(setOf(DetailAction.VALIDATE, DetailAction.INVALIDATE, DetailAction.VOTE), vm.uiState.value.actions)
        assertTrue(vm.uiState.value.canVote)

        vm.validateIncident()

        assertEquals(
            listOf(7 to ValidateIncidentRequest(x = -8.4437, y = 40.5744)),
            validationCalls,
        )
        assertEquals(2, getIncidentCalls)
        assertEquals(2, vm.uiState.value.validationsCount)
        assertTrue(vm.uiState.value.userValidated)
        assertFalse(vm.uiState.value.userInvalidated)
        assertFalse(vm.uiState.value.canVote)
        assertEquals(ProximityStatus.ALREADY_VALIDATED, vm.uiState.value.proximityStatus)
        assertEquals(setOf(DetailAction.VOTE), vm.uiState.value.actions)
        assertNotNull(vm.uiState.value.actionMessage)
        assertNull(vm.uiState.value.actionErrorMessage)
    }

    @Test
    fun `validating far away computes distance and shows server rejection message`() {
        val farPosition = Coordinate(lat = 40.6405, lon = -8.6538) // ~19 km from Águeda
        validationResult = AppResult.Rejected("Está demasiado longe da ocorrência.", 403)
        val vm = createVm()

        vm.validateIncident(position = farPosition)

        assertEquals(1, validationCalls.size)
        assertEquals(1, getIncidentCalls)
        val distance = assertNotNull(vm.uiState.value.distanceMeters)
        assertTrue(distance > 10_000.0, "Expected distance > 10 km, got $distance")
        assertEquals(ProximityStatus.OUTSIDE_RADIUS, vm.uiState.value.proximityStatus)
        assertTrue(vm.uiState.value.distanceText.contains("fora do raio"))
        assertEquals("Está demasiado longe da ocorrência.", vm.uiState.value.actionErrorMessage)
        assertNull(vm.uiState.value.actionMessage)
        assertFalse(vm.uiState.value.userValidated)
        assertEquals(setOf(DetailAction.VALIDATE, DetailAction.INVALIDATE, DetailAction.VOTE), vm.uiState.value.actions)
    }

    @Test
    fun `citizen invalidates incident using current GPS coordinates and reloads detail`() {
        val vm = createVm()

        vm.invalidateIncident()

        assertEquals(
            listOf(7 to ValidateIncidentRequest(x = -8.4437, y = 40.5744)),
            invalidationCalls,
        )
        assertEquals(2, getIncidentCalls)
        assertEquals(3, vm.uiState.value.invalidationsCount)
        assertTrue(vm.uiState.value.userInvalidated)
        assertFalse(vm.uiState.value.userValidated)
        assertFalse(vm.uiState.value.canVote)
        assertEquals(ProximityStatus.ALREADY_INVALIDATED, vm.uiState.value.proximityStatus)
        assertEquals(setOf(DetailAction.VOTE), vm.uiState.value.actions)
        assertTrue(vm.uiState.value.validationText.contains("3 invalidação(ões)"))
        assertNotNull(vm.uiState.value.actionMessage)
    }

    @Test
    fun `missing GPS location shows error without calling server`() {
        userLocation = null
        val vm = createVm()

        vm.invalidateIncident()

        assertTrue(invalidationCalls.isEmpty())
        assertFalse(vm.uiState.value.userValidated)
        assertFalse(vm.uiState.value.userInvalidated)
        assertNotNull(vm.uiState.value.actionErrorMessage)
    }

    @Test
    fun `server rejection on invalidation displays server error and keeps flags false`() {
        invalidationResult = AppResult.Rejected("Está demasiado longe da ocorrência.", 403)
        val vm = createVm()

        vm.invalidateIncident()

        assertEquals(1, invalidationCalls.size)
        assertFalse(vm.uiState.value.userValidated)
        assertFalse(vm.uiState.value.userInvalidated)
        assertEquals("Está demasiado longe da ocorrência.", vm.uiState.value.actionErrorMessage)
        assertNull(vm.uiState.value.actionMessage)
    }

    @Test
    fun `author only gets EDIT action while incident is REPORTED and cannot vote or validate`() {
        currentUserId = incidentDto.reporterId
        val vm = createVm()

        assertEquals(setOf(DetailAction.EDIT), vm.uiState.value.actions)
        assertTrue(vm.uiState.value.canEdit)
        assertFalse(vm.uiState.value.canVote)
        assertFalse(vm.uiState.value.canInteract)
        assertEquals(ProximityStatus.OWN_INCIDENT, vm.uiState.value.proximityStatus)

        vm.validateIncident()
        vm.invalidateIncident()
        vm.toggleRelevant()

        assertTrue(validationCalls.isEmpty())
        assertTrue(invalidationCalls.isEmpty())
        assertTrue(interactionCalls.isEmpty())
    }

    @Test
    fun `author has no actions when incident is no longer editable`() {
        currentUserId = incidentDto.reporterId
        incidentDto = sampleIncident().copy(state = StateDto(3, IncidentStates.IN_ANALYSIS, null, null))
        val vm = createVm()

        assertTrue(vm.uiState.value.actions.isEmpty())
        assertFalse(vm.uiState.value.canEdit)
    }

    @Test
    fun `non-author citizen cannot edit and keeps VOTE action in non-editable states`() {
        incidentDto = sampleIncident().copy(state = StateDto(3, IncidentStates.IN_ANALYSIS, null, null))
        val vm = createVm()

        assertEquals(setOf(DetailAction.VOTE), vm.uiState.value.actions)
        assertFalse(vm.uiState.value.canEdit)
        assertFalse(vm.uiState.value.canVote)
        assertTrue(vm.uiState.value.canInteract)
    }

    @Test
    fun `reload after an edit shows the new title and removes EDIT once the incident is taken`() {
        currentUserId = incidentDto.reporterId
        val vm = createVm()
        assertTrue(vm.uiState.value.canEdit)

        incidentDto = sampleIncident().copy(
            title = "Buraco muito fundo",
            state = StateDto(3, IncidentStates.IN_ANALYSIS, null, null),
        )
        vm.reload()

        assertFalse(vm.uiState.value.canEdit)
        assertEquals("Buraco muito fundo", vm.uiState.value.title)
    }

    @Test
    fun `visitor without session has no actions`() {
        currentUserId = null
        currentUserRole = null
        val vm = createVm()

        assertTrue(vm.uiState.value.actions.isEmpty())
        assertFalse(vm.uiState.value.canEdit)
        assertFalse(vm.uiState.value.canVote)
        assertFalse(vm.uiState.value.canInteract)
        assertEquals(ProximityStatus.SIGN_IN_REQUIRED, vm.uiState.value.proximityStatus)
    }

    @Test
    fun `hidden incident has no actions even for author or citizen`() {
        incidentDto = sampleIncident().copy(isHidden = true)
        val citizenVm = createVm()
        assertTrue(citizenVm.uiState.value.actions.isEmpty())

        currentUserId = incidentDto.reporterId
        val authorVm = createVm()
        assertTrue(authorVm.uiState.value.actions.isEmpty())
        assertFalse(authorVm.uiState.value.canEdit)
    }

    @Test
    fun `toggleRelevant sends PUT then DELETE and reloads detail each time`() {
        val vm = createVm()
        assertEquals(1, getIncidentCalls)

        vm.toggleRelevant()
        assertEquals(listOf(7 to true), interactionCalls)
        assertEquals(2, getIncidentCalls)
        assertTrue(vm.uiState.value.userInteracted)
        assertEquals(5, vm.uiState.value.votesCount)

        interactionResult = AppResult.Success(InteractionsCountDto(4))
        vm.toggleRelevant()
        assertEquals(listOf(7 to true, 7 to false), interactionCalls)
        assertEquals(3, getIncidentCalls)
        assertFalse(vm.uiState.value.userInteracted)
        assertEquals(4, vm.uiState.value.votesCount)
    }

    @Test
    fun `existing vote and interaction flags from server are reflected on load`() {
        incidentDto = sampleIncident().copy(userInvalidated = true, userInteracted = true)
        val vm = createVm()

        assertTrue(vm.uiState.value.userInvalidated)
        assertFalse(vm.uiState.value.userValidated)
        assertTrue(vm.uiState.value.userInteracted)
        assertFalse(vm.uiState.value.canVote)
        assertEquals(setOf(DetailAction.VOTE), vm.uiState.value.actions)
        assertEquals(ProximityStatus.ALREADY_INVALIDATED, vm.uiState.value.proximityStatus)
        assertEquals("Já invalidaste esta ocorrência.", vm.uiState.value.distanceText)
    }

    @Test
    fun `loadDetail populates state colors, categories, technicians, relative time, photos flag and radius`() {
        incidentDto = sampleIncident().copy(
            state = StateDto(2, "TÉCNICO_ATRIBUÍDO", "#6B3FD4", "#EDE9FE"),
            categories = listOf(
                CategoryDto(2, "🕳️ Buraco na via pública", 1000),
                CategoryDto(3, "🚦 Segurança rodoviária", 500),
                CategoryDto(4, "   ", 200),
            ),
            assignedTechnicians = listOf(
                AssignedTechnicianDto(1, 30, "Carlos Ferreira"),
                AssignedTechnicianDto(2, 31, " "),
                AssignedTechnicianDto(3, 32, "Ana Costa"),
            ),
            photos = listOf("photo-1.jpg", "photo-2.jpg"),
        )

        val vm = createVm()
        val ui = vm.uiState.value

        assertTrue(ui.hasLoaded)
        assertEquals("TÉCNICO_ATRIBUÍDO", ui.stateLabel)
        val state = assertNotNull(ui.state)
        assertEquals("TÉCNICO ATRIBUÍDO", state.label)
        assertEquals(Color(0xFF6B3FD4), state.textColor)
        assertEquals(Color(0xFFEDE9FE), state.backgroundColor)
        assertEquals(listOf("🕳️ Buraco na via pública", "🚦 Segurança rodoviária"), ui.categories)
        assertEquals(listOf("Carlos Ferreira", "Ana Costa"), ui.assignedTechnicians)
        assertEquals("há 2 h", ui.reportedAtText)
        assertTrue(ui.hasRealPhotos)
        assertEquals(listOf("photo-1.jpg", "photo-2.jpg"), ui.photoRefs)
        assertEquals("200 m", ui.radiusText)
    }

    @Test
    fun `proximityStatus and distanceBadgeText reflect within radius, outside radius and missing location`() {
        val withinVm = createVm()
        assertEquals(ProximityStatus.WITHIN_RADIUS, withinVm.uiState.value.proximityStatus)
        assertEquals("0 m", withinVm.uiState.value.distanceBadgeText)
        assertEquals("1,0 km", withinVm.uiState.value.radiusText)

        userLocation = Coordinate(lat = 40.6000, lon = -8.4437)
        val outsideVm = createVm()
        assertEquals(ProximityStatus.OUTSIDE_RADIUS, outsideVm.uiState.value.proximityStatus)
        assertNotNull(outsideVm.uiState.value.distanceBadgeText)
        assertTrue(outsideVm.uiState.value.distanceBadgeText!!.endsWith("km"))

        userLocation = null
        val noLocationVm = createVm()
        assertEquals(ProximityStatus.LOCATION_REQUIRED, noLocationVm.uiState.value.proximityStatus)
        assertNull(noLocationVm.uiState.value.distanceBadgeText)
    }

    @Test
    fun `proximityStatus reflects sign in required, closed state and already validated`() {
        currentUserRole = null
        val guestVm = createVm()
        assertEquals(ProximityStatus.SIGN_IN_REQUIRED, guestVm.uiState.value.proximityStatus)

        currentUserRole = UserRoles.CITIZEN
        incidentDto = sampleIncident().copy(
            state = StateDto(4, IncidentStates.CLOSED, "#6B6B6B", "#E5E7EB"),
        )
        val closedVm = createVm()
        assertEquals(ProximityStatus.STATE_CLOSED, closedVm.uiState.value.proximityStatus)

        incidentDto = sampleIncident().copy(userValidated = true)
        val validatedVm = createVm()
        assertEquals(ProximityStatus.ALREADY_VALIDATED, validatedVm.uiState.value.proximityStatus)
    }

    @Test
    fun `submittingVoteAction tracks validate and invalidate while in flight and clears afterwards`() {
        val validateGate = CompletableDeferred<AppResult<ValidationsCountDto>>()
        val invalidateGate = CompletableDeferred<AppResult<InvalidationsCountDto>>()

        val validateVm = IncidentDetailViewModel(
            incidentId = incidentDto.id,
            getIncident = { AppResult.Success(incidentDto) },
            submitValidation = { _, _ -> validateGate.await() },
            submitInvalidation = { _, _ -> invalidationResult },
            submitInteraction = { _, _ -> interactionResult },
            currentLocation = ::currentLocationResult,
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
            dispatcher = UnconfinedTestDispatcher(),
        )

        validateVm.validateIncident()
        assertEquals(VoteAction.VALIDATE, validateVm.uiState.value.submittingVoteAction)
        assertTrue(validateVm.uiState.value.isSubmittingVote)

        validateGate.complete(AppResult.Success(ValidationsCountDto(2)))
        assertNull(validateVm.uiState.value.submittingVoteAction)
        assertFalse(validateVm.uiState.value.isSubmittingVote)

        val invalidateVm = IncidentDetailViewModel(
            incidentId = incidentDto.id,
            getIncident = { AppResult.Success(incidentDto) },
            submitValidation = { _, _ -> validationResult },
            submitInvalidation = { _, _ -> invalidateGate.await() },
            submitInteraction = { _, _ -> interactionResult },
            currentLocation = ::currentLocationResult,
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
            dispatcher = UnconfinedTestDispatcher(),
        )

        invalidateVm.invalidateIncident()
        assertEquals(VoteAction.INVALIDATE, invalidateVm.uiState.value.submittingVoteAction)
        assertTrue(invalidateVm.uiState.value.isSubmittingVote)

        invalidateGate.complete(AppResult.Success(InvalidationsCountDto(1)))
        assertNull(invalidateVm.uiState.value.submittingVoteAction)
        assertFalse(invalidateVm.uiState.value.isSubmittingVote)
    }

    @Test
    fun `reload retries after initial load error and clears errorMessage`() {
        var attempts = 0
        val vm = IncidentDetailViewModel(
            incidentId = incidentDto.id,
            getIncident = {
                attempts += 1
                if (attempts == 1) {
                    AppResult.NoConnection("Sem ligação ao servidor.")
                } else {
                    AppResult.Success(incidentDto)
                }
            },
            submitValidation = { _, _ -> validationResult },
            submitInvalidation = { _, _ -> invalidationResult },
            submitInteraction = { _, _ -> interactionResult },
            currentLocation = ::currentLocationResult,
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
            dispatcher = UnconfinedTestDispatcher(),
        )

        assertFalse(vm.uiState.value.hasLoaded)
        assertEquals(IncidentDetailViewModel.NO_CONNECTION_MESSAGE, vm.uiState.value.errorMessage)

        vm.reload()

        assertEquals(2, attempts)
        assertTrue(vm.uiState.value.hasLoaded)
        assertNull(vm.uiState.value.errorMessage)
        assertEquals(incidentDto.title, vm.uiState.value.title)
    }

    @Test
    fun `forwarded entities are exposed in state with fallback when empty`() {
        incidentDto = sampleIncident().copy(
            forwardedEntities = listOf("Câmara Municipal de Águeda", "Águas da Região de Aveiro"),
        )
        val vmWithEntities = createVm()
        assertEquals(
            listOf("Câmara Municipal de Águeda", "Águas da Região de Aveiro"),
            vmWithEntities.uiState.value.forwardedEntities,
        )
        assertEquals(
            "Câmara Municipal de Águeda, Águas da Região de Aveiro",
            vmWithEntities.uiState.value.forwardedTo,
        )

        incidentDto = sampleIncident().copy(forwardedEntities = emptyList())
        val vmEmpty = createVm()
        assertTrue(vmEmpty.uiState.value.forwardedEntities.isEmpty())
        assertEquals(IncidentDetailViewModel.NO_FORWARDED_ENTITY_LABEL, vmEmpty.uiState.value.forwardedTo)
    }

    @Test
    fun `network and server failures map to clear error messages on load and actions`() {
        getIncidentResultOverride = AppResult.NoConnection()
        val offlineVm = createVm()
        assertEquals(IncidentDetailViewModel.NO_CONNECTION_MESSAGE, offlineVm.uiState.value.errorMessage)

        getIncidentResultOverride = AppResult.ServerFailure()
        offlineVm.reload()
        assertEquals(IncidentDetailViewModel.SERVER_FAILURE_MESSAGE, offlineVm.uiState.value.errorMessage)

        getIncidentResultOverride = null
        val vm = createVm()
        validationResult = AppResult.NoConnection()
        vm.validateIncident()
        assertEquals(IncidentDetailViewModel.NO_CONNECTION_MESSAGE, vm.uiState.value.actionErrorMessage)

        interactionResult = AppResult.ServerFailure()
        vm.toggleRelevant()
        assertEquals(IncidentDetailViewModel.SERVER_FAILURE_MESSAGE, vm.uiState.value.actionErrorMessage)
    }

    @Test
    fun `validate and refreshDistance surface distinct LocationResult messages`() {
        val cases = listOf(
            LocationResult.PermissionDenied to LocationResult.PERMISSION_DENIED_MESSAGE,
            LocationResult.PrecisePermissionRequired to LocationResult.PRECISE_PERMISSION_REQUIRED_MESSAGE,
            LocationResult.LocationDisabled to LocationResult.LOCATION_DISABLED_MESSAGE,
            LocationResult.NoSignal to LocationResult.NO_SIGNAL_MESSAGE,
        )

        for ((failure, expectedMessage) in cases) {
            var currentCalls = 0
            val vm = IncidentDetailViewModel(
                incidentId = incidentDto.id,
                getIncident = { AppResult.Success(incidentDto) },
                submitValidation = { _, _ -> validationResult },
                submitInvalidation = { _, _ -> invalidationResult },
                submitInteraction = { _, _ -> interactionResult },
                currentLocation = {
                    currentCalls += 1
                    failure
                },
                lastKnownLocation = { failure },
                currentUserId = { currentUserId },
                currentUserRole = { currentUserRole },
                nowMillis = { fixedNowMillis },
                dispatcher = UnconfinedTestDispatcher(),
            )

            // Initial load uses lastKnownLocation without triggering GPS or showing an error banner.
            assertEquals(0, currentCalls)
            assertNull(vm.uiState.value.actionErrorMessage)

            vm.validateIncident()
            assertEquals(1, currentCalls)
            assertEquals(expectedMessage, vm.uiState.value.actionErrorMessage)

            vm.refreshDistance(showErrorOnFailure = true)
            assertEquals(expectedMessage, vm.uiState.value.actionErrorMessage)
        }
    }

    @Test
    fun `loadDetail uses lastKnownLocation while validateIncident sends fresh currentLocation coordinates`() {
        val lastKnown = Coordinate(lat = 40.5744, lon = -8.4437)
        val freshGps = Coordinate(lat = 40.5745, lon = -8.4436)
        var lastKnownCalls = 0
        var currentCalls = 0
        val vm = IncidentDetailViewModel(
            incidentId = incidentDto.id,
            getIncident = { AppResult.Success(incidentDto) },
            submitValidation = { id, pos ->
                validationCalls += id to pos
                validationResult
            },
            submitInvalidation = { _, _ -> invalidationResult },
            submitInteraction = { _, _ -> interactionResult },
            currentLocation = {
                currentCalls += 1
                LocationResult.Success(freshGps)
            },
            lastKnownLocation = {
                lastKnownCalls += 1
                LocationResult.Success(lastKnown)
            },
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
            dispatcher = UnconfinedTestDispatcher(),
        )

        assertEquals(1, lastKnownCalls)
        assertEquals(0, currentCalls)

        vm.validateIncident()

        assertEquals(1, currentCalls)
        assertEquals(1, validationCalls.size)
        assertEquals(ValidateIncidentRequest(x = freshGps.lon, y = freshGps.lat), validationCalls.single().second)
    }

    private fun sampleIncident() = IncidentDetailDto(
        id = 7,
        title = "Buraco na estrada",
        description = "Junto à ESTGA",
        x = -8.4437,
        y = 40.5744,
        dateIso8601 = "2026-12-20T14:00:00Z",
        isHidden = false,
        state = StateDto(1, IncidentStates.REPORTED, "#E08A00", "#FEF3C7"),
        reporterName = "Cidadão Autor",
        reporterId = 10,
        freguesia = FreguesiaDto("010121", "Águeda e Borralha", "Águeda e Borralha", "0101", "Águeda", "01", "Aveiro"),
        photos = emptyList(),
        categories = listOf(CategoryDto(2, "🕳️ Buraco na via pública", 1000)),
        validationsCount = 1,
        invalidationsCount = 0,
        interactionsCount = 4,
        assignedTechnicians = emptyList(),
        responses = emptyList(),
        forwardedEntities = listOf("Câmara Municipal de Águeda"),
    )
}
