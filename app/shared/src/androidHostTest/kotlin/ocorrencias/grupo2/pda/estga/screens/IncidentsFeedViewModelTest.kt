package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.StateRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IncidentsFeedViewModelTest {

    private val reportedState = IncidentStateUi.fromDto(
        StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7")
    )

    private val sampleItem = IncidentFeedItem(
        id = 1,
        title = "Buraco no pavimento junto ao DETI",
        category = "🕳️ Buraco na via pública",
        state = reportedState,
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = 0,
        validationsCount = 2,
        likesCount = 1,
        minutesAgo = 15,
    )

    private val fakeStates = object : StateRepository {
        override suspend fun getStates(): List<IncidentStateUi> = listOf(reportedState)
    }

    @Test
    fun `loads incidents from repository and clears error`() = runTest {
        val repo = object : IncidentRepository {
            override suspend fun getIncidentsFeed(statesByCode: Map<String, IncidentStateUi>): List<IncidentFeedItem> =
                listOf(sampleItem)

            override suspend fun getIncidentsFeedResult(
                statesByCode: Map<String, IncidentStateUi>,
            ): AppResult<List<IncidentFeedItem>> = AppResult.Success(listOf(sampleItem))
        }

        val vm = IncidentsFeedViewModel(
            stateRepository = fakeStates,
            incidentRepository = repo,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertEquals(listOf(sampleItem), state.incidents)
            assertEquals(listOf(reportedState), state.availableStates)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `empty feed succeeds with empty list and no error`() = runTest {
        val repo = object : IncidentRepository {
            override suspend fun getIncidentsFeed(statesByCode: Map<String, IncidentStateUi>): List<IncidentFeedItem> =
                emptyList()

            override suspend fun getIncidentsFeedResult(
                statesByCode: Map<String, IncidentStateUi>,
            ): AppResult<List<IncidentFeedItem>> = AppResult.Success(emptyList())
        }

        val vm = IncidentsFeedViewModel(
            stateRepository = fakeStates,
            incidentRepository = repo,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertTrue(state.incidents.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `connection failure sets error message and retry recovers`() = runTest {
        var nextResult: AppResult<List<IncidentFeedItem>> = AppResult.NoConnection()
        val repo = object : IncidentRepository {
            override suspend fun getIncidentsFeed(statesByCode: Map<String, IncidentStateUi>): List<IncidentFeedItem> =
                emptyList()

            override suspend fun getIncidentsFeedResult(
                statesByCode: Map<String, IncidentStateUi>,
            ): AppResult<List<IncidentFeedItem>> = nextResult
        }

        val vm = IncidentsFeedViewModel(
            stateRepository = fakeStates,
            incidentRepository = repo,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals("Sem ligação ao servidor.", vm.uiState.value.errorMessage)
            assertTrue(vm.uiState.value.incidents.isEmpty())
            assertFalse(vm.uiState.value.isLoading)

            nextResult = AppResult.Success(listOf(sampleItem))
            vm.loadFeed()
            runCurrent()

            assertNull(vm.uiState.value.errorMessage)
            assertEquals(listOf(sampleItem), vm.uiState.value.incidents)
            assertFalse(vm.uiState.value.isLoading)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `server error surfaces returned error message`() = runTest {
        val repo = object : IncidentRepository {
            override suspend fun getIncidentsFeed(statesByCode: Map<String, IncidentStateUi>): List<IncidentFeedItem> =
                emptyList()

            override suspend fun getIncidentsFeedResult(
                statesByCode: Map<String, IncidentStateUi>,
            ): AppResult<List<IncidentFeedItem>> = AppResult.ServerFailure("Erro interno do servidor.")
        }

        val vm = IncidentsFeedViewModel(
            stateRepository = fakeStates,
            incidentRepository = repo,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals("Erro interno do servidor.", vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isLoading)
        } finally {
            vm.limpar()
        }
    }
}
