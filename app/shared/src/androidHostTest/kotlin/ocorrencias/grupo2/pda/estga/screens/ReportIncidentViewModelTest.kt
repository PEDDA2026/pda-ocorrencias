package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentResponse
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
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

    private val categories = listOf(
        CategoryDto(3, "Inundação", 1000),
        CategoryDto(5, "Buraco", 500),
        CategoryDto(8, "Árvore caída", 500),
    )
    private val reported = IncidentDetailDto(
        id = 7,
        title = "Buraco na estrada",
        description = "Junto à passadeira\n",
        x = -8.6,
        y = 40.6,
        dateIso8601 = "2026-12-20T14:00:00Z",
        isHidden = false,
        state = StateDto(1, "REPORTADA", null, null),
        reporterName = "Autor",
        reporterId = 10,
        freguesia = null,
        photos = emptyList(),
        categories = categories.take(2),
        validationsCount = 0,
        invalidationsCount = 0,
        interactionsCount = 0,
        assignedTechnicians = emptyList(),
        responses = emptyList(),
    )
    private var categoriesResult: AppResult<List<CategoryDto>> = AppResult.Success(categories)
    private var incidentResult: AppResult<IncidentDetailDto> = AppResult.Success(reported)
    private var updateResult: AppResult<Unit> = AppResult.Success(Unit)
    private val updates = mutableListOf<UpdateIncidentRequest>()
    private var changes = 0

    // Ao editar, não há localização, criação nem fila.
    private val forbiddenCalls = mutableListOf<String>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        assertEquals(emptyList(), forbiddenCalls)
    }

    private fun editForm(
        listCategories: suspend () -> AppResult<List<CategoryDto>> = { categoriesResult },
        loadIncident: suspend () -> AppResult<IncidentDetailDto> = { incidentResult },
        updateIncident: suspend (UpdateIncidentRequest) -> AppResult<Unit> = { request ->
            updateResult.also { updates += request }
        },
    ) = ReportIncidentViewModel(
        listCategories = listCategories,
        currentLocation = { location.also { forbiddenCalls += "currentLocation" } },
        createIncident = { _, _ -> result.also { forbiddenCalls += "createIncident" } },
        saveForLater = { _, _ -> canSave.also { forbiddenCalls += "saveForLater" } },
        edit = IncidentEdit(loadIncident, updateIncident, onIncidentChanged = { changes++ }),
    )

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

    @Test
    fun `can submit only with a valid title and at least one category`() {
        location = LocationResult.NoSignal
        val form = ReportIncidentViewModel(
            listCategories = { categoriesResult },
            currentLocation = { location },
            createIncident = { _, _ -> result },
            saveForLater = { _, _ -> canSave },
        )
        assertFalse(form.uiState.value.canSubmit)
        assertFalse(form.uiState.value.showsTitleError)

        form.onTitleChanged("Buraco")
        assertFalse(form.uiState.value.canSubmit)

        form.onTitleChanged("")
        form.onCategoryToggled(3)
        assertFalse(form.uiState.value.canSubmit)

        for (title in listOf("abcd", "   abcd   ", "a".repeat(151))) {
            form.onTitleChanged(title)
            assertFalse(form.uiState.value.canSubmit, title)
            assertTrue(form.uiState.value.showsTitleError, title)
        }
        for (title in listOf("abcde", "a".repeat(150))) {
            form.onTitleChanged(title)
            assertTrue(form.uiState.value.canSubmit, title)
            assertFalse(form.uiState.value.showsTitleError, title)
        }
    }

    @Test
    fun `cannot submit while sending nor after being sent`() {
        val answer = CompletableDeferred<AppResult<CreateIncidentResponse>>()
        val form = ReportIncidentViewModel(
            listCategories = { categoriesResult },
            currentLocation = { location },
            createIncident = { _, _ -> answer.await() },
            saveForLater = { _, _ -> canSave },
        )
        form.onTitleChanged("Buraco na estrada")
        form.onCategoryToggled(3)

        form.reportIncident()
        assertFalse(form.uiState.value.canSubmit)

        answer.complete(AppResult.Success(CreateIncidentResponse(42)))
        assertTrue(form.uiState.value.submitted)
        assertFalse(form.uiState.value.canSubmit)
    }

    @Test
    fun `editing opens filled with the incident and is not ready before it loads`() {
        val answer = CompletableDeferred<AppResult<IncidentDetailDto>>()
        val form = editForm(loadIncident = { answer.await() })

        assertTrue(form.uiState.value.isEditing)
        assertFalse(form.uiState.value.isReady)
        assertFalse(form.uiState.value.canSubmit)

        answer.complete(AppResult.Success(reported))

        val state = form.uiState.value
        assertTrue(state.isReady)
        assertTrue(state.canSubmit)
        assertEquals("Buraco na estrada", state.title)
        assertEquals("Junto à passadeira\n", state.description)
        assertEquals(setOf(3, 5), state.selectedCategoryIds)
    }

    @Test
    fun `categories that arrive after the incident keep the selection`() {
        val answer = CompletableDeferred<AppResult<List<CategoryDto>>>()
        val form = editForm(listCategories = { answer.await() })

        answer.complete(AppResult.Success(categories))

        assertEquals(3, form.uiState.value.categories.size)
        assertEquals(setOf(3, 5), form.uiState.value.selectedCategoryIds)
    }

    @Test
    fun `failed categories still allow saving the title`() {
        categoriesResult = AppResult.ServerFailure()
        val form = editForm()

        form.onTitleChanged("Buraco muito fundo")
        form.saveChanges()

        assertEquals(listOf(UpdateIncidentRequest(title = "Buraco muito fundo")), updates)
        assertTrue(form.uiState.value.submitted)
    }

    @Test
    fun `retrying the categories clears their error`() {
        categoriesResult = AppResult.ServerFailure()
        val form = editForm()
        assertNotNull(form.uiState.value.errorMessage)

        categoriesResult = AppResult.Success(categories)
        form.loadCategories()

        assertNull(form.uiState.value.errorMessage)
        assertEquals(3, form.uiState.value.categories.size)
    }

    @Test
    fun `incident that fails to load shows the error and can be loaded again`() {
        incidentResult = AppResult.NoConnection()
        val form = editForm()
        assertEquals(AppResult.NoConnection().message, form.uiState.value.loadErrorMessage)
        assertFalse(form.uiState.value.isReady)

        incidentResult = AppResult.Success(reported)
        form.loadIncident()

        assertNull(form.uiState.value.loadErrorMessage)
        assertTrue(form.uiState.value.isReady)
        assertEquals("Buraco na estrada", form.uiState.value.title)
    }

    @Test
    fun `only the changed field is sent`() {
        val cases = listOf<Pair<ReportIncidentViewModel.() -> Unit, UpdateIncidentRequest>>(
            Pair({ onTitleChanged("  Buraco muito fundo ") }, UpdateIncidentRequest(title = "Buraco muito fundo")),
            Pair({ onDescriptionChanged("Na rotunda ") }, UpdateIncidentRequest(description = "Na rotunda")),
            Pair({ onDescriptionChanged("") }, UpdateIncidentRequest(description = "")),
            Pair({ onCategoryToggled(5) }, UpdateIncidentRequest(categoryIds = listOf(3))),
        )

        for ((change, expected) in cases) {
            updates.clear()
            val form = editForm()

            form.change()
            form.saveChanges()

            assertEquals(listOf(expected), updates)
        }
    }

    @Test
    fun `saving without changes closes without a request`() {
        val form = editForm()
        form.onCategoryToggled(3)
        form.onCategoryToggled(3)

        form.saveChanges()

        assertTrue(form.uiState.value.submitted)
        assertTrue(updates.isEmpty())
        assertEquals(0, changes)
    }

    @Test
    fun `saved changes are announced once`() {
        val form = editForm()
        form.onTitleChanged("Buraco muito fundo")

        form.saveChanges()
        form.saveChanges()

        assertTrue(form.uiState.value.submitted)
        assertEquals(1, updates.size)
        assertEquals(1, changes)
    }

    @Test
    fun `rejected edit shows the server message, keeps the text and is announced`() {
        updateResult = AppResult.Rejected("A ocorrência já não pode ser editada.", 409)
        val form = editForm()
        form.onTitleChanged("Buraco muito fundo")

        form.saveChanges()

        assertEquals("A ocorrência já não pode ser editada.", form.uiState.value.errorMessage)
        assertEquals("Buraco muito fundo", form.uiState.value.title)
        assertFalse(form.uiState.value.submitted)
        assertEquals(1, changes)
    }

    @Test
    fun `edit without connection or with server failure can be repeated`() {
        for (error in listOf(AppResult.NoConnection(), AppResult.ServerFailure(statusCode = 500))) {
            updates.clear()
            changes = 0
            updateResult = error
            val form = editForm()
            form.onTitleChanged("Buraco muito fundo")

            form.saveChanges()

            assertEquals(error.message, form.uiState.value.errorMessage)
            assertEquals("Buraco muito fundo", form.uiState.value.title)
            assertFalse(form.uiState.value.submitted)
            assertEquals(0, changes)

            updateResult = AppResult.Success(Unit)
            form.saveChanges()

            assertTrue(form.uiState.value.submitted)
            assertEquals(List(2) { UpdateIncidentRequest(title = "Buraco muito fundo") }, updates)
        }
    }

    @Test
    fun `saving twice while the first is pending sends one request`() {
        val answer = CompletableDeferred<AppResult<Unit>>()
        val form = editForm(updateIncident = { request -> updates += request; answer.await() })
        form.onTitleChanged("Buraco muito fundo")

        form.saveChanges()
        form.saveChanges()
        answer.complete(AppResult.Success(Unit))

        assertEquals(1, updates.size)
        assertEquals(1, changes)
    }
}
