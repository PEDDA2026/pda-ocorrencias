package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import ocorrencias.grupo2.pda.estga.users.UserRoles
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class IncidentDetailViewModelTest {

    private var userLocation: UserLocation? = UserLocation(latitude = 40.5744, longitude = -8.4437)
    private var currentUserId: Int? = 20
    private var currentUserRole: String? = UserRoles.CITIZEN
    private var incidentDto: IncidentDetailDto = sampleIncident()
    private var fixedNowMillis: Long = Instant.parse("2026-12-20T16:00:00Z").toEpochMilliseconds()

    private val validationCalls = mutableListOf<Pair<Int, ValidateIncidentRequest>>()
    private val invalidationCalls = mutableListOf<Pair<Int, ValidateIncidentRequest>>()
    private val interactionCalls = mutableListOf<Pair<Int, Boolean>>()

    private var validationResult: AppResult<ValidationsCountDto> = AppResult.Success(ValidationsCountDto(2))
    private var invalidationResult: AppResult<InvalidationsCountDto> = AppResult.Success(InvalidationsCountDto(3))
    private var interactionResult: AppResult<InteractionsCountDto> = AppResult.Success(InteractionsCountDto(5))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createVm() = IncidentDetailViewModel(
        incidentId = incidentDto.id,
        getIncident = { AppResult.Success(incidentDto) },
        submitValidation = { id, pos -> validationResult.also { validationCalls += id to pos } },
        submitInvalidation = { id, pos -> invalidationResult.also { invalidationCalls += id to pos } },
        submitInteraction = { id, relevant -> interactionResult.also { interactionCalls += id to relevant } },
        currentLocation = { userLocation },
        currentUserId = { currentUserId },
        currentUserRole = { currentUserRole },
        nowMillis = { fixedNowMillis },
    )

    @Test
    fun `citizen validates incident using current GPS coordinates and updates count`() {
        val vm = createVm()
        assertTrue(vm.uiState.value.canVote)

        vm.validateIncident()

        assertEquals(
            listOf(7 to ValidateIncidentRequest(x = -8.4437, y = 40.5744)),
            validationCalls,
        )
        assertEquals(2, vm.uiState.value.validationsCount)
        assertTrue(vm.uiState.value.userValidated)
        assertFalse(vm.uiState.value.userInvalidated)
        assertFalse(vm.uiState.value.canVote)
        assertEquals(ProximityStatus.ALREADY_VALIDATED, vm.uiState.value.proximityStatus)
        assertNotNull(vm.uiState.value.actionMessage)
        assertNull(vm.uiState.value.actionErrorMessage)
    }

    @Test
    fun `citizen invalidates incident using current GPS coordinates and updates count`() {
        val vm = createVm()

        vm.invalidateIncident()

        assertEquals(
            listOf(7 to ValidateIncidentRequest(x = -8.4437, y = 40.5744)),
            invalidationCalls,
        )
        assertEquals(3, vm.uiState.value.invalidationsCount)
        assertTrue(vm.uiState.value.userInvalidated)
        assertFalse(vm.uiState.value.userValidated)
        assertFalse(vm.uiState.value.canVote)
        assertEquals(ProximityStatus.ALREADY_INVALIDATED, vm.uiState.value.proximityStatus)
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
    fun `author cannot validate, invalidate or mark own incident as relevant`() {
        currentUserId = incidentDto.reporterId
        val vm = createVm()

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
    fun `toggleRelevant sends PUT then DELETE and updates count`() {
        val vm = createVm()

        vm.toggleRelevant()
        assertEquals(listOf(7 to true), interactionCalls)
        assertTrue(vm.uiState.value.userInteracted)
        assertEquals(5, vm.uiState.value.votesCount)

        interactionResult = AppResult.Success(InteractionsCountDto(4))
        vm.toggleRelevant()
        assertEquals(listOf(7 to true, 7 to false), interactionCalls)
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

        userLocation = UserLocation(latitude = 40.6000, longitude = -8.4437)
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
            state = StateDto(4, "FECHADA", "#6B6B6B", "#E5E7EB"),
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
            currentLocation = { userLocation },
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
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
            currentLocation = { userLocation },
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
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
            currentLocation = { userLocation },
            currentUserId = { currentUserId },
            currentUserRole = { currentUserRole },
            nowMillis = { fixedNowMillis },
        )

        assertFalse(vm.uiState.value.hasLoaded)
        assertEquals("Sem ligação ao servidor.", vm.uiState.value.errorMessage)

        vm.reload()

        assertEquals(2, attempts)
        assertTrue(vm.uiState.value.hasLoaded)
        assertNull(vm.uiState.value.errorMessage)
        assertEquals(incidentDto.title, vm.uiState.value.title)
    }

    private fun sampleIncident() = IncidentDetailDto(
        id = 7,
        title = "Buraco na estrada",
        description = "Junto à ESTGA",
        x = -8.4437,
        y = 40.5744,
        dateIso8601 = "2026-12-20T14:00:00Z",
        isHidden = false,
        state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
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
    )
}
