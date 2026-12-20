package ocorrencias.grupo2.pda.estga.presentation.alerts

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModelTest {
    private fun alert(id: Int, incidentId: Int? = id * 10, isRead: Boolean = false) = NotificationDto(
        id = id,
        incidentId = incidentId,
        type = NotificationDto.TYPE_INCIDENT_ALERT,
        message = "Nova ocorrência numa área que segues.",
        isRead = isRead,
        createdAt = "2026-12-20T10:00:00Z",
        incidentTitle = "Buraco",
        freguesiaName = "Glória",
        concelhoName = "Aveiro",
    )

    private fun response(id: Int, isRead: Boolean = false) =
        alert(id, isRead = isRead).copy(type = NotificationDto.TYPE_INCIDENT_RESPONSE)

    private class Fakes(var list: AppResult<List<NotificationDto>>) {
        var loads = 0
        var marks = mutableListOf<Pair<Int, Boolean>>()
        var markResult: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) }
        var loadGate: (suspend () -> Unit)? = null
    }

    private fun TestScope.vm(f: Fakes, authenticated: Boolean = true) = AlertsViewModel(
        loadNotifications = {
            f.loads++
            val result = f.list
            f.loadGate?.invoke()
            result
        },
        markRead = { id, read ->
            f.marks += id to read
            f.markResult()
        },
        isAuthenticated = authenticated,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `each type goes to its list and unknown types to none`() = runTest {
        val f = Fakes(
            AppResult.Success(
                listOf(
                    alert(1), response(2), alert(3).copy(type = "MUDOU_ESTADO"), alert(4, isRead = true),
                )
            )
        )
        val vm = vm(f)
        try {
            vm.refresh()
            runCurrent()

            assertEquals(listOf(1, 4), vm.state.value.areaAlerts.map { it.id })
            assertEquals(listOf(2), vm.state.value.responses.map { it.id })
            assertEquals(2, vm.state.value.unreadCount)
            assertNull(vm.state.value.errorMessage)
            assertFalse(vm.state.value.isLoading)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `opening marks read, opens the incident and sends once`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        val vm = vm(f)
        try {
            vm.refresh()
            runCurrent()
            val opened = mutableListOf<Int>()

            vm.openAlert(vm.state.value.areaAlerts.first()) { opened += it }
            vm.openAlert(vm.state.value.areaAlerts.first()) { opened += it }
            runCurrent()

            assertEquals(listOf(10, 10), opened)
            assertEquals(listOf(1 to true), f.marks)
            assertTrue(vm.state.value.areaAlerts.first().isRead)
            assertEquals(0, vm.state.value.unreadCount)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `failed mark goes back to unread and shows the error`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        f.markResult = { AppResult.Rejected("Não foi possível.", 400) }
        val vm = vm(f)
        try {
            vm.refresh()
            runCurrent()

            vm.openAlert(vm.state.value.areaAlerts.first()) {}
            assertTrue(vm.state.value.areaAlerts.first().isRead)
            runCurrent()

            assertFalse(vm.state.value.areaAlerts.first().isRead)
            assertEquals(1, vm.state.value.unreadCount)
            assertEquals("Não foi possível.", vm.state.value.errorMessage)
            // Voltar a tocar tenta outra vez.
            vm.openAlert(vm.state.value.areaAlerts.first()) {}
            runCurrent()
            assertEquals(2, f.marks.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a stale response does not undo a local read`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        val vm = vm(f)
        try {
            vm.refresh()
            runCurrent()
            val gate = CompletableDeferred<Unit>()
            f.loadGate = { gate.await() }
            vm.refresh()
            runCurrent()

            // O pedido em curso foi feito antes da leitura e chega com o alerta por ler.
            vm.openAlert(vm.state.value.areaAlerts.first()) {}
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            assertTrue(vm.state.value.areaAlerts.first().isRead)

            // Quando o servidor já o devolve lido, deixa de ser preciso lembrar.
            f.loadGate = null
            f.list = AppResult.Success(listOf(alert(1, isRead = true)))
            vm.refresh()
            runCurrent()
            f.list = AppResult.Success(listOf(alert(1)))
            vm.refresh()
            runCurrent()
            assertFalse(vm.state.value.areaAlerts.first().isRead)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `opening without incident id only marks`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1, incidentId = null))))
        val vm = vm(f)
        try {
            vm.refresh()
            runCurrent()
            var opened = false

            vm.openAlert(vm.state.value.areaAlerts.first()) { opened = true }
            runCurrent()

            assertFalse(opened)
            assertEquals(listOf(1 to true), f.marks)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `keepRefreshing loads at 0 and 60 seconds and stops when cancelled`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        val vm = vm(f)
        val job: Job = launch { vm.keepRefreshing() }
        try {
            runCurrent()
            assertEquals(1, f.loads)
            advanceTimeBy(59_000)
            assertEquals(1, f.loads)
            advanceTimeBy(1_001)
            assertEquals(2, f.loads)

            job.cancel()
            advanceTimeBy(120_000)
            assertEquals(2, f.loads)
        } finally {
            job.cancel()
            vm.limpar()
        }
    }

    @Test
    fun `cancelling during a request does not show an error and allows loading again`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        val gate = CompletableDeferred<Unit>()
        f.loadGate = { gate.await() }
        val vm = vm(f)
        val job = launch { vm.keepRefreshing() }
        try {
            runCurrent()
            assertTrue(vm.state.value.isLoading)
            job.cancel()
            runCurrent()

            assertFalse(vm.state.value.isLoading)
            assertNull(vm.state.value.errorMessage)
            f.loadGate = null
            vm.refresh()
            runCurrent()
            assertEquals(1, vm.state.value.areaAlerts.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `refresh while a request is running does not start another`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        val gate = CompletableDeferred<Unit>()
        f.loadGate = { gate.await() }
        val vm = vm(f)
        val job = launch { vm.keepRefreshing() }
        try {
            runCurrent()
            vm.refresh()
            runCurrent()
            assertEquals(1, f.loads)
            gate.complete(Unit)
            runCurrent()
            assertEquals(1, vm.state.value.areaAlerts.size)
        } finally {
            job.cancel()
            vm.limpar()
        }
    }

    @Test
    fun `error keeps the data already on screen and a later success clears it`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1), response(2))))
        val vm = vm(f)
        try {
            vm.refresh()
            runCurrent()
            f.list = AppResult.NoConnection()
            vm.refresh()
            runCurrent()

            assertEquals(1, vm.state.value.areaAlerts.size)
            assertEquals(1, vm.state.value.responses.size)
            assertNotNull(vm.state.value.errorMessage)

            f.list = AppResult.Success(listOf(alert(1)))
            vm.refresh()
            runCurrent()
            assertNull(vm.state.value.errorMessage)
            assertEquals(0, vm.state.value.responses.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `visitor makes no requests`() = runTest {
        val f = Fakes(AppResult.Success(listOf(alert(1))))
        val vm = vm(f, authenticated = false)
        try {
            vm.refresh()
            vm.keepRefreshing()
            runCurrent()

            assertFalse(vm.state.value.isAuthenticated)
            assertEquals(0, f.loads)
            assertEquals(0, f.marks.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `hasLoaded is false before and after a first error, true after success and kept on later error`() = runTest {
        val f = Fakes(AppResult.NoConnection())
        val vm = vm(f)
        try {
            assertFalse(vm.state.value.hasLoaded)
            vm.refresh()
            runCurrent()
            assertFalse(vm.state.value.hasLoaded)

            f.list = AppResult.Success(emptyList())
            vm.refresh()
            runCurrent()
            assertTrue(vm.state.value.hasLoaded)

            f.list = AppResult.NoConnection()
            vm.refresh()
            runCurrent()
            assertTrue(vm.state.value.hasLoaded)
        } finally {
            vm.limpar()
        }
    }
}
