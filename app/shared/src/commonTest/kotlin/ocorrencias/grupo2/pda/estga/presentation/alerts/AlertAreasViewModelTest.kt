package ocorrencias.grupo2.pda.estga.presentation.alerts

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.DistritoDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AlertAreasViewModelTest {
    private val aveiro = DistritoDto("D1", "Aveiro")
    private val porto = DistritoDto("D2", "Porto")
    private val concelhoAveiro = GeoItemDto("C1", "Aveiro")
    private val concelhoOvar = GeoItemDto("C2", "Ovar")
    private val gloria = GeoItemDto("F1", "Glória")
    private val vera = GeoItemDto("F2", "Vera Cruz")
    private val esgueira = GeoItemDto("F3", "Esgueira")

    private fun area(freguesia: String, concelho: String, concelhoName: String) =
        AlertAreaDto(freguesia, "Freg $freguesia", concelho, concelhoName, "D1", "Aveiro")

    private class Fakes {
        var areas: AppResult<List<AlertAreaDto>> = AppResult.Success(emptyList())
        var areaCalls = 0
        var areasGate: (suspend () -> Unit)? = null
        var follows = mutableListOf<Pair<String, String>>()
        var followResult: AppResult<Unit> = AppResult.Success(Unit)
        var unfollows = mutableListOf<Pair<String, String>>()
        var unfollowResult: AppResult<Unit> = AppResult.Success(Unit)
        var distritos: AppResult<List<DistritoDto>> = AppResult.Success(emptyList())
        var distritoCalls = 0
        var concelhos: suspend (String) -> AppResult<List<GeoItemDto>> = { AppResult.Success(emptyList()) }
        var freguesias: suspend (String) -> AppResult<List<GeoItemDto>> = { AppResult.Success(emptyList()) }
    }

    private fun TestScope.vm(f: Fakes, authenticated: Boolean = true) = AlertAreasViewModel(
        listAreas = {
            f.areaCalls++
            val result = f.areas
            f.areasGate?.invoke()
            result
        },
        followArea = { type, id ->
            f.follows += type to id
            f.followResult
        },
        unfollowArea = { type, id ->
            f.unfollows += type to id
            f.unfollowResult
        },
        loadDistritos = {
            f.distritoCalls++
            f.distritos
        },
        loadConcelhos = { f.concelhos(it) },
        loadFreguesias = { f.freguesias(it) },
        isAuthenticated = authenticated,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `choosing a district loads its concelhos and clears the levels below`() = runTest {
        val f = Fakes()
        f.distritos = AppResult.Success(listOf(aveiro, porto))
        f.concelhos = { AppResult.Success(listOf(concelhoAveiro, concelhoOvar)) }
        f.freguesias = { AppResult.Success(listOf(gloria, vera)) }
        val vm = vm(f)
        try {
            vm.startNewArea()
            runCurrent()
            assertEquals(listOf(aveiro, porto), vm.state.value.distritos)

            vm.selectDistrito(aveiro)
            runCurrent()
            vm.selectConcelho(concelhoAveiro)
            runCurrent()
            vm.toggleFreguesia(gloria)
            assertEquals(listOf(gloria, vera), vm.state.value.freguesias)

            vm.selectDistrito(porto)
            assertNull(vm.state.value.selectedConcelho)
            assertTrue(vm.state.value.selectedFreguesias.isEmpty())
            assertTrue(vm.state.value.concelhos.isEmpty())
            assertTrue(vm.state.value.freguesias.isEmpty())
            runCurrent()
            assertEquals(2, vm.state.value.concelhos.size)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a late answer for another district is ignored`() = runTest {
        val f = Fakes()
        val slow = CompletableDeferred<AppResult<List<GeoItemDto>>>()
        f.concelhos = { id ->
            if (id == "D1") slow.await() else AppResult.Success(listOf(GeoItemDto("C9", "Porto")))
        }
        val vm = vm(f)
        try {
            vm.selectDistrito(aveiro)
            runCurrent()
            vm.selectDistrito(porto)
            runCurrent()
            slow.complete(AppResult.Success(listOf(concelhoAveiro)))
            runCurrent()

            assertEquals(listOf("C9"), vm.state.value.concelhos.map { it.id })
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a late answer for another concelho is ignored and Todos clears freguesias`() = runTest {
        val f = Fakes()
        val slow = CompletableDeferred<AppResult<List<GeoItemDto>>>()
        f.freguesias = { slow.await() }
        val vm = vm(f)
        try {
            vm.selectDistrito(aveiro)
            vm.selectConcelho(concelhoAveiro)
            runCurrent()
            vm.selectConcelho(null)
            runCurrent()
            slow.complete(AppResult.Success(listOf(gloria)))
            runCurrent()

            assertNull(vm.state.value.selectedConcelho)
            assertTrue(vm.state.value.freguesias.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `geo error reaches the form state`() = runTest {
        val f = Fakes()
        f.distritos = AppResult.NoConnection()
        f.concelhos = { AppResult.Rejected("Distrito inválido.", 400) }
        val vm = vm(f)
        try {
            vm.startNewArea()
            runCurrent()
            assertNotNull(vm.state.value.formError)

            vm.selectDistrito(aveiro)
            runCurrent()
            assertEquals("Distrito inválido.", vm.state.value.formError)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `startNewArea clears the selection and loads districts only when missing`() = runTest {
        val f = Fakes()
        f.distritos = AppResult.Success(listOf(aveiro))
        val vm = vm(f)
        try {
            vm.startNewArea()
            runCurrent()
            vm.selectDistrito(aveiro)
            runCurrent()
            vm.startNewArea()
            runCurrent()

            assertNull(vm.state.value.selectedDistrito)
            assertEquals(1, f.distritoCalls)
            assertEquals(listOf(aveiro), vm.state.value.distritos)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `saving sends the finest selected level`() = runTest {
        val f = Fakes()
        val vm = vm(f)
        try {
            vm.selectDistrito(aveiro)
            runCurrent()
            vm.saveArea()
            runCurrent()
            vm.consumeSaved()

            vm.selectConcelho(concelhoAveiro)
            runCurrent()
            vm.saveArea()
            runCurrent()
            vm.consumeSaved()

            vm.toggleFreguesia(gloria)
            vm.saveArea()
            runCurrent()

            assertEquals(
                listOf(
                    AlertAreaRequest.TYPE_DISTRITO to "D1",
                    AlertAreaRequest.TYPE_CONCELHO to "C1",
                    AlertAreaRequest.TYPE_FREGUESIA to "F1",
                ),
                f.follows,
            )
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `several freguesias are saved one request each, in the order they were marked`() = runTest {
        val f = Fakes()
        val vm = vm(f)
        try {
            runCurrent()
            val before = f.areaCalls
            vm.selectDistrito(aveiro)
            vm.selectConcelho(concelhoAveiro)
            runCurrent()
            vm.toggleFreguesia(vera)
            vm.toggleFreguesia(gloria)
            vm.toggleFreguesia(esgueira)
            vm.toggleFreguesia(gloria)
            vm.saveArea()
            runCurrent()

            assertEquals(
                listOf(AlertAreaRequest.TYPE_FREGUESIA to "F2", AlertAreaRequest.TYPE_FREGUESIA to "F3"),
                f.follows,
            )
            assertEquals(before + 1, f.areaCalls)
            assertTrue(vm.state.value.saved)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `Todas as freguesias clears the marked ones and saves the concelho`() = runTest {
        val f = Fakes()
        val vm = vm(f)
        try {
            vm.selectDistrito(aveiro)
            vm.selectConcelho(concelhoAveiro)
            runCurrent()
            vm.toggleFreguesia(gloria)
            vm.toggleFreguesia(vera)
            vm.selectAllFreguesias()
            assertTrue(vm.state.value.selectedFreguesias.isEmpty())
            vm.saveArea()
            runCurrent()

            assertEquals(listOf(AlertAreaRequest.TYPE_CONCELHO to "C1"), f.follows)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `a failed freguesia stays marked, the others are saved and the list reloads`() = runTest {
        val f = Fakes()
        var call = 0
        val vm = AlertAreasViewModel(
            listAreas = { f.areaCalls++; f.areas },
            followArea = { type, id ->
                f.follows += type to id
                if (++call == 2) AppResult.NoConnection() else AppResult.Success(Unit)
            },
            unfollowArea = { _, _ -> AppResult.Success(Unit) },
            loadDistritos = { AppResult.Success(emptyList()) },
            loadConcelhos = { AppResult.Success(emptyList()) },
            loadFreguesias = { AppResult.Success(emptyList()) },
            isAuthenticated = true,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        try {
            runCurrent()
            val before = f.areaCalls
            vm.selectDistrito(aveiro)
            vm.selectConcelho(concelhoAveiro)
            runCurrent()
            vm.toggleFreguesia(gloria)
            vm.toggleFreguesia(vera)
            vm.toggleFreguesia(esgueira)
            vm.saveArea()
            runCurrent()

            assertEquals(3, f.follows.size)
            assertEquals(before + 1, f.areaCalls)
            assertFalse(vm.state.value.saved)
            assertFalse(vm.state.value.isSaving)
            assertEquals(listOf(vera), vm.state.value.selectedFreguesias)
            assertTrue(vm.state.value.formError!!.contains("Vera Cruz"))

            vm.saveArea()
            runCurrent()
            assertEquals(AlertAreaRequest.TYPE_FREGUESIA to "F2", f.follows.last())
            assertTrue(vm.state.value.saved)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `saving without a district sends nothing and shows an error`() = runTest {
        val f = Fakes()
        val vm = vm(f)
        try {
            vm.saveArea()
            runCurrent()

            assertTrue(f.follows.isEmpty())
            assertNotNull(vm.state.value.formError)
            assertFalse(vm.state.value.saved)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `success reloads the areas and only then sets saved, ignoring repeated taps`() = runTest {
        val f = Fakes()
        val gate = CompletableDeferred<Unit>()
        val vm = vm(f)
        try {
            runCurrent()
            val before = f.areaCalls
            f.areas = AppResult.Success(listOf(area("F1", "C1", "Aveiro")))
            f.areasGate = { gate.await() }
            vm.selectDistrito(aveiro)
            runCurrent()

            vm.saveArea()
            vm.saveArea()
            runCurrent()
            assertTrue(vm.state.value.isSaving)
            assertFalse(vm.state.value.saved)

            gate.complete(Unit)
            runCurrent()

            assertEquals(1, f.follows.size)
            assertEquals(before + 1, f.areaCalls)
            assertTrue(vm.state.value.saved)
            assertFalse(vm.state.value.isSaving)
            assertEquals(1, vm.state.value.groups.size)

            vm.consumeSaved()
            assertFalse(vm.state.value.saved)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `error while saving does not set saved and keeps the selection`() = runTest {
        val f = Fakes()
        f.followResult = AppResult.Rejected("Área inválida.", 400)
        val vm = vm(f)
        try {
            vm.selectDistrito(aveiro)
            runCurrent()
            vm.saveArea()
            runCurrent()

            assertFalse(vm.state.value.saved)
            assertFalse(vm.state.value.isSaving)
            assertEquals("Área inválida.", vm.state.value.formError)
            assertEquals(aveiro, vm.state.value.selectedDistrito)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `areas are grouped by concelho in server order`() = runTest {
        val f = Fakes()
        f.areas = AppResult.Success(
            listOf(
                area("F1", "C1", "Aveiro"),
                area("F5", "C2", "Ovar"),
                area("F2", "C1", "Aveiro"),
            )
        )
        val vm = vm(f)
        try {
            runCurrent()

            val groups = vm.state.value.groups
            assertEquals(listOf("C1", "C2"), groups.map { it.concelhoId })
            assertEquals(listOf("F1", "F2"), groups[0].freguesias.map { it.freguesiaId })
            assertEquals("Ovar", groups[1].concelhoName)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `removing a group with one freguesia sends FREGUESIA and with several sends CONCELHO`() = runTest {
        val f = Fakes()
        f.areas = AppResult.Success(
            listOf(area("F1", "C1", "Aveiro"), area("F2", "C1", "Aveiro"), area("F5", "C2", "Ovar"))
        )
        val vm = vm(f)
        try {
            runCurrent()
            val (aveiroGroup, ovarGroup) = vm.state.value.groups

            vm.removeGroup(aveiroGroup)
            runCurrent()
            vm.removeGroup(ovarGroup)
            runCurrent()
            vm.removeFreguesia(aveiroGroup.freguesias.last())
            runCurrent()

            assertEquals(
                listOf(
                    AlertAreaRequest.TYPE_CONCELHO to "C1",
                    AlertAreaRequest.TYPE_FREGUESIA to "F5",
                    AlertAreaRequest.TYPE_FREGUESIA to "F2",
                ),
                f.unfollows,
            )
            assertTrue(vm.state.value.removing.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `removal reloads the areas and ignores taps while it runs`() = runTest {
        val f = Fakes()
        f.areas = AppResult.Success(listOf(area("F1", "C1", "Aveiro")))
        val vm = vm(f)
        try {
            runCurrent()
            val group = vm.state.value.groups.single()
            f.areas = AppResult.Success(emptyList())
            val gate = CompletableDeferred<Unit>()
            f.areasGate = { gate.await() }

            vm.removeGroup(group)
            vm.removeGroup(group)
            runCurrent()
            assertEquals(setOf(removalKey(group.removeType, group.removeId)), vm.state.value.removing)

            gate.complete(Unit)
            runCurrent()

            assertEquals(1, f.unfollows.size)
            assertTrue(vm.state.value.groups.isEmpty())
            assertTrue(vm.state.value.removing.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `error while removing keeps the area and shows the error`() = runTest {
        val f = Fakes()
        f.areas = AppResult.Success(listOf(area("F1", "C1", "Aveiro")))
        f.unfollowResult = AppResult.NoConnection()
        val vm = vm(f)
        try {
            runCurrent()
            vm.removeGroup(vm.state.value.groups.single())
            runCurrent()

            assertEquals(1, vm.state.value.groups.size)
            assertNotNull(vm.state.value.listError)
            assertTrue(vm.state.value.removing.isEmpty())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `an older areas answer arriving late does not overwrite a newer one`() = runTest {
        val f = Fakes()
        val slow = CompletableDeferred<Unit>()
        f.areas = AppResult.Success(listOf(area("F1", "C1", "Aveiro")))
        f.areasGate = { slow.await() }
        val vm = vm(f)
        try {
            runCurrent()
            f.areas = AppResult.Success(listOf(area("F5", "C2", "Ovar")))
            f.areasGate = null
            vm.reloadAreas()
            runCurrent()
            slow.complete(Unit)
            runCurrent()

            assertEquals(listOf("C2"), vm.state.value.groups.map { it.concelhoId })
            assertFalse(vm.state.value.isLoading)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `visitor makes no requests`() = runTest {
        val f = Fakes()
        val vm = vm(f, authenticated = false)
        try {
            vm.reloadAreas()
            vm.startNewArea()
            vm.saveArea()
            runCurrent()

            assertEquals(0, f.areaCalls)
            assertEquals(0, f.distritoCalls)
            assertTrue(f.follows.isEmpty())
        } finally {
            vm.limpar()
        }
    }
}
