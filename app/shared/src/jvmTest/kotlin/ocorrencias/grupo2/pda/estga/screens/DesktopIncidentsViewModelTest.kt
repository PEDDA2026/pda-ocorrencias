package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminIncidentsViewModel
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.manager.DesktopManagerIncidentsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopIncidentsViewModelTest {

    private fun item(id: Int, stateCode: String) = IncidentFeedItem(
        id = id,
        title = "Ocorrência $id",
        category = "🕳️ Buraco na via pública",
        state = IncidentStateUi.fromDto(StateDto(id, stateCode, "#E08A00", "#FEF3C7")),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = 0,
        validationsCount = 0,
        likesCount = 0,
        minutesAgo = 10,
    )

    private fun repoReturning(
        provider: () -> AppResult<List<IncidentFeedItem>>,
    ) = object : IncidentRepository {
        override suspend fun getIncidentsFeed(statesByCode: Map<String, IncidentStateUi>): List<IncidentFeedItem> =
            when (val r = provider()) {
                is AppResult.Success -> r.data
                is AppResult.Error -> emptyList()
            }

        override suspend fun getIncidentsFeedResult(
            statesByCode: Map<String, IncidentStateUi>,
        ): AppResult<List<IncidentFeedItem>> = provider()
    }

    @Test
    fun `manager view model loads real incidents and computes accented state counts`() = runTest {
        val items = listOf(
            item(1, "REPORTADA"),
            item(2, "TÉCNICO ATRIBUÍDO"),
            item(3, "EM ANÁLISE"),
            item(4, "FECHADA"),
        )
        val vm = DesktopManagerIncidentsViewModel(
            incidentRepository = repoReturning { AppResult.Success(items) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertEquals(items, state.incidents)
            assertEquals(2, state.countPorTratar)
            assertEquals(1, state.countEmAnalise)
            assertEquals(1, state.countResolvidas)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `manager view model keeps empty list instead of falling back to mocks`() = runTest {
        val vm = DesktopManagerIncidentsViewModel(
            incidentRepository = repoReturning { AppResult.Success(emptyList()) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertTrue(state.incidents.isEmpty())
            assertEquals(0, state.countPorTratar)
            assertEquals(0, state.countEmAnalise)
            assertEquals(0, state.countResolvidas)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `manager view model surfaces connection error and recovers on retry`() = runTest {
        var nextResult: AppResult<List<IncidentFeedItem>> = AppResult.NoConnection()
        val vm = DesktopManagerIncidentsViewModel(
            incidentRepository = repoReturning { nextResult },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals("Sem ligação ao servidor.", vm.uiState.value.errorMessage)
            assertTrue(vm.uiState.value.incidents.isEmpty())

            val loaded = listOf(item(1, "REPORTADA"))
            nextResult = AppResult.Success(loaded)
            vm.loadData()
            runCurrent()

            assertNull(vm.uiState.value.errorMessage)
            assertEquals(loaded, vm.uiState.value.incidents)
            assertEquals(1, vm.uiState.value.countPorTratar)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `admin view model loads real incidents selects item and never uses mocks on empty or error`() = runTest {
        val loaded = listOf(item(10, "REPORTADA"), item(11, "FECHADA"))
        var nextResult: AppResult<List<IncidentFeedItem>> = AppResult.Rejected("Erro ao carregar.", 500)
        val vm = DesktopAdminIncidentsViewModel(
            incidentRepository = repoReturning { nextResult },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals("Erro ao carregar.", vm.uiState.value.errorMessage)
            assertTrue(vm.uiState.value.incidents.isEmpty())

            nextResult = AppResult.Success(loaded)
            vm.loadData()
            runCurrent()

            assertNull(vm.uiState.value.errorMessage)
            assertEquals(loaded, vm.uiState.value.incidents)

            vm.onIncidentSelected(loaded.first())
            assertEquals(loaded.first(), vm.uiState.value.selectedIncident)

            nextResult = AppResult.Success(emptyList())
            vm.loadData()
            runCurrent()

            assertTrue(vm.uiState.value.incidents.isEmpty())
            assertNull(vm.uiState.value.selectedIncident)
        } finally {
            vm.limpar()
        }
    }
}
