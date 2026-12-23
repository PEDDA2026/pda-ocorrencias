package ocorrencias.grupo2.pda.estga.technician

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TechResponseViewModelTest {

    private val sent = mutableListOf<Pair<CreateResponseRequest, List<LocalPhoto>>>()
    private val saved = mutableListOf<Pair<CreateResponseRequest, List<LocalPhoto>>>()
    private var result: AppResult<CreateResponseResponse> = AppResult.Success(CreateResponseResponse(42))
    private var canSave = true
    private var saveGate: CompletableDeferred<Unit>? = null
    private val photo = LocalPhoto(byteArrayOf(1), "image/jpeg")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun emptyForm() = TechResponseViewModel(
        sendResponse = { request, photos -> result.also { sent += request to photos } },
        saveForLater = { request, photos ->
            saved += request to photos
            saveGate?.await()
            canSave
        },
    )

    private fun filledForm() = emptyForm().apply {
        onResponseTextChanged("  Buraco tapado. ")
        addPhoto(photo)
    }

    @Test
    fun `form starts empty`() {
        assertEquals(TechResponseState(), emptyForm().uiState.value)
    }

    @Test
    fun `blank response is neither sent nor saved`() {
        val form = emptyForm()
        form.onResponseTextChanged("   ")

        form.submit()

        assertEquals(TechResponseViewModel.EMPTY_TEXT_MESSAGE, form.uiState.value.errorMessage)
        assertFalse(form.uiState.value.submitted)
        assertTrue(sent.isEmpty() && saved.isEmpty())
    }

    @Test
    fun `response is sent with trimmed text and photos`() {
        val form = filledForm()

        form.submit()

        val (request, photos) = sent.single()
        assertEquals("Buraco tapado.", request.description)
        assertNotNull(request.clientId)
        assertEquals(listOf(photo), photos)
        assertTrue(form.uiState.value.submitted)
        assertFalse(form.uiState.value.savedForLater)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `without connection the same request is saved once even with two taps`() {
        result = AppResult.NoConnection()
        val gate = CompletableDeferred<Unit>()
        saveGate = gate
        val form = filledForm()

        form.submit()
        form.submit()
        gate.complete(Unit)
        form.submit()

        assertEquals(1, saved.size)
        assertEquals(sent, saved)
        assertTrue(form.uiState.value.submitted)
        assertTrue(form.uiState.value.savedForLater)
    }

    @Test
    fun `request that cannot be saved shows the connection error`() {
        result = AppResult.NoConnection()
        canSave = false
        val form = filledForm()

        form.submit()

        assertFalse(form.uiState.value.submitted)
        assertEquals(AppResult.NoConnection().message, form.uiState.value.errorMessage)
    }

    @Test
    fun `server errors show their message, are not saved and can be retried with the same id`() {
        val form = filledForm()
        val errors = listOf(AppResult.Rejected("Ocorrência fechada.", 409), AppResult.ServerFailure(statusCode = 500))
        for (error in errors) {
            result = error
            form.submit()
            assertEquals(error.message, form.uiState.value.errorMessage)
            assertFalse(form.uiState.value.submitted)
        }

        result = AppResult.Success(CreateResponseResponse(42))
        form.submit()

        assertTrue(form.uiState.value.submitted)
        assertNull(form.uiState.value.errorMessage)
        assertTrue(saved.isEmpty())
        assertEquals(1, sent.map { it.first.clientId }.distinct().size)
    }

    @Test
    fun `different forms use different ids`() {
        filledForm().submit()
        filledForm().submit()

        assertNotEquals(sent[0].first.clientId, sent[1].first.clientId)
    }
}
