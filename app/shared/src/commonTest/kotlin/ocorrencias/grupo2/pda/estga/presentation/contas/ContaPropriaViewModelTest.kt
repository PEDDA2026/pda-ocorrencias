package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ContaPropriaViewModelTest {

    @Test
    fun `initial state starts with user profile and empty password fields`() = runTest {
        val vm = ContaPropriaViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePassword = { _, _ -> error("not called") },
            initialName = "Gestor Entidade",
            initialEmail = "entidade1@pda.pt",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            val state = vm.estado.value
            assertEquals("Gestor Entidade", state.nome)
            assertEquals("entidade1@pda.pt", state.email)
            assertEquals("", state.passwordAtual)
            assertEquals("", state.novaPassword)
            assertEquals("", state.confirmacao)
            assertFalse(state.aGuardar)
            assertNull(state.erro)
            assertFalse(state.sucesso)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `cancel restores saved values clears passwords and makes no api calls`() = runTest {
        var profileCalls = 0
        var passwordCalls = 0
        val vm = ContaPropriaViewModel(
            updateProfile = { _, _ ->
                profileCalls++
                AppResult.Success(AuthUserResponse(1, "Novo", "novo@pda.pt", "GESTOR_ENTIDADE"))
            },
            changePassword = { _, _ ->
                passwordCalls++
                AppResult.Success(Unit)
            },
            initialName = "Original",
            initialEmail = "original@pda.pt",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterar(ContaPropriaCampo.NOME, "Alterado")
            vm.alterar(ContaPropriaCampo.EMAIL, "invalido")
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "pda12345")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "nova12345")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "diferente")
            vm.aplicar()
            runCurrent()
            assertNotNull(vm.estado.value.erro)

            vm.cancelar()

            val state = vm.estado.value
            assertEquals("Original", state.nome)
            assertEquals("original@pda.pt", state.email)
            assertEquals("", state.passwordAtual)
            assertEquals("", state.novaPassword)
            assertEquals("", state.confirmacao)
            assertNull(state.erro)
            assertFalse(state.sucesso)
            assertEquals(0, profileCalls)
            assertEquals(0, passwordCalls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `blank name or invalid email is rejected before calling api`() = runTest {
        var profileCalls = 0
        val vm = ContaPropriaViewModel(
            updateProfile = { _, _ ->
                profileCalls++
                AppResult.Success(AuthUserResponse(1, "Nome", "ok@pda.pt", "GESTOR_PLATAFORMA"))
            },
            changePassword = { _, _ -> AppResult.Success(Unit) },
            initialName = "Gestor",
            initialEmail = "gestor@pda.pt",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterar(ContaPropriaCampo.NOME, "   ")
            vm.aplicar()
            runCurrent()
            assertEquals("O nome é obrigatório.", vm.estado.value.erro)
            assertEquals(0, profileCalls)

            vm.alterar(ContaPropriaCampo.NOME, "Gestor")
            assertNull(vm.estado.value.erro)
            vm.alterar(ContaPropriaCampo.EMAIL, "email-invalido")
            vm.aplicar()
            runCurrent()
            assertEquals("Introduz um endereço de email válido.", vm.estado.value.erro)
            assertEquals(0, profileCalls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `mismatched confirmation short password or missing current password never calls api`() = runTest {
        var profileCalls = 0
        var passwordCalls = 0
        val vm = ContaPropriaViewModel(
            updateProfile = { name, email ->
                profileCalls++
                AppResult.Success(AuthUserResponse(1, name, email, "GESTOR_PLATAFORMA"))
            },
            changePassword = { _, _ ->
                passwordCalls++
                AppResult.Success(Unit)
            },
            initialName = "Gestor",
            initialEmail = "gestor@pda.pt",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            // 1. Confirmação diferente não envia nada
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "pda12345")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaPassword123")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "OutraPassword123")
            vm.aplicar()
            runCurrent()
            assertEquals("A confirmação da password não coincide.", vm.estado.value.erro)
            assertEquals(0, profileCalls)
            assertEquals(0, passwordCalls)

            // 2. Nova password curta não envia nada
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "curta")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "curta")
            vm.aplicar()
            runCurrent()
            assertEquals("A nova password deve ter pelo menos 8 caracteres.", vm.estado.value.erro)
            assertEquals(0, profileCalls)
            assertEquals(0, passwordCalls)

            // 3. Sem password atual não envia nada
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaPassword123")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaPassword123")
            vm.aplicar()
            runCurrent()
            assertEquals("Indica a password atual para alterar a password.", vm.estado.value.erro)
            assertEquals(0, profileCalls)
            assertEquals(0, passwordCalls)

            // 4. Apenas confirmação preenchida sem nova password não envia nada
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "pda12345")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaPassword123")
            vm.aplicar()
            runCurrent()
            assertEquals("Indica a nova password.", vm.estado.value.erro)
            assertEquals(0, profileCalls)
            assertEquals(0, passwordCalls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `updating only profile skips changePassword updates session and sets new cancel baseline`() = runTest {
        var profileCalls = 0
        var passwordCalls = 0
        var lastUpdatedUser: AuthUserResponse? = null

        val vm = ContaPropriaViewModel(
            updateProfile = { name, email ->
                profileCalls++
                assertEquals("Novo Nome", name)
                assertEquals("novo@pda.pt", email)
                AppResult.Success(AuthUserResponse(2, name, email, "GESTOR_ENTIDADE"))
            },
            changePassword = { _, _ ->
                passwordCalls++
                AppResult.Success(Unit)
            },
            initialName = "Antigo Nome",
            initialEmail = "antigo@pda.pt",
            onProfileUpdated = { lastUpdatedUser = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterar(ContaPropriaCampo.NOME, "  Novo Nome  ")
            vm.alterar(ContaPropriaCampo.EMAIL, "  novo@pda.pt ")
            vm.aplicar()
            runCurrent()

            assertEquals(1, profileCalls)
            assertEquals(0, passwordCalls)
            assertEquals(AuthUserResponse(2, "Novo Nome", "novo@pda.pt", "GESTOR_ENTIDADE"), lastUpdatedUser)
            assertTrue(vm.estado.value.sucesso)
            assertNull(vm.estado.value.erro)
            assertFalse(vm.estado.value.aGuardar)

            // Editar novamente limpa sucesso e cancelar volta ao novo baseline guardado
            vm.alterar(ContaPropriaCampo.NOME, "Temporário")
            assertFalse(vm.estado.value.sucesso)
            vm.cancelar()
            assertEquals("Novo Nome", vm.estado.value.nome)
            assertEquals("novo@pda.pt", vm.estado.value.email)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `updating profile and password invokes both apis and clears password fields`() = runTest {
        val callOrder = mutableListOf<String>()
        var updatedUser: AuthUserResponse? = null

        val vm = ContaPropriaViewModel(
            updateProfile = { name, email ->
                callOrder += "profile:$name:$email"
                AppResult.Success(AuthUserResponse(1, name, email, "GESTOR_PLATAFORMA"))
            },
            changePassword = { current, next ->
                callOrder += "password:$current:$next"
                AppResult.Success(Unit)
            },
            initialName = "Gestor",
            initialEmail = "gestor@pda.pt",
            onProfileUpdated = { updatedUser = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterar(ContaPropriaCampo.NOME, "Gestor Atualizado")
            vm.alterar(ContaPropriaCampo.EMAIL, "gestor.novo@pda.pt")
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "pda12345")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaSenha123!")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaSenha123!")
            vm.aplicar()
            runCurrent()

            assertEquals(
                listOf(
                    "profile:Gestor Atualizado:gestor.novo@pda.pt",
                    "password:pda12345:NovaSenha123!",
                ),
                callOrder,
            )
            assertEquals("gestor.novo@pda.pt", updatedUser?.email)
            val state = vm.estado.value
            assertTrue(state.sucesso)
            assertNull(state.erro)
            assertEquals("", state.passwordAtual)
            assertEquals("", state.novaPassword)
            assertEquals("", state.confirmacao)
            assertFalse(state.aGuardar)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `duplicate email error shows server message and does not call changePassword`() = runTest {
        var passwordCalls = 0
        var updatedUser: AuthUserResponse? = null

        val vm = ContaPropriaViewModel(
            updateProfile = { _, _ ->
                AppResult.Rejected("Já existe uma conta registada com este email.", 409)
            },
            changePassword = { _, _ ->
                passwordCalls++
                AppResult.Success(Unit)
            },
            initialName = "Gestor",
            initialEmail = "gestor@pda.pt",
            onProfileUpdated = { updatedUser = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterar(ContaPropriaCampo.EMAIL, "em.uso@pda.pt")
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "pda12345")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaSenha123!")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaSenha123!")
            vm.aplicar()
            runCurrent()

            assertEquals("Já existe uma conta registada com este email.", vm.estado.value.erro)
            assertFalse(vm.estado.value.sucesso)
            assertFalse(vm.estado.value.aGuardar)
            assertEquals(0, passwordCalls)
            assertNull(updatedUser)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `wrong current password displays server error while keeping persisted profile synced`() = runTest {
        var updatedUser: AuthUserResponse? = null

        val vm = ContaPropriaViewModel(
            updateProfile = { name, email ->
                AppResult.Success(AuthUserResponse(1, name, email, "GESTOR_ENTIDADE"))
            },
            changePassword = { _, _ ->
                AppResult.Rejected("A password atual está incorreta.", 403)
            },
            initialName = "Antigo",
            initialEmail = "antigo@pda.pt",
            onProfileUpdated = { updatedUser = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.alterar(ContaPropriaCampo.NOME, "Guardado")
            vm.alterar(ContaPropriaCampo.EMAIL, "guardado@pda.pt")
            vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, "errada123")
            vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, "NovaSenha123!")
            vm.alterar(ContaPropriaCampo.CONFIRMACAO, "NovaSenha123!")
            vm.aplicar()
            runCurrent()

            assertEquals("A password atual está incorreta.", vm.estado.value.erro)
            assertFalse(vm.estado.value.sucesso)
            assertEquals("Guardado", updatedUser?.name)
            assertEquals("guardado@pda.pt", updatedUser?.email)

            // Cancelar mantém o perfil que já foi efetivamente gravado na BD
            vm.cancelar()
            assertEquals("Guardado", vm.estado.value.nome)
            assertEquals("guardado@pda.pt", vm.estado.value.email)
            assertEquals("", vm.estado.value.passwordAtual)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `connection failure displays readable error and re-enables form`() = runTest {
        val vm = ContaPropriaViewModel(
            updateProfile = { _, _ -> AppResult.NoConnection() },
            changePassword = { _, _ -> AppResult.Success(Unit) },
            initialName = "Gestor",
            initialEmail = "gestor@pda.pt",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.aplicar()
            runCurrent()

            assertEquals("Sem ligação ao servidor.", vm.estado.value.erro)
            assertFalse(vm.estado.value.sucesso)
            assertFalse(vm.estado.value.aGuardar)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `concurrent aplicar calls are ignored while request is in flight`() = runTest {
        val pending = CompletableDeferred<AppResult<AuthUserResponse>>()
        var profileCalls = 0

        val vm = ContaPropriaViewModel(
            updateProfile = { _, _ ->
                profileCalls++
                pending.await()
            },
            changePassword = { _, _ -> AppResult.Success(Unit) },
            initialName = "Gestor",
            initialEmail = "gestor@pda.pt",
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.aplicar()
            assertTrue(vm.estado.value.aGuardar)

            // Segundo clique e cancelar enquanto guarda são ignorados
            vm.aplicar()
            vm.cancelar()
            runCurrent()
            assertEquals(1, profileCalls)

            pending.complete(AppResult.Success(AuthUserResponse(1, "Gestor", "gestor@pda.pt", "GESTOR_PLATAFORMA")))
            runCurrent()

            assertFalse(vm.estado.value.aGuardar)
            assertTrue(vm.estado.value.sucesso)
        } finally {
            vm.limpar()
        }
    }
}
