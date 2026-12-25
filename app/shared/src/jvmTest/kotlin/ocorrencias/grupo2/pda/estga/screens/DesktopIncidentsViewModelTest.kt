package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.admin.DesktopAdminIncidentsViewModel
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AssignedTechnicianDto
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansCountsDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateCountDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.manager.DesktopManagerIncidentsViewModel
import ocorrencias.grupo2.pda.estga.manager.managerIncidentActions
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopIncidentsViewModelTest {

    private fun incidentSummary(
        id: Int,
        stateCode: String = "REPORTADA",
        isHidden: Boolean = false,
        x: Double = -8.65,
        y: Double = 40.64,
        dateIso8601: String = "2026-04-01T10:00:00Z",
    ) = IncidentSummaryDto(
        id = id,
        title = "Ocorrência $id",
        category = "Buraco na via",
        state = StateDto(id, stateCode, "#E08A00", "#FEF3C7"),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = 0,
        validationsCount = 2,
        interactionsCount = 1,
        dateIso8601 = dateIso8601,
        isHidden = isHidden,
        photos = emptyList(),
        x = x,
        y = y,
    )

    private fun managedIncident(
        id: Int,
        stateCode: String = "REPORTADA",
        isHidden: Boolean = false,
        invalidationsCount: Int = 0,
        isPossibleFalseReport: Boolean = false,
    ) = ManagedIncidentDto(
        incident = incidentSummary(id, stateCode, isHidden),
        invalidationsCount = invalidationsCount,
        isPossibleFalseReport = isPossibleFalseReport,
    )

    private fun incidentDetail(
        id: Int,
        stateCode: String = "REPORTADA",
        isHidden: Boolean = false,
    ) = IncidentDetailDto(
        id = id,
        title = "Ocorrência $id",
        description = "Descrição detalhada $id",
        x = -8.65,
        y = 40.64,
        dateIso8601 = "2026-04-01T10:00:00Z",
        isHidden = isHidden,
        state = StateDto(id, stateCode, "#E08A00", "#FEF3C7"),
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

    private fun entityPage(
        items: List<IncidentSummaryDto>,
        counts: List<StateCountDto> = emptyList(),
    ) = EntityIncidentsPageDto(
        page = pageOf(items),
        counts = counts,
    )

    private fun techniciansPage(items: List<EntityTechnicianSummaryDto> = emptyList()) = EntityTechniciansPageDto(
        page = pageOf(items),
        counts = EntityTechniciansCountsDto(
            total = items.size.toLong(),
            available = items.count { !it.inField }.toLong(),
            inField = items.count { it.inField }.toLong(),
        ),
    )

    @Test
    fun `manager view model loads entity incidents, server counts, filters, transitions and responds`() = runTest {
        val summaries = listOf(
            incidentSummary(1, "REPORTADA"),
            incidentSummary(2, "TÉCNICO ATRIBUÍDO"),
            incidentSummary(3, "EM ANÁLISE"),
            incidentSummary(4, "FECHADA"),
        )
        val counts = listOf(
            StateCountDto("REPORTADA", 1),
            StateCountDto("TÉCNICO ATRIBUÍDO", 1),
            StateCountDto("EM ANÁLISE", 1),
            StateCountDto("FECHADA", 1),
        )
        val states = listOf(
            StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
            StateDto(2, "TÉCNICO ATRIBUÍDO", "#2563EB", "#DBEAFE"),
            StateDto(3, "EM ANÁLISE", "#7C3AED", "#EDE9FE"),
            StateDto(4, "FECHADA", "#16A34A", "#DCFCE7"),
        )
        val categories = listOf(CategoryDto(10, "Iluminação", 100))
        val techs = listOf(EntityTechnicianSummaryDto(50, "João Técnico", "joao@pda.pt", false, 0, 0))

        val filterCalls = mutableListOf<IncidentFilter>()
        val transitions = mutableListOf<Pair<Int, TransitionIncidentRequest>>()
        val unassignments = mutableListOf<Pair<Int, Int>>()
        val responses = mutableListOf<Pair<Int, CreateResponseRequest>>()

        val vm = DesktopManagerIncidentsViewModel(
            getEntityIncidents = { filter ->
                filterCalls += filter
                AppResult.Success(entityPage(summaries, counts))
            },
            getIncidentDetail = { id -> AppResult.Success(incidentDetail(id)) },
            listStates = { AppResult.Success(states) },
            listCategories = { AppResult.Success(categories) },
            listTechnicians = { AppResult.Success(techniciansPage(techs)) },
            transitionIncident = { id, req ->
                transitions += id to req
                AppResult.Success(Unit)
            },
            unassignTechnician = { incidentId, technicianId ->
                unassignments += incidentId to technicianId
                AppResult.Success(Unit)
            },
            createResponse = { id, req ->
                responses += id to req
                AppResult.Success(CreateResponseResponse(id = 900))
            },
            entityName = "Câmara Municipal de Aveiro",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertEquals(4, state.incidents.size)
            assertEquals(4L, state.countTotal)
            assertEquals(2L, state.countPorTratar)
            assertEquals(1L, state.countEmAnalise)
            assertEquals(1L, state.countResolvidas)
            assertEquals(50, state.selectedTechnicianIdToAssign)
            assertEquals(states, state.states)
            assertEquals(categories, state.categories)

            // Filter by state, category and withoutTechnician
            vm.onStateSelected(1)
            runCurrent()
            assertEquals(1, filterCalls.last().stateId)

            vm.onCategorySelected(10)
            runCurrent()
            assertEquals(10, filterCalls.last().categoryId)

            vm.onToggleWithoutTechnician()
            runCurrent()
            assertEquals(true, filterCalls.last().withoutTechnician)

            // Select an incident, load detail, assign, unassign, close & respond
            val first = vm.uiState.value.incidents.first()
            vm.onIncidentSelected(first)
            runCurrent()
            assertEquals("Descrição detalhada 1", vm.uiState.value.selectedDetail?.description)

            vm.onAssignTechnicianClick()
            runCurrent()
            assertEquals(
                1 to TransitionIncidentRequest(IncidentStates.ASSIGNED_TECHNICIAN, technicianId = 50),
                transitions.last(),
            )
            assertEquals("Técnico atribuído à ocorrência #1.", vm.uiState.value.actionMessage)

            vm.onUnassignTechnicianClick(50)
            runCurrent()
            assertEquals(listOf(1 to 50), unassignments)
            assertEquals("Técnico removido da ocorrência #1.", vm.uiState.value.actionMessage)

            vm.onCloseIncidentClick()
            runCurrent()
            assertEquals(1 to TransitionIncidentRequest(IncidentStates.CLOSED), transitions.last())
            assertEquals("Ocorrência #1 fechada.", vm.uiState.value.actionMessage)

            vm.onResponseTextChanged("Equipa no local.")
            vm.onSendResponseClick()
            runCurrent()
            val (respIncidentId, respReq) = responses.single()
            assertEquals(1, respIncidentId)
            assertEquals("Equipa no local.", respReq.description)
            assertNotNull(UUID.fromString(respReq.clientId))
            assertEquals("", vm.uiState.value.responseText)
            assertEquals("Resposta enviada com sucesso.", vm.uiState.value.actionMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `manager view model keeps empty list instead of falling back to mocks`() = runTest {
        val vm = DesktopManagerIncidentsViewModel(
            getEntityIncidents = { AppResult.Success(entityPage(emptyList(), emptyList())) },
            getIncidentDetail = { AppResult.NoConnection() },
            listStates = { AppResult.Success(emptyList()) },
            listCategories = { AppResult.Success(emptyList()) },
            listTechnicians = { AppResult.Success(techniciansPage()) },
            transitionIncident = { _, _ -> AppResult.Success(Unit) },
            createResponse = { _, _ -> AppResult.Success(CreateResponseResponse(1)) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertTrue(state.incidents.isEmpty())
            assertEquals(0L, state.countPorTratar)
            assertEquals(0L, state.countEmAnalise)
            assertEquals(0L, state.countResolvidas)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `manager view model surfaces connection error and recovers on retry`() = runTest {
        var nextResult: AppResult<EntityIncidentsPageDto> = AppResult.NoConnection()
        val vm = DesktopManagerIncidentsViewModel(
            getEntityIncidents = { nextResult },
            getIncidentDetail = { AppResult.NoConnection() },
            listStates = { AppResult.Success(emptyList()) },
            listCategories = { AppResult.Success(emptyList()) },
            listTechnicians = { AppResult.Success(techniciansPage()) },
            transitionIncident = { _, _ -> AppResult.Success(Unit) },
            createResponse = { _, _ -> AppResult.Success(CreateResponseResponse(1)) },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals("Sem ligação ao servidor.", vm.uiState.value.errorMessage)
            assertTrue(vm.uiState.value.incidents.isEmpty())

            nextResult = AppResult.Success(
                entityPage(
                    items = listOf(incidentSummary(1, "REPORTADA")),
                    counts = listOf(StateCountDto("REPORTADA", 1)),
                ),
            )
            vm.loadData()
            runCurrent()

            assertNull(vm.uiState.value.errorMessage)
            assertEquals(1, vm.uiState.value.incidents.size)
            assertEquals(1L, vm.uiState.value.countPorTratar)
        } finally {
            vm.limpar()
        }
    }

    private fun assigned(technicianId: Int, isOwnEntity: Boolean) = AssignedTechnicianDto(
        id = technicianId,
        technicianId = technicianId,
        technicianName = "Técnico $technicianId",
        entityName = "Entidade",
        isOwnEntity = isOwnEntity,
    )

    @Test
    fun `entity can assign and close an incident nobody took but cannot respond`() {
        val actions = managerIncidentActions(IncidentStates.REPORTED, emptyList())

        assertTrue(actions.canAssign)
        assertFalse(actions.hasOwnTechnician)
        assertFalse(actions.canRespond)
        assertTrue(actions.canClose)
        assertTrue(actions.removableTechnicianIds.isEmpty())
    }

    @Test
    fun `entity can only assign when another entity took the incident`() {
        val actions = managerIncidentActions(IncidentStates.IN_ANALYSIS, listOf(assigned(50, false)))

        assertTrue(actions.canAssign)
        assertFalse(actions.hasOwnTechnician)
        assertFalse(actions.canRespond)
        assertFalse(actions.canClose)
        assertTrue(actions.removableTechnicianIds.isEmpty())
    }

    @Test
    fun `entity with its technician beside another can respond close and remove only its own`() {
        val actions = managerIncidentActions(
            IncidentStates.IN_ANALYSIS,
            listOf(assigned(50, false), assigned(51, true)),
        )

        assertTrue(actions.canAssign)
        assertTrue(actions.hasOwnTechnician)
        assertTrue(actions.canRespond)
        assertTrue(actions.canClose)
        assertEquals(setOf(51), actions.removableTechnicianIds)
    }

    @Test
    fun `nothing is offered on a closed incident`() {
        val actions = managerIncidentActions(IncidentStates.CLOSED, listOf(assigned(51, true)))

        assertFalse(actions.canAssign)
        assertFalse(actions.canRespond)
        assertFalse(actions.canClose)
        assertTrue(actions.removableTechnicianIds.isEmpty())
    }

    private fun TestScope.refreshingViewModel(
        createResponse: suspend () -> Unit = {},
        getIncidentDetail: (Int) -> IncidentDetailDto = { incidentDetail(it) },
        transitionIncident: () -> AppResult<Unit> = { AppResult.Success(Unit) },
        getEntityIncidents: suspend (IncidentFilter) -> AppResult<EntityIncidentsPageDto>,
    ) = DesktopManagerIncidentsViewModel(
        getEntityIncidents = getEntityIncidents,
        getIncidentDetail = { id -> AppResult.Success(getIncidentDetail(id)) },
        listStates = { AppResult.Success(emptyList()) },
        listCategories = { AppResult.Success(emptyList()) },
        listTechnicians = {
            AppResult.Success(
                techniciansPage(listOf(EntityTechnicianSummaryDto(50, "João Técnico", "joao@pda.pt", false, 0, 0))),
            )
        },
        transitionIncident = { _, _ -> transitionIncident() },
        createResponse = { _, _ ->
            createResponse()
            AppResult.Success(CreateResponseResponse(1))
        },
        refreshIntervalMs = 60_000L,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun TestScope.nextRefresh() {
        advanceTimeBy(60_000L)
        runCurrent()
    }

    private fun summaries(vararg ids: Int) = ids.map { incidentSummary(it) }

    @Test
    fun `refresh marks an incident created meanwhile until it is opened`() = runTest {
        var items = summaries(1)
        val vm = refreshingViewModel { AppResult.Success(entityPage(items)) }

        try {
            runCurrent()
            assertTrue(vm.uiState.value.newIncidentIds.isEmpty())

            items = summaries(2, 1)
            nextRefresh()
            assertEquals(listOf(2, 1), vm.uiState.value.incidents.map { it.id })
            assertEquals(setOf(2), vm.uiState.value.newIncidentIds)

            items = summaries(3, 2, 1)
            nextRefresh()
            assertEquals(setOf(2, 3), vm.uiState.value.newIncidentIds)

            vm.onIncidentSelected(vm.uiState.value.incidents.single { it.id == 2 })
            runCurrent()
            assertEquals(setOf(3), vm.uiState.value.newIncidentIds)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `changing filter or search clears the marks and marks nothing`() = runTest {
        var items = summaries(1)
        val vm = refreshingViewModel { AppResult.Success(entityPage(items)) }

        try {
            runCurrent()
            items = summaries(2, 1)
            nextRefresh()
            assertEquals(setOf(2), vm.uiState.value.newIncidentIds)

            items = summaries(3, 2, 1)
            vm.onCategorySelected(10)
            runCurrent()
            assertTrue(vm.uiState.value.newIncidentIds.isEmpty())

            items = summaries(4, 3, 2, 1)
            vm.onSearchQueryChanged("buraco")
            runCurrent()
            assertTrue(vm.uiState.value.newIncidentIds.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `an old incident moving up into a cut list is not new but a created one is`() = runTest {
        fun dated(id: Int, day: Int) = incidentSummary(id, dateIso8601 = "2026-04-0${day}T10:00:00Z")
        var items = listOf(dated(10, 5), dated(11, 4))
        val vm = refreshingViewModel {
            AppResult.Success(EntityIncidentsPageDto(pageOf(items).copy(hasMore = true), emptyList()))
        }

        try {
            runCurrent()
            // 12 has the highest id but is older than everything the cut list held.
            items = listOf(dated(10, 5), dated(12, 3))
            nextRefresh()
            assertTrue(vm.uiState.value.newIncidentIds.isEmpty())

            items = listOf(dated(13, 6), dated(10, 5))
            nextRefresh()
            assertEquals(setOf(13), vm.uiState.value.newIncidentIds)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a refused action reads the detail again and keeps the message and the typed text`() = runTest {
        var stateCode = "REPORTADA"
        var answer: AppResult<Unit> = AppResult.NoConnection()
        val vm = refreshingViewModel(
            getIncidentDetail = { incidentDetail(it, stateCode) },
            transitionIncident = { answer },
        ) { AppResult.Success(entityPage(summaries(1))) }

        try {
            runCurrent()
            vm.onIncidentSelected(vm.uiState.value.incidents.single())
            runCurrent()
            vm.onResponseTextChanged("Rascunho")

            stateCode = "FECHADA"
            vm.onCloseIncidentClick()
            runCurrent()
            assertEquals("REPORTADA", vm.uiState.value.selectedDetail?.state?.state)

            answer = AppResult.Rejected("A ocorrência já está fechada.", 409)
            vm.onCloseIncidentClick()
            runCurrent()

            val state = vm.uiState.value
            assertEquals("FECHADA", state.selectedDetail?.state?.state)
            assertEquals("A ocorrência já está fechada.", state.errorMessage)
            assertEquals("Rascunho", state.responseText)
            assertEquals(1, state.selectedIncident?.id)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a successful refresh takes back a list error but not an action error`() = runTest {
        var result: AppResult<EntityIncidentsPageDto> = AppResult.Success(entityPage(summaries(1)))
        val vm = refreshingViewModel(transitionIncident = { AppResult.NoConnection() }) { result }

        try {
            runCurrent()
            result = AppResult.NoConnection()
            vm.loadData()
            runCurrent()
            assertEquals("Sem ligação ao servidor.", vm.uiState.value.errorMessage)

            result = AppResult.Success(entityPage(summaries(1)))
            nextRefresh()
            assertNull(vm.uiState.value.errorMessage)

            vm.onIncidentSelected(vm.uiState.value.incidents.single())
            vm.onCloseIncidentClick()
            runCurrent()
            val actionError = assertNotNull(vm.uiState.value.errorMessage)
            nextRefresh()
            assertEquals(actionError, vm.uiState.value.errorMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh keeps the typed text the chosen technician the messages and the selection`() = runTest {
        var items = summaries(1)
        val vm = refreshingViewModel { AppResult.Success(entityPage(items)) }

        try {
            runCurrent()
            vm.onIncidentSelected(vm.uiState.value.incidents.single())
            runCurrent()
            vm.onResponseTextChanged("Rascunho")
            vm.onTechnicianToAssignSelected(null)
            vm.onAssignTechnicianClick()
            val before = vm.uiState.value

            items = summaries(2)
            nextRefresh()

            val after = vm.uiState.value
            assertEquals(listOf(2), after.incidents.map { it.id })
            assertFalse(after.isLoading)
            assertEquals("Rascunho", after.responseText)
            assertNull(after.selectedTechnicianIdToAssign)
            assertEquals("Seleciona um técnico para atribuir.", after.errorMessage)
            assertEquals(before.selectedIncident, after.selectedIncident)
            assertEquals(before.selectedDetail, after.selectedDetail)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a failed refresh keeps the list and limpar stops refreshing`() = runTest {
        var calls = 0
        var result: AppResult<EntityIncidentsPageDto> = AppResult.Success(entityPage(summaries(1)))
        val vm = refreshingViewModel {
            calls++
            result
        }

        try {
            runCurrent()
            result = AppResult.NoConnection()
            nextRefresh()
            assertEquals(2, calls)
            assertEquals(listOf(1), vm.uiState.value.incidents.map { it.id })
            assertNull(vm.uiState.value.errorMessage)

            vm.limpar()
            nextRefresh()
            assertEquals(2, calls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a refresh in flight never replaces the list of a newer filter`() = runTest {
        val oldAnswer = CompletableDeferred<Unit>()
        var holdNext = false
        val vm = refreshingViewModel { filter ->
            if (holdNext) {
                holdNext = false
                oldAnswer.await()
                AppResult.Success(entityPage(summaries(1)))
            } else {
                AppResult.Success(entityPage(summaries(if (filter.categoryId == null) 1 else 7)))
            }
        }

        try {
            runCurrent()
            holdNext = true
            nextRefresh()
            vm.onCategorySelected(10)
            runCurrent()
            oldAnswer.complete(Unit)
            runCurrent()

            assertEquals(listOf(7), vm.uiState.value.incidents.map { it.id })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh in flight is dropped by a submission and none starts during it`() = runTest {
        val oldAnswer = CompletableDeferred<Unit>()
        val submission = CompletableDeferred<Unit>()
        var calls = 0
        val vm = refreshingViewModel(createResponse = { submission.await() }) {
            calls++
            if (calls == 2) {
                oldAnswer.await()
                AppResult.Success(entityPage(summaries(9)))
            } else {
                AppResult.Success(entityPage(summaries(1)))
            }
        }

        try {
            runCurrent()
            vm.onIncidentSelected(vm.uiState.value.incidents.single())
            runCurrent()
            nextRefresh()

            vm.onResponseTextChanged("Equipa no local.")
            vm.onSendResponseClick()
            runCurrent()
            oldAnswer.complete(Unit)
            runCurrent()
            nextRefresh()

            assertEquals(2, calls)
            assertEquals(listOf(1), vm.uiState.value.incidents.map { it.id })
            submission.complete(Unit)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `admin view model loads moderation incidents filters loads detail and removes or restores`() = runTest {
        val loaded = listOf(
            managedIncident(10, "REPORTADA", isHidden = false, invalidationsCount = 3, isPossibleFalseReport = true),
            managedIncident(11, "FECHADA", isHidden = true, invalidationsCount = 0, isPossibleFalseReport = false),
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
            assertTrue(vm.uiState.value.incidents[0].isPossibleFalseReport)
            assertFalse(vm.uiState.value.incidents[1].isPossibleFalseReport)

            val first = vm.uiState.value.incidents.first()
            vm.onIncidentSelected(first)
            runCurrent()
            assertEquals(10, vm.uiState.value.selectedIncident?.id)
            assertEquals("Descrição detalhada 10", vm.uiState.value.selectedDetail?.description)

            vm.onFlaggedToggled()
            runCurrent()
            assertTrue(vm.uiState.value.flagged)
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
