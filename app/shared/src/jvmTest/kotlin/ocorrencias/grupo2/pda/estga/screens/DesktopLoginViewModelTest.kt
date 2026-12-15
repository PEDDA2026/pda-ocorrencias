package ocorrencias.grupo2.pda.estga.screens

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.InMemorySessionStore
import ocorrencias.grupo2.pda.estga.presentation.raiz.DesktopViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.DestinoDesktop
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DesktopLoginViewModelTest {

    @Test
    fun `login rejects blank fields before calling api`() {
        val store = InMemorySessionStore()
        val client = ApiClient("http://127.0.0.1:1", store)
        val loginVm = DesktopLoginViewModel(Apis(client).auth, store, Dispatchers.Unconfined)
        try {
            loginVm.onLoginClicked()
            assertEquals("Introduz o email e a palavra-passe.", loginVm.uiState.value.errorMessage)
            assertFalse(loginVm.uiState.value.isLoading)
        } finally {
            loginVm.limpar()
            client.close()
        }
    }

    @Test
    fun `login accepts managers and refuses citizen accounts without locking form`() = runBlocking {
        val nextRole = AtomicReference("CIDADAO")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/contas/sessao") { exchange ->
            exchange.use {
                val role = nextRole.get()
                val body = """
                    {
                      "token": "jwt-$role",
                      "tokenType": "Bearer",
                      "expiresIn": 3600,
                      "user": {
                        "id": 10,
                        "name": "Utilizador $role",
                        "email": "user@ocorrencias.pt",
                        "role": "$role"
                      }
                    }
                """.trimIndent().encodeToByteArray()
                exchange.responseHeaders.set("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.write(body)
            }
        }
        server.start()

        val store = InMemorySessionStore()
        val client = ApiClient("http://127.0.0.1:${server.address.port}", store)
        val apis = Apis(client)
        val rootVm = DesktopViewModel(apis, store, Dispatchers.Unconfined)
        val loginVm = DesktopLoginViewModel(apis.auth, store, Dispatchers.Unconfined)

        try {
            // 1. Cidadão é recusado e o formulário permanece interativo
            nextRole.set("CIDADAO")
            loginVm.onEmailChanged("cidadao@ocorrencias.pt")
            loginVm.onPasswordChanged("SenhaForte123")
            loginVm.onLoginClicked()
            waitUntil { !loginVm.uiState.value.isLoading }

            assertEquals(DestinoDesktop.Login, rootVm.destino.value)
            assertEquals("Esta conta usa a app Android", rootVm.erro.value)
            assertNull(store.read())
            assertFalse(loginVm.uiState.value.isLoading)

            // 2. Gestor de entidade entra no painel de entidade
            nextRole.set("GESTOR_ENTIDADE")
            rootVm.limparErro()
            loginVm.onEmailChanged("entidade@ocorrencias.pt")
            loginVm.onPasswordChanged("SenhaForte123")
            loginVm.onLoginClicked()
            waitUntil { rootVm.destino.value == DestinoDesktop.Entidade && !loginVm.uiState.value.isLoading }

            assertEquals(DestinoDesktop.Entidade, rootVm.destino.value)
            assertNull(rootVm.erro.value)
            assertNotNull(store.read())
            assertEquals("", loginVm.uiState.value.password)

            // 3. Logout regressa ao login e gestor da plataforma entra no painel de gestor
            rootVm.terminarSessao()
            assertEquals(DestinoDesktop.Login, rootVm.destino.value)

            nextRole.set("GESTOR_PLATAFORMA")
            loginVm.onEmailChanged("admin@ocorrencias.pt")
            loginVm.onPasswordChanged("SenhaForte123")
            loginVm.onLoginClicked()
            waitUntil { rootVm.destino.value == DestinoDesktop.Gestor && !loginVm.uiState.value.isLoading }

            assertEquals(DestinoDesktop.Gestor, rootVm.destino.value)
            assertEquals("GESTOR_PLATAFORMA", store.read()?.user?.role)
        } finally {
            loginVm.limpar()
            rootVm.limpar()
            client.close()
            server.stop(0)
        }
    }

    private suspend fun waitUntil(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            delay(20)
        }
    }
}
