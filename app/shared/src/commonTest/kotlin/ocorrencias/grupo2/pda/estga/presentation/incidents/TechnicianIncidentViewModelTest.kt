package ocorrencias.grupo2.pda.estga.presentation.incidents

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AssignedTechnicianDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TechnicianIncidentViewModelTest {

    /** Servidor falso: o estado da ocorrência, a resposta à transição e o que foi pedido. */
    private class Server(
        var state: String = IncidentStates.ASSIGNED_TECHNICIAN,
        var transitionResult: AppResult<Unit> = AppResult.Success(Unit),
    ) {
        var loads = 0
        var listRefreshes = 0
        val sent = mutableListOf<TransitionIncidentRequest>()
        val pending = MutableStateFlow(0)
    }

    private fun detail(state: String) = IncidentDetailDto(
        id = 7,
        title = "Buraco",
        description = "Buraco na estrada",
        x = -8.6594,
        y = 40.6332,
        dateIso8601 = "2026-12-16T12:00:00.000000Z",
        isHidden = false,
        state = StateDto(1, state),
        reporterName = "Ana",
        reporterId = 3,
        freguesia = null,
        photos = emptyList(),
        categories = emptyList(),
        validationsCount = 0,
        invalidationsCount = 0,
        interactionsCount = 0,
        assignedTechnicians = listOf(AssignedTechnicianDto(id = 1, technicianId = TECHNICIAN_ID, technicianName = "Rui")),
        responses = emptyList(),
    )

    private fun TestScope.viewModel(server: Server, userId: Int = TECHNICIAN_ID, incidentId: Int? = 7) =
        TechnicianIncidentViewModel(
            incidentId = incidentId,
            getIncident = {
                server.loads++
                AppResult.Success(detail(server.state))
            },
            transitionIncident = { _, request ->
                server.sent += request
                server.transitionResult
            },
            currentUserId = { userId },
            pendingCount = server.pending,
            onIncidentChanged = { server.listRefreshes++ },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

    @Test
    fun `assigned incident only offers in analysis`() = runTest {
        val vm = viewModel(Server())
        try {
            runCurrent()
            assertEquals(listOf(IncidentStates.IN_ANALYSIS), vm.uiState.value.transitions.map { it.to })
            assertTrue(vm.uiState.value.canRespond)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `other states offer no transition and closing is never accepted`() = runTest {
        for (state in listOf(IncidentStates.REPORTED, IncidentStates.IN_ANALYSIS, IncidentStates.CLOSED)) {
            val server = Server(state = state)
            val vm = viewModel(server)
            try {
                runCurrent()
                assertTrue(vm.uiState.value.transitions.isEmpty(), state)
                vm.changeState(IncidentStates.CLOSED)
                runCurrent()
                assertTrue(server.sent.isEmpty(), state)
            } finally {
                vm.limpar()
            }
        }
    }

    @Test
    fun `technician not assigned can neither change state nor respond`() = runTest {
        val server = Server()
        val vm = viewModel(server, userId = 99)
        try {
            runCurrent()
            vm.changeState(IncidentStates.IN_ANALYSIS)
            runCurrent()

            assertNotNull(vm.uiState.value.incident)
            assertTrue(vm.uiState.value.transitions.isEmpty())
            assertFalse(vm.uiState.value.canRespond)
            assertTrue(server.sent.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `closed incident does not accept responses`() = runTest {
        val vm = viewModel(Server(state = IncidentStates.CLOSED))
        try {
            runCurrent()
            assertFalse(vm.uiState.value.canRespond)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `missing incident id shows error without requests`() = runTest {
        val server = Server()
        val vm = viewModel(server, incidentId = null)
        try {
            runCurrent()
            assertEquals(TechnicianIncidentViewModel.NOT_FOUND_MESSAGE, vm.uiState.value.errorMessage)
            assertEquals(0, server.loads)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `two calls in a row send one request and success reloads and refreshes the list once`() = runTest {
        val server = Server()
        val vm = viewModel(server)
        try {
            runCurrent()
            vm.changeState(IncidentStates.IN_ANALYSIS)
            vm.changeState(IncidentStates.IN_ANALYSIS)
            server.state = IncidentStates.IN_ANALYSIS
            runCurrent()

            assertEquals(listOf(TransitionIncidentRequest(IncidentStates.IN_ANALYSIS)), server.sent)
            assertEquals(2, server.loads)
            assertEquals(1, server.listRefreshes)
            assertEquals(IncidentStates.IN_ANALYSIS, vm.uiState.value.incident?.state?.state)
            assertEquals(TechnicianIncidentViewModel.STATE_CHANGED_MESSAGE, vm.uiState.value.actionMessage)
            assertFalse(vm.uiState.value.isChangingState)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `conflict shows the server message and reloads`() = runTest {
        val server = Server(transitionResult = AppResult.Rejected("Transição inválida.", 409))
        val vm = viewModel(server)
        try {
            runCurrent()
            vm.changeState(IncidentStates.IN_ANALYSIS)
            server.state = IncidentStates.CLOSED
            runCurrent()

            assertEquals("Transição inválida.", vm.uiState.value.actionErrorMessage)
            assertEquals(IncidentStates.CLOSED, vm.uiState.value.incident?.state?.state)
            assertEquals(1, server.listRefreshes)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `no connection shows error and does not refresh the list`() = runTest {
        val server = Server(transitionResult = AppResult.NoConnection("Sem rede."))
        val vm = viewModel(server)
        try {
            runCurrent()
            vm.changeState(IncidentStates.IN_ANALYSIS)
            runCurrent()

            assertEquals("Sem rede.", vm.uiState.value.actionErrorMessage)
            assertNull(vm.uiState.value.actionMessage)
            assertEquals(1, server.loads)
            assertEquals(0, server.listRefreshes)
            assertFalse(vm.uiState.value.isChangingState)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `pending response clears and detail reloads when the queue empties`() = runTest {
        val server = Server()
        val vm = viewModel(server)
        try {
            runCurrent()
            server.pending.value = 1
            runCurrent()
            vm.onResponseSaved()
            runCurrent()
            assertTrue(vm.uiState.value.isResponsePending)
            assertEquals(1, server.loads)

            server.pending.value = 0
            runCurrent()

            assertFalse(vm.uiState.value.isResponsePending)
            assertEquals(2, server.loads)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `response saved after the queue emptied leaves no notice and reloads`() = runTest {
        val server = Server()
        val vm = viewModel(server)
        try {
            runCurrent()
            vm.onResponseSaved()
            runCurrent()

            assertFalse(vm.uiState.value.isResponsePending)
            assertNull(vm.uiState.value.actionMessage)
            assertEquals(2, server.loads)
        } finally {
            vm.limpar()
        }
    }

    private companion object {
        const val TECHNICIAN_ID = 5
    }
}
