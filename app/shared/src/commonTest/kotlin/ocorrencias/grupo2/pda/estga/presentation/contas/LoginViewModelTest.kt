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
    private val session = Session("token", AuthUserResponse(1, "Maria", "maria@example.com", "CIDADAO"))

    @Test
    fun `successful login delivers the session and clears the password`() = runTest {
        var receivedSession: Session? = null
        val vm = LoginViewModel(
            signIn = { email, password ->
                assertEquals("maria@example.com", email)
                assertEquals(" password ", password)
                AppResult.Success(session)
            },
            onLoginSuccess = { receivedSession = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onEmailChanged(" maria@example.com ")
            vm.onPasswordChanged(" password ")
            vm.submitLogin()
            runCurrent()

            assertEquals(session, receivedSession)
            assertEquals("", vm.state.value.password)
            assertNull(vm.state.value.error)
            assertFalse(vm.state.value.isSubmitting)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `invalid credentials display the server message`() = assertLoginError(
        AppResult.Rejected("Credenciais erradas", 401),
        "Credenciais erradas",
    )

    @Test
    fun `connection failure displays the form message`() = assertLoginError(
        AppResult.NoConnection(),
        "Sem ligação ao servidor",
    )

    @Test
    fun `login can only be submitted with both fields filled and no pending request`() = runTest {
        val response = CompletableDeferred<AppResult<Session>>()
        var requestCount = 0
        val vm = LoginViewModel(
            signIn = { _, _ ->
                requestCount++
                response.await()
            },
            onLoginSuccess = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            assertFalse(vm.state.value.canSubmit)
            vm.onEmailChanged("maria@example.com")
            vm.onPasswordChanged("   ")
            vm.submitLogin()
            runCurrent()
            assertFalse(vm.state.value.canSubmit)
            assertEquals(0, requestCount)

            vm.onPasswordChanged("password")
            assertTrue(vm.state.value.canSubmit)
            vm.submitLogin()
            assertTrue(vm.state.value.isSubmitting)
            assertFalse(vm.state.value.canSubmit)
            vm.submitLogin()
            runCurrent()
            assertEquals(1, requestCount)

            response.complete(AppResult.NoConnection())
            runCurrent()
            assertFalse(vm.state.value.isSubmitting)
            assertTrue(vm.state.value.canSubmit)
        } finally {
            vm.limpar()
        }
    }

    private fun assertLoginError(result: AppResult.Error, message: String) = runTest {
        var receivedSession: Session? = null
        val vm = LoginViewModel(
            signIn = { _, _ -> result },
            onLoginSuccess = { receivedSession = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onEmailChanged("maria@example.com")
            vm.onPasswordChanged("password")
            vm.submitLogin()
            runCurrent()

            assertEquals(message, vm.state.value.error)
            assertNull(receivedSession)
            assertTrue(vm.state.value.canSubmit)
            vm.onPasswordChanged("outra")
            assertNull(vm.state.value.error)
        } finally {
            vm.limpar()
        }
    }
}
