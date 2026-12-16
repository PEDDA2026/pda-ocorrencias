package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CreateAccountViewModelTest {
    private val session = Session(
        token = "jwt-token",
        user = AuthUserResponse(10, "Ana Silva", "ana@exemplo.pt", "CIDADAO"),
    )

    @Test
    fun `empty fields report per-field errors and do not submit`() = runTest {
        var requestCount = 0
        val vm = CreateAccountViewModel(
            register = { _, _, _ ->
                requestCount++
                AppResult.Success(session)
            },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            val state = vm.state.value
            assertNotNull(state.fieldErrors[CreateAccountField.NAME])
            assertNotNull(state.fieldErrors[CreateAccountField.EMAIL])
            assertNotNull(state.fieldErrors[CreateAccountField.PASSWORD])
            assertNotNull(state.fieldErrors[CreateAccountField.CONFIRM_PASSWORD])
            assertNull(state.generalError)
            assertFalse(state.isSubmitting)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `invalid email does not submit`() = runTest {
        var requestCount = 0
        val vm = CreateAccountViewModel(
            register = { _, _, _ ->
                requestCount++
                AppResult.Success(session)
            },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana-without-domain")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            assertEquals(setOf(CreateAccountField.EMAIL), vm.state.value.fieldErrors.keys)
            assertNull(vm.state.value.generalError)

            vm.updateField(CreateAccountField.EMAIL, "ana@localhost")
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            assertEquals(setOf(CreateAccountField.EMAIL), vm.state.value.fieldErrors.keys)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `mismatched passwords do not submit`() = runTest {
        var requestCount = 0
        val vm = CreateAccountViewModel(
            register = { _, _, _ ->
                requestCount++
                AppResult.Success(session)
            },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "different123")
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            assertEquals(setOf(CreateAccountField.CONFIRM_PASSWORD), vm.state.value.fieldErrors.keys)
            assertNull(vm.state.value.generalError)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `password shorter than 8 chars or over 72 bytes does not submit`() = runTest {
        var requestCount = 0
        val vm = CreateAccountViewModel(
            register = { _, _, _ ->
                requestCount++
                AppResult.Success(session)
            },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "short12")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "short12")
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            assertEquals(setOf(CreateAccountField.PASSWORD), vm.state.value.fieldErrors.keys)

            val longPassword = "a".repeat(AccountValidation.MAX_PASSWORD_BYTES + 1)
            vm.updateField(CreateAccountField.PASSWORD, longPassword)
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, longPassword)
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            assertEquals(setOf(CreateAccountField.PASSWORD), vm.state.value.fieldErrors.keys)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `name longer than 100 chars does not submit`() = runTest {
        var requestCount = 0
        val vm = CreateAccountViewModel(
            register = { _, _, _ ->
                requestCount++
                AppResult.Success(session)
            },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "A".repeat(AccountValidation.MAX_NAME_LENGTH + 1))
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")
            vm.createAccount()
            runCurrent()

            assertEquals(0, requestCount)
            assertEquals(setOf(CreateAccountField.NAME), vm.state.value.fieldErrors.keys)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `updating a field clears its error and the general error`() = runTest {
        val vm = CreateAccountViewModel(
            register = { _, _, _ -> AppResult.Rejected("Já existe uma conta com este email.", 409) },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.createAccount()
            assertEquals(4, vm.state.value.fieldErrors.size)

            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            assertNull(vm.state.value.fieldErrors[CreateAccountField.EMAIL])
            assertNotNull(vm.state.value.fieldErrors[CreateAccountField.NAME])

            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            assertNull(vm.state.value.fieldErrors[CreateAccountField.PASSWORD])
            assertNull(vm.state.value.fieldErrors[CreateAccountField.CONFIRM_PASSWORD])

            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")
            vm.createAccount()
            runCurrent()

            assertEquals("Já existe uma conta com este email.", vm.state.value.generalError)

            vm.updateField(CreateAccountField.EMAIL, "other@exemplo.pt")
            assertNull(vm.state.value.generalError)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `successful registration trims name and email delivers session and clears passwords`() = runTest {
        var receivedSession: Session? = null
        val vm = CreateAccountViewModel(
            register = { name, email, password ->
                assertEquals("Ana Silva", name)
                assertEquals("ana@exemplo.pt", email)
                assertEquals(" secret123 ", password)
                AppResult.Success(session)
            },
            onAccountCreated = { receivedSession = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "  Ana Silva  ")
            vm.updateField(CreateAccountField.EMAIL, "  ana@exemplo.pt  ")
            vm.updateField(CreateAccountField.PASSWORD, " secret123 ")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, " secret123 ")
            vm.createAccount()
            runCurrent()

            assertEquals(session, receivedSession)
            val state = vm.state.value
            assertEquals("", state.password)
            assertEquals("", state.confirmPassword)
            assertTrue(state.fieldErrors.isEmpty())
            assertNull(state.generalError)
            assertFalse(state.isSubmitting)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `server error such as duplicate email shows general error without creating session`() = runTest {
        var receivedSession: Session? = null
        val vm = CreateAccountViewModel(
            register = { _, _, _ -> AppResult.Rejected("Já existe uma conta com este email.", 409) },
            onAccountCreated = { receivedSession = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")
            vm.createAccount()
            runCurrent()

            assertNull(receivedSession)
            val state = vm.state.value
            assertEquals("Já existe uma conta com este email.", state.generalError)
            assertEquals("secret123", state.password)
            assertEquals("secret123", state.confirmPassword)
            assertFalse(state.isSubmitting)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `connection failure shows general error`() = runTest {
        var receivedSession: Session? = null
        val vm = CreateAccountViewModel(
            register = { _, _, _ -> AppResult.NoConnection() },
            onAccountCreated = { receivedSession = it },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")
            vm.createAccount()
            runCurrent()

            assertNull(receivedSession)
            assertEquals("Sem ligação ao servidor.", vm.state.value.generalError)
            assertFalse(vm.state.value.isSubmitting)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `session persistence error shows general error and finishes submitting`() = runTest {
        val vm = CreateAccountViewModel(
            register = { _, _, _ -> AppResult.Success(session) },
            onAccountCreated = { throw IllegalStateException("disk full") },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")
            vm.createAccount()
            runCurrent()

            assertEquals(
                "Não foi possível guardar a sessão neste dispositivo.",
                vm.state.value.generalError,
            )
            assertFalse(vm.state.value.isSubmitting)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `in-flight request prevents duplicate submissions`() = runTest {
        val response = CompletableDeferred<AppResult<Session>>()
        var requestCount = 0
        val vm = CreateAccountViewModel(
            register = { _, _, _ ->
                requestCount++
                response.await()
            },
            onAccountCreated = {},
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.updateField(CreateAccountField.NAME, "Ana Silva")
            vm.updateField(CreateAccountField.EMAIL, "ana@exemplo.pt")
            vm.updateField(CreateAccountField.PASSWORD, "secret123")
            vm.updateField(CreateAccountField.CONFIRM_PASSWORD, "secret123")

            vm.createAccount()
            assertTrue(vm.state.value.isSubmitting)
            vm.createAccount()
            runCurrent()
            assertEquals(1, requestCount)

            response.complete(AppResult.Success(session))
            runCurrent()
            assertFalse(vm.state.value.isSubmitting)
        } finally {
            vm.limpar()
        }
    }
}
