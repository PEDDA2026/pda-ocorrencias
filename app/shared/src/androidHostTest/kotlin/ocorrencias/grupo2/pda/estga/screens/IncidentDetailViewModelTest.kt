package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import ocorrencias.grupo2.pda.estga.api.AppResult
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

@OptIn(ExperimentalCoroutinesApi::class)
class IncidentDetailViewModelTest {

    private var userLocation: UserLocation? = UserLocation(latitude = 40.5744, longitude = -8.4437)
    private var currentUserId: Int? = 20
    private var currentUserRole: String? = UserRoles.CITIZEN
    private var incidentDto: IncidentDetailDto = sampleIncident()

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
        assertEquals("Já invalidaste esta ocorrência.", vm.uiState.value.distanceText)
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
