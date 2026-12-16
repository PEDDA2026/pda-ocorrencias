package ocorrencias.grupo2.pda.estga.screens

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.ChangePasswordRequest
import ocorrencias.grupo2.pda.estga.api.InMemorySessionStore
import ocorrencias.grupo2.pda.estga.api.Session
import ocorrencias.grupo2.pda.estga.api.UpdateProfileRequest
import ocorrencias.grupo2.pda.estga.presentation.contas.ContaPropriaCampo
import ocorrencias.grupo2.pda.estga.presentation.contas.ContaPropriaViewModel
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContaPropriaIntegrationTest {

    @Test
    fun `update profile 200 and change password 204 update sessionStore keeping bearer token`() = runBlocking {
        val lastAuthHeader = AtomicReference<String?>(null)
        val receivedProfile = AtomicReference<UpdateProfileRequest?>(null)
        val receivedPassword = AtomicReference<ChangePasswordRequest?>(null)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/contas/eu") { exchange ->
            exchange.use {
                lastAuthHeader.set(exchange.requestHeaders.getFirst("Authorization"))
                val reqBody = exchange.requestBody.readBytes().decodeToString()
                when (exchange.requestURI.path) {
                    "/contas/eu" -> {
                        assertEquals("PATCH", exchange.requestMethod)
                        val req = Json.decodeFromString<UpdateProfileRequest>(reqBody)
                        receivedProfile.set(req)
                        val responseBytes = Json.encodeToString(
                            AuthUserResponse(
                                id = 5,
                                name = req.name,
                                email = req.email.lowercase(),
                                role = "GESTOR_ENTIDADE",
                            )
                        ).encodeToByteArray()
                        exchange.responseHeaders.set("Content-Type", "application/json")
                        exchange.sendResponseHeaders(200, responseBytes.size.toLong())
                        exchange.responseBody.write(responseBytes)
                    }

                    "/contas/eu/password" -> {
                        assertEquals("PUT", exchange.requestMethod)
                        receivedPassword.set(Json.decodeFromString<ChangePasswordRequest>(reqBody))
                        exchange.sendResponseHeaders(204, -1L)
                    }

                    else -> exchange.sendResponseHeaders(404, -1L)
                }
            }
        }
        server.start()

        val store = InMemorySessionStore()
        store.save(
            Session(
                token = "jwt-entidade-123",
                user = AuthUserResponse(5, "Gestor Inicial", "entidade1@pda.pt", "GESTOR_ENTIDADE"),
            )
        )
        val client = ApiClient("http://127.0.0.1:${server.address.port}", store)
        val vm = ContaPropriaViewModel(
            api = Apis(client).auth,
            sessionStore = store,
            dispatcher = Dispatchers.Unconfined,
        )

        try {
            vm.alterar(ContaPropriaCampo.NOME, "Gestor Editado")
            vm.alterar(ContaPropriaCampo.EMAIL, "entidade1.novo@pda.pt")
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "pda12345")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaSenha123!")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaSenha123!")
            vm.aplicar()
            waitUntil { !vm.estado.value.aGuardar }

            assertEquals("Bearer jwt-entidade-123", lastAuthHeader.get())
            assertEquals(UpdateProfileRequest("Gestor Editado", "entidade1.novo@pda.pt"), receivedProfile.get())
            assertEquals(ChangePasswordRequest("pda12345", "NovaSenha123!"), receivedPassword.get())

            assertTrue(vm.estado.value.sucesso)
            assertNull(vm.estado.value.erro)
            assertEquals("", vm.estado.value.passwordAtual)
            assertEquals("", vm.estado.value.novaPassword)
            assertEquals("", vm.estado.value.confirmacao)

            val updatedSession = store.read()
            assertNotNull(updatedSession)
            assertEquals("jwt-entidade-123", updatedSession.token)
            assertEquals("Gestor Editado", updatedSession.user.name)
            assertEquals("entidade1.novo@pda.pt", updatedSession.user.email)
        } finally {
            vm.limpar()
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun `403 wrong current password and 409 duplicate email show server errors without clearing session`() =
        runBlocking {
            val profileStatus = AtomicInteger(200)
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/contas/eu") { exchange ->
                exchange.use {
                    when (exchange.requestURI.path) {
                        "/contas/eu" -> {
                            val status = profileStatus.get()
                            val body = if (status == 200) {
                                """{"id":7,"name":"Gestor Plataforma","email":"gestor@pda.pt","role":"GESTOR_PLATAFORMA"}"""
                            } else {
                                """{"codigo":409,"mensagem":"Já existe uma conta registada com este email.","codigoErro":null}"""
                            }.encodeToByteArray()
                            exchange.responseHeaders.set("Content-Type", "application/json")
                            exchange.sendResponseHeaders(status, body.size.toLong())
                            exchange.responseBody.write(body)
                        }

                        "/contas/eu/password" -> {
                            val body = """{"codigo":403,"mensagem":"A password atual está incorreta.","codigoErro":null}"""
                                .encodeToByteArray()
                            exchange.responseHeaders.set("Content-Type", "application/json")
                            exchange.sendResponseHeaders(403, body.size.toLong())
                            exchange.responseBody.write(body)
                        }

                        else -> exchange.sendResponseHeaders(404, -1L)
                    }
                }
            }
            server.start()

            val store = InMemorySessionStore()
            store.save(
                Session(
                    token = "jwt-admin-999",
                    user = AuthUserResponse(7, "Gestor Plataforma", "gestor@pda.pt", "GESTOR_PLATAFORMA"),
                )
            )
            val client = ApiClient("http://127.0.0.1:${server.address.port}", store)
            val vm = ContaPropriaViewModel(
                api = Apis(client).auth,
                sessionStore = store,
                dispatcher = Dispatchers.Unconfined,
            )

            try {
                // 1. Password atual errada → 403 mostra erro e NÃO limpa a sessão
                vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "Errada123!")
                vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaSenha123!")
                vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaSenha123!")
                vm.aplicar()
                waitUntil { !vm.estado.value.aGuardar }

                assertEquals("A password atual está incorreta.", vm.estado.value.erro)
                assertFalse(vm.estado.value.sucesso)
                assertEquals("jwt-admin-999", store.read()?.token)

                // 2. Email já usado → 409 mostra erro do servidor
                profileStatus.set(409)
                vm.cancelar()
                vm.alterar(ContaPropriaCampo.EMAIL, "cidadao1@pda.pt")
                vm.aplicar()
                waitUntil { !vm.estado.value.aGuardar }

                assertEquals("Já existe uma conta registada com este email.", vm.estado.value.erro)
                assertFalse(vm.estado.value.sucesso)
                assertEquals("jwt-admin-999", store.read()?.token)
            } finally {
                vm.limpar()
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
