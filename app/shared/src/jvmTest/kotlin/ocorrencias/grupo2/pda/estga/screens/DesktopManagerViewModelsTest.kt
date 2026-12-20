package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseRequest
import ocorrencias.grupo2.pda.estga.api.CreateResponseResponse
import ocorrencias.grupo2.pda.estga.api.CreateTechnicianRequest
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansCountsDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAssignedIncidentDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.TechnicianResponseDto
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.api.UpdateTechnicianRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.manager.DesktopManagerGestoresViewModel
import ocorrencias.grupo2.pda.estga.manager.DesktopManagerMapViewModel
import ocorrencias.grupo2.pda.estga.manager.DesktopManagerTechniciansViewModel
import ocorrencias.grupo2.pda.estga.manager.RightPanelState
import ocorrencias.grupo2.pda.estga.navigation.DesktopNavigator
import ocorrencias.grupo2.pda.estga.navigation.DesktopScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopManagerViewModelsTest {

    private fun <T> pageOf(items: List<T>) = Page(
        items = items,
        total = items.size.toLong(),
        page = 1,
        pageSize = 50,
        hasMore = false,
    )

    private fun summary(
        id: Int,
        x: Double = -8.65,
        y: Double = 40.64,
        stateCode: String = "REPORTADA",
    ) = IncidentSummaryDto(
        id = id,
        title = "Ocorrência $id",
        category = "Estradas",
        state = StateDto(1, stateCode, "#E08A00", "#FEF3C7"),
        freguesiaName = "Glória e Vera Cruz",
        concelhoName = "Aveiro",
        distanceMeters = 0,
        validationsCount = 1,
        interactionsCount = 0,
        dateIso8601 = "2026-04-01T10:00:00Z",
        isHidden = false,
        photos = emptyList(),
        x = x,
        y = y,
    )

    private fun detail(id: Int) = IncidentDetailDto(
        id = id,
        title = "Ocorrência $id",
        description = "Detalhe $id",
        x = -8.65,
        y = 40.64,
        dateIso8601 = "2026-04-01T10:00:00Z",
        isHidden = false,
        state = StateDto(1, "REPORTADA", "#E08A00", "#FEF3C7"),
        reporterName = "Cidadão",
        reporterId = 2,
        freguesia = null,
        photos = emptyList(),
        categories = emptyList(),
        validationsCount = 1,
        invalidationsCount = 0,
        interactionsCount = 0,
        assignedTechnicians = emptyList(),
        responses = emptyList(),
    )

    @Test
    fun `map view model loads entity incidents, auto-centers once, toggles includeClosed and loads detail`() = runTest {
        val filters = mutableListOf<IncidentFilter>()
        val vm = DesktopManagerMapViewModel(
            getEntityIncidents = { filter ->
                filters += filter
                val items = if (filter.includeClosed) {
                    listOf(summary(1, x = -8.61, y = 40.62), summary(2, x = -8.70, y = 40.70, stateCode = "FECHADA"))
                } else {
                    listOf(summary(1, x = -8.61, y = 40.62))
                }
                AppResult.Success(EntityIncidentsPageDto(page = pageOf(items), counts = emptyList()))
            },
            getIncidentDetail = { id -> AppResult.Success(detail(id)) },
            getTile = { _, _, _ -> AppResult.NoConnection() },
            entityName = "Entidade Aveiro",
            loadInitialTiles = false,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertFalse(state.isLoadingIncidents)
            assertEquals(1, state.incidents.size)
            assertEquals(40.62, state.currentLat)
            assertEquals(-8.61, state.currentLon)
            assertEquals(DesktopManagerMapViewModel.FOCUSED_ZOOM, state.zoom)
            assertEquals(false, filters.single().includeClosed)

            vm.selectIncident(state.incidents.first())
            runCurrent()
            assertEquals("Detalhe 1", vm.uiState.value.selectedDetail?.description)

            vm.onToggleIncludeClosed()
            runCurrent()
            assertTrue(vm.uiState.value.includeClosed)
            assertEquals(true, filters.last().includeClosed)
            assertEquals(2, vm.uiState.value.incidents.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `map view model opens focused on requested incident with detail zoom and auto-selects it`() = runTest {
        val filters = mutableListOf<IncidentFilter>()
        val vm = DesktopManagerMapViewModel(
            getEntityIncidents = { filter ->
                filters += filter
                val items = listOf(
                    summary(1, x = -8.61, y = 40.62),
                    summary(2, x = -8.70, y = 40.70, stateCode = "FECHADA"),
                )
                AppResult.Success(EntityIncidentsPageDto(page = pageOf(items), counts = emptyList()))
            },
            getIncidentDetail = { id -> AppResult.Success(detail(id)) },
            getTile = { _, _, _ -> AppResult.NoConnection() },
            entityName = "Entidade Aveiro",
            focusedIncidentId = 2,
            initialLat = 40.70,
            initialLon = -8.70,
            loadInitialTiles = false,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            val state = vm.uiState.value
            assertTrue(state.includeClosed)
            assertEquals(true, filters.single().includeClosed)
            assertEquals(40.70, state.currentLat)
            assertEquals(-8.70, state.currentLon)
            assertEquals(DesktopManagerMapViewModel.DETAIL_FOCUS_ZOOM, state.zoom)
            assertEquals(2, state.selectedIncident?.id)
            assertEquals("Detalhe 2", state.selectedDetail?.description)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `technicians view model filters, creates, inspects and updates technician, and assigns incident`() = runTest {
        val listCalls = mutableListOf<Pair<String?, TechnicianAvailabilityFilter>>()
        val createdRequests = mutableListOf<CreateTechnicianRequest>()
        val updatedRequests = mutableListOf<Pair<Int, UpdateTechnicianRequest>>()
        val assignCalls = mutableListOf<Pair<Int, TransitionIncidentRequest>>()

        val tech = EntityTechnicianSummaryDto(
            id = 21,
            name = "João Técnico",
            email = "joao@entidade.pt",
            inField = false,
            assignedCount = 1,
            openCount = 0,
        )
        val techDetail = EntityTechnicianDetailDto(
            id = 21,
            name = "João Técnico",
            email = "joao@entidade.pt",
            inField = false,
            assignedCount = 1,
            openCount = 0,
            assignedIncidents = listOf(
                TechnicianAssignedIncidentDto(
                    id = 77,
                    title = "Semáforo avariado",
                    state = StateDto(4, "FECHADA", "#16A34A", "#DCFCE7"),
                    freguesiaName = "Vera Cruz",
                    concelhoName = "Aveiro",
                    dateIso8601 = "2026-04-01T10:00:00Z",
                ),
            ),
            responses = listOf(
                TechnicianResponseDto(
                    id = 5,
                    incidentId = 77,
                    incidentTitle = "Semáforo avariado",
                    description = "Reparado.",
                    dateIso8601 = "2026-04-01T12:00:00Z",
                    photos = emptyList(),
                ),
            ),
        )

        val vm = DesktopManagerTechniciansViewModel(
            listTechnicians = { q, filter ->
                listCalls += q to filter
                AppResult.Success(
                    EntityTechniciansPageDto(
                        page = pageOf(listOf(tech)),
                        counts = EntityTechniciansCountsDto(total = 1, available = 1, inField = 0),
                    ),
                )
            },
            getTechnicianDetail = { AppResult.Success(techDetail) },
            createTechnician = { req ->
                createdRequests += req
                AppResult.Success(EntityMemberDto(22, req.name, req.email, "TECNICO", 1))
            },
            updateTechnician = { id, req ->
                updatedRequests += id to req
                AppResult.Success(EntityMemberDto(id, req.name ?: tech.name, req.email ?: tech.email, "TECNICO", 1))
            },
            listUnassignedIncidents = {
                AppResult.Success(EntityIncidentsPageDto(page = pageOf(listOf(summary(99))), counts = emptyList()))
            },
            assignIncident = { id, req ->
                assignCalls += id to req
                AppResult.Success(Unit)
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(1, vm.uiState.value.technicians.size)
            assertEquals(1L, vm.uiState.value.countAvailable)

            vm.setFilter(TechnicianAvailabilityFilter.AVAILABLE)
            runCurrent()
            assertEquals(null to TechnicianAvailabilityFilter.AVAILABLE, listCalls.last())

            // Create technician with mismatch validation then valid
            vm.onFormNameChanged("Rita")
            vm.onFormEmailChanged("rita@entidade.pt")
            vm.onFormPasswordChanged("password123")
            vm.onFormConfirmPasswordChanged("outra")
            vm.submitCreateTechnician()
            assertEquals("As passwords não coincidem.", vm.uiState.value.errorMessage)

            vm.onFormConfirmPasswordChanged("password123")
            vm.submitCreateTechnician()
            runCurrent()
            assertEquals(1, createdRequests.size)
            assertEquals("Conta de técnico criada com sucesso.", vm.uiState.value.actionMessage)

            // Inspect detail and update technician
            vm.onShowDetails(tech)
            runCurrent()
            assertIs<RightPanelState.Details>(vm.uiState.value.rightPanelState)
            assertEquals(1, vm.uiState.value.selectedDetail?.assignedIncidents?.size)
            assertEquals(1, vm.uiState.value.selectedDetail?.responses?.size)

            vm.onFormNameChanged("João Silva")
            vm.submitUpdateTechnician()
            runCurrent()
            assertEquals(21, updatedRequests.single().first)
            assertEquals("João Silva", updatedRequests.single().second.name)
            assertEquals("Dados do técnico atualizados.", vm.uiState.value.actionMessage)

            // Open assign panel and assign unassigned incident
            vm.onShowAssign(tech)
            runCurrent()
            assertIs<RightPanelState.Assign>(vm.uiState.value.rightPanelState)
            assertEquals(listOf(99), vm.uiState.value.openIncidentsToAssign.map { it.id })

            vm.assignIncidentToCurrentTechnician(99)
            runCurrent()
            assertEquals(
                99 to TransitionIncidentRequest(IncidentStates.ASSIGNED_TECHNICIAN, technicianId = 21),
                assignCalls.single(),
            )
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `gestores view model lists, searches, validates and creates entity managers`() = runTest {
        val queries = mutableListOf<String?>()
        val created = mutableListOf<CreateAccountRequest>()
        val existing = EntityTeamMemberDto(
            id = 10,
            name = "Gestor Atual",
            email = "gestor@entidade.pt",
            role = "GESTOR_ENTIDADE",
            isBlocked = false,
        )

        val vm = DesktopManagerGestoresViewModel(
            listManagers = { q ->
                queries += q
                AppResult.Success(pageOf(listOf(existing)))
            },
            createManager = { req ->
                created += req
                AppResult.Success(EntityMemberDto(11, req.name, req.email, "GESTOR_ENTIDADE", 1))
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(listOf(existing), vm.uiState.value.gestores)
            assertNull(queries.single())

            vm.onSearchQueryChanged("ana")
            runCurrent()
            assertEquals("ana", queries.last())

            // Empty validation
            vm.createGestor()
            assertEquals("Preenche nome, email e password.", vm.uiState.value.errorMessage)

            // Password mismatch validation
            vm.onFormNameChanged("Maria Gestora")
            vm.onFormEmailChanged("maria@entidade.pt")
            vm.onFormPasswordChanged("password123")
            vm.onFormConfirmPasswordChanged("mismatch")
            vm.createGestor()
            assertEquals("As passwords não coincidem.", vm.uiState.value.errorMessage)

            // Valid create
            vm.onFormConfirmPasswordChanged("password123")
            vm.createGestor()
            runCurrent()
            assertEquals(1, created.size)
            assertEquals("Maria Gestora", created.single().name)
            assertEquals("maria@entidade.pt", created.single().email)
            assertEquals("", vm.uiState.value.formName)
            assertEquals("Gestor da entidade criado com sucesso.", vm.uiState.value.actionMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `map view model supports assigning, unassigning, closing and responding to selected incident`() = runTest {
        val transitions = mutableListOf<Pair<Int, TransitionIncidentRequest>>()
        val unassigned = mutableListOf<Pair<Int, Int>>()
        val responses = mutableListOf<Pair<Int, CreateResponseRequest>>()
        val tech = EntityTechnicianSummaryDto(
            id = 21,
            name = "João Técnico",
            email = "joao@entidade.pt",
            inField = false,
            assignedCount = 0,
            openCount = 0,
        )

        val vm = DesktopManagerMapViewModel(
            getEntityIncidents = {
                AppResult.Success(EntityIncidentsPageDto(page = pageOf(listOf(summary(5))), counts = emptyList()))
            },
            getIncidentDetail = { id -> AppResult.Success(detail(id)) },
            getTile = { _, _, _ -> AppResult.NoConnection() },
            listTechnicians = {
                AppResult.Success(
                    EntityTechniciansPageDto(
                        page = pageOf(listOf(tech)),
                        counts = EntityTechniciansCountsDto(total = 1, available = 1, inField = 0),
                    ),
                )
            },
            transitionIncident = { id, req ->
                transitions += id to req
                AppResult.Success(Unit)
            },
            unassignTechnician = { id, techId ->
                unassigned += id to techId
                AppResult.Success(Unit)
            },
            createResponse = { id, req ->
                responses += id to req
                AppResult.Success(CreateResponseResponse(10))
            },
            focusedIncidentId = 5,
            loadInitialTiles = false,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            assertEquals(5, vm.uiState.value.selectedIncident?.id)
            assertEquals(listOf(tech), vm.uiState.value.technicians)

            vm.onTechnicianToAssignSelected(21)
            vm.onAssignTechnicianClick()
            runCurrent()
            assertEquals(
                5 to TransitionIncidentRequest(IncidentStates.ASSIGNED_TECHNICIAN, technicianId = 21),
                transitions.last(),
            )
            assertEquals("Técnico atribuído à ocorrência #5.", vm.uiState.value.actionMessage)

            vm.onUnassignTechnicianClick(21)
            runCurrent()
            assertEquals(5 to 21, unassigned.single())
            assertEquals("Técnico removido da ocorrência #5.", vm.uiState.value.actionMessage)

            vm.onResponseTextChanged("Equipa no local.")
            vm.onSendResponseClick()
            runCurrent()
            assertEquals(5, responses.single().first)
            assertEquals("Equipa no local.", responses.single().second.description)
            assertEquals("", vm.uiState.value.responseText)
            assertEquals("Resposta enviada com sucesso.", vm.uiState.value.actionMessage)

            vm.onCloseIncidentClick()
            runCurrent()
            assertEquals(
                5 to TransitionIncidentRequest(IncidentStates.CLOSED),
                transitions.last(),
            )
            assertEquals("Ocorrência #5 fechada.", vm.uiState.value.actionMessage)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `desktop navigator tracks back and forward history and truncates forward stack on new navigation`() {
        val nav = DesktopNavigator(DesktopScreen.ManagerIncidents)
        assertEquals(DesktopScreen.ManagerIncidents, nav.currentScreen.value)
        assertFalse(nav.canGoBack.value)
        assertFalse(nav.canGoForward.value)

        // Navigating to the same screen is a no-op
        nav.navigateTo(DesktopScreen.ManagerIncidents)
        assertFalse(nav.canGoBack.value)

        val mapFocus = DesktopScreen.ManagerMap(focusIncidentId = 5, focusLat = 40.64, focusLon = -8.65)
        nav.navigateTo(mapFocus)
        nav.navigateTo(DesktopScreen.ManagerTechnicians)
        assertEquals(DesktopScreen.ManagerTechnicians, nav.currentScreen.value)
        assertTrue(nav.canGoBack.value)
        assertFalse(nav.canGoForward.value)

        nav.goBack()
        assertEquals(mapFocus, nav.currentScreen.value)
        assertTrue(nav.canGoBack.value)
        assertTrue(nav.canGoForward.value)

        nav.goBack()
        assertEquals(DesktopScreen.ManagerIncidents, nav.currentScreen.value)
        assertFalse(nav.canGoBack.value)
        assertTrue(nav.canGoForward.value)

        nav.goForward()
        assertEquals(mapFocus, nav.currentScreen.value)
        assertTrue(nav.canGoBack.value)
        assertTrue(nav.canGoForward.value)

        // New navigation from middle of stack discards forward entry (ManagerTechnicians)
        nav.navigateTo(DesktopScreen.ManagerGestores)
        assertEquals(DesktopScreen.ManagerGestores, nav.currentScreen.value)
        assertTrue(nav.canGoBack.value)
        assertFalse(nav.canGoForward.value)

        nav.goBack()
        assertEquals(mapFocus, nav.currentScreen.value)
    }

    @Test
    fun `map view model clamps zoom between 0 and 18 and never requests out-of-range tiles`() = runTest {
        val requestedZooms = mutableListOf<Int>()
        val vm = DesktopManagerMapViewModel(
            getEntityIncidents = {
                AppResult.Success(EntityIncidentsPageDto(page = pageOf(emptyList()), counts = emptyList()))
            },
            getIncidentDetail = { id -> AppResult.Success(detail(id)) },
            getTile = { z, _, _ ->
                requestedZooms += z
                AppResult.NoConnection()
            },
            loadInitialTiles = false,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            runCurrent()
            repeat(15) { vm.zoomIn() }
            runCurrent()
            assertEquals(DesktopManagerMapViewModel.MAX_ZOOM, vm.uiState.value.zoom)

            vm.zoomInAt(40.64, -8.65)
            runCurrent()
            assertEquals(DesktopManagerMapViewModel.MAX_ZOOM, vm.uiState.value.zoom)

            repeat(25) { vm.zoomOut() }
            runCurrent()
            assertEquals(DesktopManagerMapViewModel.MIN_ZOOM, vm.uiState.value.zoom)

            assertTrue(requestedZooms.all { it in 0..18 })
        } finally {
            vm.limpar()
        }
    }
}
