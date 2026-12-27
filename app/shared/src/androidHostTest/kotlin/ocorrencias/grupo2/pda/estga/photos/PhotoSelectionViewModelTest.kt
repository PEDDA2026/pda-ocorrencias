package ocorrencias.grupo2.pda.estga.photos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentViewModel
import ocorrencias.grupo2.pda.estga.technician.TechResponseViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoSelectionViewModelTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun fakePhoto(index: Int): LocalPhoto = LocalPhoto(
        bytes = byteArrayOf(index.toByte()),
        mimeType = JPEG_MIME_TYPE,
        fileName = "photo_$index.jpg",
    )

    @Test
    fun reportIncidentViewModelAllowsFivePlusOneAndBlocksSeventh() {
        val viewModel = ReportIncidentViewModel(
            listCategories = { AppResult.Success(emptyList()) },
            currentLocation = { LocationResult.NoSignal },
            createIncident = { _, _ -> AppResult.NoConnection() },
            saveForLater = { _, _ -> false },
        )
        try {
            viewModel.addPhotos((1..5).map(::fakePhoto))
            assertEquals(5, viewModel.uiState.value.photos.size)
            assertEquals(1, remainingPhotoSlots(viewModel.uiState.value.photos.size))

            // 5 chosen + 1 allowed = 6
            viewModel.addPhoto(fakePhoto(6))
            assertEquals(6, viewModel.uiState.value.photos.size)
            assertEquals(0, remainingPhotoSlots(viewModel.uiState.value.photos.size))

            // 7th photo is blocked
            viewModel.addPhoto(fakePhoto(7))
            assertEquals(6, viewModel.uiState.value.photos.size)
            assertEquals("photo_6.jpg", viewModel.uiState.value.photos.last().fileName)

            // Removing frees a slot so a new photo can be added
            viewModel.removePhotoAt(2)
            assertEquals(5, viewModel.uiState.value.photos.size)
            viewModel.addPhoto(fakePhoto(8))
            assertEquals(6, viewModel.uiState.value.photos.size)
            assertEquals("photo_8.jpg", viewModel.uiState.value.photos.last().fileName)

            // Out-of-bounds removal is ignored
            viewModel.removePhotoAt(-1)
            viewModel.removePhotoAt(99)
            assertEquals(6, viewModel.uiState.value.photos.size)
        } finally {
            viewModel.limpar()
        }
    }

    @Test
    fun techResponseViewModelTruncatesOverflowAndEnforcesMaxSix() {
        val viewModel = TechResponseViewModel(
            sendResponse = { _, _ -> AppResult.NoConnection() },
            saveForLater = { _, _ -> false },
        )
        try {
            viewModel.addPhotos((1..4).map(::fakePhoto))
            assertEquals(4, viewModel.uiState.value.photos.size)

            // Adding 4 more keeps only the first 2 to reach 6
            viewModel.addPhotos((5..8).map(::fakePhoto))
            assertEquals(6, viewModel.uiState.value.photos.size)
            assertEquals(listOf("photo_1.jpg", "photo_2.jpg", "photo_3.jpg", "photo_4.jpg", "photo_5.jpg", "photo_6.jpg"),
                viewModel.uiState.value.photos.map { it.fileName })

            // Further single additions are blocked
            viewModel.addPhoto(fakePhoto(9))
            assertEquals(6, viewModel.uiState.value.photos.size)

            // Removing an item updates list accurately
            viewModel.removePhotoAt(0)
            assertEquals(5, viewModel.uiState.value.photos.size)
            assertEquals("photo_2.jpg", viewModel.uiState.value.photos.first().fileName)
        } finally {
            viewModel.limpar()
        }
    }
}
