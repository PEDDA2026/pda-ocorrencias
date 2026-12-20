package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminIncidentsViewModel
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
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

    private fun managedIncident(
        id: Int,
        stateCode: String = "REPORTADA",
        isHidden: Boolean = false,
        invalidationsCount: Int = 0,
    ) = ManagedIncidentDto(
        incident = IncidentSummaryDto(
            id = id,
            title = "Ocorrência $id",
            category = "Buraco na via",
            state = StateDto(id, stateCode, "#E08A00", "#FEF3C7"),
            freguesiaName = "Glória e Vera Cruz",
            concelhoName = "Aveiro",
            distanceMeters = 0,
            validationsCount = 2,
            interactionsCount = 1,
            dateIso8601 = "2026-04-01T10:00:00Z",
            isHidden = isHidden,
            photos = emptyList(),
        ),
        invalidationsCount = invalidationsCount,
    )

    private fun incidentDetail(id: Int, isHidden: Boolean = false) = IncidentDetailDto(
        id = id,
        title = "Ocorrência $id",
        description = "Descrição detalhada $id",
        x = -8.65,
        y = 40.64,
        dateIso8601 = "2026-04-01T10:00:00Z",
        isHidden = isHidden,
        state = StateDto(id, "REPORTADA", "#E08A00", "#FEF3C7"),
        reporterName = "Cidadão Teste",
        reporterId = 2,
        freguesia = null,
        photos = emptyList(),
        categories = emptyList(),
        validationsCount = 2,
        invalidationsCount = 1,
        interactionsCount = 1,
        assignedTechnicians = emptyList(),
        responses = emptyList(),
    )

    private fun <T> pageOf(items: List<T>) = Page(
        items = items,
        total = items.size.toLong(),
        page = 1,
        pageSize = 50,
        hasMore = false,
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
    fun `admin view model loads moderation incidents filters loads detail and removes or restores`() = runTest {
        val loaded = listOf(
            managedIncident(10, "REPORTADA", isHidden = false, invalidationsCount = 3),
            managedIncident(11, "FECHADA", isHidden = true, invalidationsCount = 0),
        )
        var nextResult: AppResult<Page<ManagedIncidentDto>> = AppResult.Rejected("Erro ao carregar.", 500)
        var lastFilterArgs: Triple<String?, Boolean?, Boolean>? = null
        val removedIds = mutableListOf<Int>()
        val restoredIds = mutableListOf<Int>()

        val vm = DesktopAdminIncidentsViewModel(
            listIncidents = { q, removed, flagged ->
                lastFilterArgs = Triple(q, removed, flagged)
                nextResult
            },
            getIncidentDetail = { id -> AppResult.Success(incidentDetail(id)) },
            removeIncident = { id ->
                removedIds += id
                AppResult.Success(Unit)
            },
            restoreIncident = { id ->
                restoredIds += id
                AppResult.Success(Unit)
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals("Erro ao carregar.", vm.uiState.value.errorMessage)
            assertTrue(vm.uiState.value.incidents.isEmpty())

            nextResult = AppResult.Success(pageOf(loaded))
            vm.loadData()
            runCurrent()

            assertNull(vm.uiState.value.errorMessage)
            assertEquals(2, vm.uiState.value.incidents.size)
            assertEquals(3, vm.uiState.value.incidents.first().invalidationsCount)

            val first = vm.uiState.value.incidents.first()
            vm.onIncidentSelected(first)
            runCurrent()
            assertEquals(10, vm.uiState.value.selectedIncident?.id)
            assertEquals("Descrição detalhada 10", vm.uiState.value.selectedDetail?.description)

            vm.onFlaggedToggled()
            runCurrent()
            assertEquals(Triple(null, null, true), lastFilterArgs)

            vm.onRemovedFilterChanged(true)
            runCurrent()
            assertEquals(Triple(null, true, true), lastFilterArgs)

            vm.onFlaggedToggled()
            runCurrent()
            assertEquals(Triple(null, true, false), lastFilterArgs)

            vm.onRemoveIncidentClick(first)
            runCurrent()
            assertEquals(listOf(10), removedIds)
            assertEquals("Ocorrência #10 removida.", vm.uiState.value.actionMessage)

            val hidden = vm.uiState.value.incidents[1]
            vm.onRestoreIncidentClick(hidden)
            runCurrent()
            assertEquals(listOf(11), restoredIds)
            assertEquals("Ocorrência #11 reposta.", vm.uiState.value.actionMessage)

            nextResult = AppResult.Success(pageOf(emptyList()))
            vm.loadData()
            runCurrent()

            assertTrue(vm.uiState.value.incidents.isEmpty())
            assertNull(vm.uiState.value.selectedIncident)
            assertNull(vm.uiState.value.selectedDetail)
        } finally {
            vm.limpar()
        }
    }
}
