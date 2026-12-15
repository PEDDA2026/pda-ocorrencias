package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val sessao = Session("token", AuthUserResponse(1, "Maria", "maria@example.com", "CIDADAO"))

    @Test
    fun sucessoEntregaSessaoELimpaPassword() = runTest {
        var recebida: Session? = null
        val vm = LoginViewModel(
            entrar = { email, password ->
                assertEquals("maria@example.com", email)
                assertEquals(" password ", password)
                AppResult.Success(sessao)
            },
            aoEntrar = { recebida = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterarEmail(" maria@example.com ")
            vm.alterarPassword(" password ")
            vm.entrar()
            runCurrent()

            assertEquals(sessao, recebida)
            assertEquals("", vm.estado.value.password)
            assertNull(vm.estado.value.erro)
            assertFalse(vm.estado.value.aEnviar)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun credenciaisErradasMostramMensagemDoServidor() = verificarErro(
        AppResult.Rejected("Credenciais erradas", 401),
        "Credenciais erradas",
    )

    @Test
    fun falhaDeLigacaoMostraMensagemDoFormulario() = verificarErro(
        AppResult.NoConnection(),
        "Sem ligação ao servidor",
    )

    @Test
    fun soPodeEntrarComCamposPreenchidosESemPedidoEmCurso() = runTest {
        val resposta = CompletableDeferred<AppResult<Session>>()
        var pedidos = 0
        val vm = LoginViewModel(
            entrar = { _, _ ->
                pedidos++
                resposta.await()
            },
            aoEntrar = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            assertFalse(vm.estado.value.podeEntrar)
            vm.alterarEmail("maria@example.com")
            vm.alterarPassword("   ")
            vm.entrar()
            runCurrent()
            assertFalse(vm.estado.value.podeEntrar)
            assertEquals(0, pedidos)

            vm.alterarPassword("password")
            assertTrue(vm.estado.value.podeEntrar)
            vm.entrar()
            assertTrue(vm.estado.value.aEnviar)
            assertFalse(vm.estado.value.podeEntrar)
            vm.entrar()
            runCurrent()
            assertEquals(1, pedidos)

            resposta.complete(AppResult.NoConnection())
            runCurrent()
            assertFalse(vm.estado.value.aEnviar)
            assertTrue(vm.estado.value.podeEntrar)
        } finally {
            vm.limpar()
        }
    }

    private fun verificarErro(resultado: AppResult.Error, mensagem: String) = runTest {
        var recebida: Session? = null
        val vm = LoginViewModel(
            entrar = { _, _ -> resultado },
            aoEntrar = { recebida = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterarEmail("maria@example.com")
            vm.alterarPassword("password")
            vm.entrar()
            runCurrent()

            assertEquals(mensagem, vm.estado.value.erro)
            assertNull(recebida)
            assertTrue(vm.estado.value.podeEntrar)
            vm.alterarPassword("outra")
            assertNull(vm.estado.value.erro)
        } finally {
            vm.limpar()
        }
    }
}
