package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentResponse
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReportIncidentViewModelTest {

    private val sent = mutableListOf<Pair<CreateIncidentRequest, List<LocalPhoto>>>()
    private val saved = mutableListOf<Pair<CreateIncidentRequest, List<LocalPhoto>>>()
    private var location: LocationResult = LocationResult.Success(Coordinate(lat = 40.6, lon = -8.6))
    private var result: AppResult<CreateIncidentResponse> = AppResult.Success(CreateIncidentResponse(42))
    private var canSave = true
    private val photo = LocalPhoto(byteArrayOf(1), "image/jpeg")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun filledForm() = ReportIncidentViewModel(
        listCategories = { AppResult.Success(listOf(CategoryDto(3, "Inundação", 1000))) },
        currentLocation = { location },
        createIncident = { request, photos -> result.also { sent += request to photos } },
        saveForLater = { request, photos -> canSave.also { saved += request to photos } },
    ).apply {
        onTitleChanged("  Buraco na estrada ")
        onDescriptionChanged("Junto à passadeira")
        onCategoryToggled(uiState.value.categories.single().id)
        addPhoto(photo)
    }

    @Test
    fun `form is sent with the current location`() {
        val form = filledForm()

        form.reportIncident()

        val (request, photos) = sent.single()
        assertEquals(
            CreateIncidentRequest("Buraco na estrada", "Junto à passadeira", -8.6, 40.6, listOf(3), request.clientId),
            request,
        )
        assertNotNull(request.clientId)
        assertEquals(listOf(photo), photos)
        assertTrue(form.uiState.value.submitted)
        assertFalse(form.uiState.value.savedForLater)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `without connection the same request is saved for later`() {
        result = AppResult.NoConnection()
        val form = filledForm()

        form.reportIncident()

        assertEquals(sent, saved)
        assertTrue(form.uiState.value.submitted)
        assertTrue(form.uiState.value.savedForLater)
    }

    @Test
    fun `request that cannot be saved shows the connection error`() {
        result = AppResult.NoConnection()
        canSave = false
        val form = filledForm()

        form.reportIncident()

        assertFalse(form.uiState.value.submitted)
        assertEquals(AppResult.NoConnection().message, form.uiState.value.errorMessage)
    }

    @Test
    fun `server errors show their message, are not saved and can be retried with the same id`() {
        val form = filledForm()
        for (error in listOf(AppResult.Rejected("Fora de Portugal.", 400), AppResult.ServerFailure(statusCode = 500))) {
            result = error
            form.reportIncident()
            assertEquals(error.message, form.uiState.value.errorMessage)
            assertFalse(form.uiState.value.submitted)
        }

        result = AppResult.Success(CreateIncidentResponse(42))
        form.reportIncident()

        assertTrue(form.uiState.value.submitted)
        assertNull(form.uiState.value.errorMessage)
        assertTrue(saved.isEmpty())
        assertEquals(1, sent.map { it.first.clientId }.distinct().size)
    }

    @Test
    fun `invalid form or missing location sends nothing`() {
        val form = filledForm()
        form.onTitleChanged("abc")
        form.reportIncident()
        assertNotNull(form.uiState.value.errorMessage)

        form.onTitleChanged("Buraco na estrada")
        location = LocationResult.NoSignal
        form.reportIncident()
        assertEquals(LocationResult.NO_SIGNAL_MESSAGE, form.uiState.value.errorMessage)

        assertFalse(form.uiState.value.submitted)
        assertTrue(sent.isEmpty() && saved.isEmpty())
    }

    @Test
    fun `distinct location failures show distinct messages and do not submit`() {
        val cases = listOf(
            LocationResult.PermissionDenied to LocationResult.PERMISSION_DENIED_MESSAGE,
            LocationResult.PrecisePermissionRequired to LocationResult.PRECISE_PERMISSION_REQUIRED_MESSAGE,
            LocationResult.LocationDisabled to LocationResult.LOCATION_DISABLED_MESSAGE,
            LocationResult.NoSignal to LocationResult.NO_SIGNAL_MESSAGE,
        )

        for ((failure, expectedMessage) in cases) {
            location = failure
            val form = filledForm()

            form.reportIncident()

            assertFalse(form.uiState.value.submitted)
            assertEquals(expectedMessage, form.uiState.value.errorMessage)
        }
        assertTrue(sent.isEmpty() && saved.isEmpty())
    }
}
