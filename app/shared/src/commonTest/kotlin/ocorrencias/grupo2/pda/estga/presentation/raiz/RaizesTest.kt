package ocorrencias.grupo2.pda.estga.presentation.raiz

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.InMemorySessionStore
import ocorrencias.grupo2.pda.estga.api.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class RaizesTest {
    private fun session(role: String) = Session(
        token = "token-de-teste",
        user = AuthUserResponse(1, "Utilizador", "teste@example.com", role),
    )

    @Test
    fun sincronizacaoSoCorreComSessaoAndroidEAppVisivel() = runTest {
        val store = InMemorySessionStore()
        val client = ApiClient(sessionStore = store)
        val chamadas = mutableListOf<String>()
        val vm = AppViewModel(Apis(client), store, StandardTestDispatcher(testScheduler)) {
            chamadas += it.user.role
        }

        try {
            vm.retomar()
            runCurrent()
            assertEquals(emptyList(), chamadas)

            store.save(session("GESTOR_ENTIDADE"))
            runCurrent()
            assertEquals(emptyList(), chamadas)

            store.save(session("CIDADAO"))
            runCurrent()
            vm.retomar()
            runCurrent()
            assertEquals(listOf("CIDADAO"), chamadas)

            advanceTimeBy(20_000)
            runCurrent()
            assertEquals(listOf("CIDADAO", "CIDADAO"), chamadas)

            vm.pausar()
            advanceTimeBy(40_000)
            assertEquals(2, chamadas.size)

            vm.retomar()
            runCurrent()
            assertEquals(3, chamadas.size)

            store.clear()
            advanceTimeBy(40_000)
            assertEquals(3, chamadas.size)
        } finally {
            vm.limpar()
            client.close()
        }
    }

    @Test
    fun pausaCancelaOperacaoEmCursoERetomaSemSobreposicao() = runTest {
        val store = InMemorySessionStore().apply { save(session("TECNICO")) }
        val client = ApiClient(sessionStore = store)
        val eventos = mutableListOf<String>()
        val vm = AppViewModel(Apis(client), store, StandardTestDispatcher(testScheduler)) {
            eventos += "início"
            try {
                awaitCancellation()
            } finally {
                eventos += "fim"
            }
        }

        try {
            vm.retomar()
            runCurrent()
            assertEquals(listOf("início"), eventos)

            vm.pausar()
            vm.retomar()
            runCurrent()
            assertEquals(listOf("início", "fim", "início"), eventos)

            vm.limpar()
            runCurrent()
            assertEquals(listOf("início", "fim", "início", "fim"), eventos)
        } finally {
            vm.limpar()
            client.close()
        }
    }

    @Test
    fun androidEscolheDestinoParaCadaPapelNaSessaoRecuperada() = runTest {
        val store = InMemorySessionStore()
        val client = ApiClient(sessionStore = store)
        try {
            val expected = mapOf(
                "CIDADAO" to DestinoApp.Publico,
                "TECNICO" to DestinoApp.Tecnico,
                "GESTOR_ENTIDADE" to DestinoApp.Login,
                "GESTOR_PLATAFORMA" to DestinoApp.Login,
                "DESCONHECIDO" to DestinoApp.Login,
            )
            for ((role, destino) in expected) {
                store.save(session(role))
                val vm = AppViewModel(Apis(client), store, StandardTestDispatcher(testScheduler))
                try {
                    runCurrent()
                    assertEquals(destino, vm.destino.value, role)
                    if (destino == DestinoApp.Login) {
                        assertNull(store.read(), role)
                        assertEquals(
                            if (role == "DESCONHECIDO") "Papel de utilizador não reconhecido."
                            else "Esta conta usa a aplicação desktop.",
                            vm.erro.value,
                        )
                    } else {
                        assertEquals(role, store.read()?.user?.role)
                        assertNull(vm.erro.value)
                    }
                } finally {
                    vm.limpar()
                }
            }
        } finally {
            client.close()
        }
    }

    @Test
    fun androidObservaLoginELimpezaDaSessao() = runTest {
        val store = InMemorySessionStore()
        val client = ApiClient(sessionStore = store)
        val vm = AppViewModel(Apis(client), store, StandardTestDispatcher(testScheduler))
        try {
            assertEquals(DestinoApp.Login, vm.destino.value)
            vm.continuarComoVisitante()
            assertEquals(DestinoApp.Publico, vm.destino.value)
            store.save(session("TECNICO"))
            runCurrent()
            assertEquals(DestinoApp.Tecnico, vm.destino.value)
            assertNull(vm.erro.value)
            store.clear() // Mesmo sinal usado por expiração (401) ou bloqueio de conta.
            runCurrent()
            assertEquals(DestinoApp.Login, vm.destino.value)
            store.save(session("GESTOR_ENTIDADE"))
            runCurrent()
            assertNull(store.read())
            assertEquals(DestinoApp.Login, vm.destino.value)
            assertEquals("Esta conta usa a aplicação desktop.", vm.erro.value)
            vm.limparErro()
            assertNull(vm.erro.value)
        } finally {
            vm.limpar()
            client.close()
        }
    }

    @Test
    fun desktopEncaminhaGestoresERecusaContasAndroid() = runTest {
        val store = InMemorySessionStore()
        val client = ApiClient(sessionStore = store)
        try {
            for ((role, expected) in mapOf(
                "CIDADAO" to DestinoDesktop.Login,
                "TECNICO" to DestinoDesktop.Login,
                "GESTOR_ENTIDADE" to DestinoDesktop.Entidade,
                "GESTOR_PLATAFORMA" to DestinoDesktop.Gestor,
                "DESCONHECIDO" to DestinoDesktop.Login,
            )) {
                store.save(session(role))
                val vm = DesktopViewModel(Apis(client), store, StandardTestDispatcher(testScheduler))
                try {
                    runCurrent()
                    assertEquals(expected, vm.destino.value, role)
                    if (expected == DestinoDesktop.Login) {
                        assertNull(store.read(), role)
                        assertEquals(
                            if (role == "DESCONHECIDO") "Papel de utilizador não reconhecido."
                            else "Esta conta usa a app Android",
                            vm.erro.value,
                        )
                    } else {
                        assertEquals(role, store.read()?.user?.role)
                        assertNull(vm.erro.value)
                    }
                } finally {
                    vm.limpar()
                }
            }
        } finally {
            client.close()
        }
    }

    @Test
    fun desktopObservaMudancasDePapelELimpezaDaSessao() = runTest {
        val store = InMemorySessionStore()
        val client = ApiClient(sessionStore = store)
        val vm = DesktopViewModel(Apis(client), store, StandardTestDispatcher(testScheduler))
        try {
            assertEquals(DestinoDesktop.Login, vm.destino.value)
            store.save(session("CIDADAO"))
            runCurrent()
            assertNull(store.read())
            assertEquals("Esta conta usa a app Android", vm.erro.value)
            store.save(session("GESTOR_ENTIDADE"))
            runCurrent()
            assertEquals(DestinoDesktop.Entidade, vm.destino.value)
            assertNull(vm.erro.value)
            store.clear()
            runCurrent()
            assertEquals(DestinoDesktop.Login, vm.destino.value)
            store.save(session("GESTOR_PLATAFORMA"))
            runCurrent()
            assertEquals(DestinoDesktop.Gestor, vm.destino.value)
            vm.terminarSessao()
            assertEquals(DestinoDesktop.Login, vm.destino.value)
            assertNull(store.read())
        } finally {
            vm.limpar()
            client.close()
        }
    }

    @Test
    fun limparCancelaAObservacaoDaSessaoSemApagarOLogin() = runTest {
        val store = InMemorySessionStore().apply { save(session("CIDADAO")) }
        val client = ApiClient(sessionStore = store)
        val android = AppViewModel(Apis(client), store, StandardTestDispatcher(testScheduler))
        try {
            android.limpar()
            runCurrent()
            assertEquals("CIDADAO", store.read()?.user?.role)
            store.clear()
            runCurrent()
            assertEquals(DestinoApp.Publico, android.destino.value)
        } finally {
            client.close()
        }
    }
}
