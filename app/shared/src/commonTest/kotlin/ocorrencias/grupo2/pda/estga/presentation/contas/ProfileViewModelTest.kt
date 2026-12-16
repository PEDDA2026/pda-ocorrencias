package ocorrencias.grupo2.pda.estga.presentation.contas

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.InMemorySessionStore
import ocorrencias.grupo2.pda.estga.api.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val citizen = AuthUserResponse(1, "Ana Silva", "ana@pda.pt", "CIDADAO")

    @Test
    fun `initial state reflects authenticated user and visitor state`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val authVm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = dispatcher,
        )
        val guestVm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { error("not called") },
            initialUser = null,
            dispatcher = dispatcher,
        )

        try {
            assertTrue(authVm.state.value.isAuthenticated)
            assertEquals("Ana Silva", authVm.state.value.name)
            assertEquals("ana@pda.pt", authVm.state.value.email)
            assertEquals("Ana Silva", authVm.state.value.savedName)
            assertEquals("ana@pda.pt", authVm.state.value.savedEmail)
            assertFalse(authVm.state.value.hasProfileChanges)

            assertFalse(guestVm.state.value.isAuthenticated)
            assertEquals("", guestVm.state.value.name)
            assertEquals("", guestVm.state.value.email)
        } finally {
            authVm.limpar()
            guestVm.limpar()
        }
    }

    @Test
    fun `cancelling profile edit restores saved values without calling api`() = runTest {
        var calls = 0
        val vm = ProfileViewModel(
            updateProfile = { _, _ ->
                calls++
                AppResult.Success(citizen)
            },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onNameChanged("Novo Nome")
            vm.onEmailChanged("invalido")
            assertTrue(vm.state.value.hasProfileChanges)
            vm.saveProfile()
            runCurrent()
            assertNotNull(vm.state.value.profileError)

            vm.cancelProfileEdit()

            assertEquals("Ana Silva", vm.state.value.name)
            assertEquals("ana@pda.pt", vm.state.value.email)
            assertNull(vm.state.value.profileError)
            assertNull(vm.state.value.profileSuccess)
            assertFalse(vm.state.value.hasProfileChanges)
            assertEquals(0, calls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `invalid name or email is rejected before calling api`() = runTest {
        var calls = 0
        val vm = ProfileViewModel(
            updateProfile = { _, _ ->
                calls++
                AppResult.Success(citizen)
            },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onNameChanged("   ")
            vm.saveProfile()
            runCurrent()
            assertEquals("O nome é obrigatório.", vm.state.value.profileError)

            vm.onNameChanged("a".repeat(101))
            vm.saveProfile()
            runCurrent()
            assertNotNull(vm.state.value.profileError)

            vm.onNameChanged("Ana Silva")
            vm.onEmailChanged("email-sem-dominio")
            vm.saveProfile()
            runCurrent()
            assertEquals("Introduz um endereço de email válido.", vm.state.value.profileError)
            assertEquals(0, calls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `saving valid profile persists updated user and keeps jwt token`() = runTest {
        val store = InMemorySessionStore().apply { save(Session("jwt-123", citizen)) }
        val updated = citizen.copy(name = "Ana Costa", email = "ana.costa@pda.pt")
        val vm = ProfileViewModel(
            updateProfile = { name, email ->
                assertEquals("Ana Costa", name)
                assertEquals("ana.costa@pda.pt", email)
                AppResult.Success(updated)
            },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            onProfileUpdated = { user ->
                store.read()?.let { store.save(it.copy(user = user)) }
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onNameChanged("  Ana Costa  ")
            vm.onEmailChanged("  ana.costa@pda.pt ")
            vm.saveProfile()
            runCurrent()

            assertEquals("Ana Costa", vm.state.value.savedName)
            assertEquals("ana.costa@pda.pt", vm.state.value.savedEmail)
            assertEquals("Alterações guardadas com sucesso.", vm.state.value.profileSuccess)
            assertNull(vm.state.value.profileError)
            assertFalse(vm.state.value.isSavingProfile)
            assertEquals(Session("jwt-123", updated), store.read())
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `duplicate email error from server keeps saved profile unchanged`() = runTest {
        val vm = ProfileViewModel(
            updateProfile = { _, _ -> AppResult.Rejected("Email já em uso.", 409) },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onEmailChanged("outro@pda.pt")
            vm.saveProfile()
            runCurrent()

            assertEquals("Email já em uso.", vm.state.value.profileError)
            assertNull(vm.state.value.profileSuccess)
            assertEquals("ana@pda.pt", vm.state.value.savedEmail)
            assertEquals("outro@pda.pt", vm.state.value.email)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `password validation blocks short password missing current or mismatched confirmation before api`() = runTest {
        var calls = 0
        val vm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { _, _ ->
                calls++
                AppResult.Success(Unit)
            },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onNewPasswordChanged("nova12345")
            vm.onConfirmPasswordChanged("nova12345")
            vm.changePassword()
            runCurrent()
            assertEquals("Indica a password atual para alterar a password.", vm.state.value.passwordError)

            vm.onCurrentPasswordChanged("atual1234")
            vm.onNewPasswordChanged("curta")
            vm.onConfirmPasswordChanged("curta")
            vm.changePassword()
            runCurrent()
            assertEquals("A nova password deve ter pelo menos 8 caracteres.", vm.state.value.passwordError)

            vm.onNewPasswordChanged("nova12345")
            vm.onConfirmPasswordChanged("diferente")
            vm.changePassword()
            runCurrent()
            assertEquals("A confirmação da password não coincide.", vm.state.value.passwordError)
            assertEquals(0, calls)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `wrong current password displays server error without changing password`() = runTest {
        val vm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { _, _ -> AppResult.Rejected("A password atual está incorreta.", 403) },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onCurrentPasswordChanged("errada123")
            vm.onNewPasswordChanged("nova12345")
            vm.onConfirmPasswordChanged("nova12345")
            vm.changePassword()
            runCurrent()

            assertEquals("A password atual está incorreta.", vm.state.value.passwordError)
            assertFalse(vm.state.value.passwordChanged)
            assertEquals("errada123", vm.state.value.currentPassword)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `successful password change clears password fields and signals completion`() = runTest {
        val vm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { current, new ->
                assertEquals("atual1234", current)
                assertEquals("nova12345", new)
                AppResult.Success(Unit)
            },
            deleteAccountRequest = { error("not called") },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.onCurrentPasswordChanged("atual1234")
            vm.onNewPasswordChanged("nova12345")
            vm.onConfirmPasswordChanged("nova12345")
            vm.changePassword()
            runCurrent()

            assertTrue(vm.state.value.passwordChanged)
            assertEquals("", vm.state.value.currentPassword)
            assertEquals("", vm.state.value.newPassword)
            assertEquals("", vm.state.value.confirmPassword)
            assertNull(vm.state.value.passwordError)
            assertEquals("Password alterada com sucesso.", vm.state.value.profileSuccess)

            vm.consumePasswordChanged()
            assertFalse(vm.state.value.passwordChanged)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `deleting account calls api and clears session only on success`() = runTest {
        var deletedCalls = 0
        var sessionCleared = false
        val vm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = {
                deletedCalls++
                AppResult.Success(Unit)
            },
            initialUser = citizen,
            onAccountDeleted = { sessionCleared = true },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.deleteAccount()
            runCurrent()

            assertEquals(1, deletedCalls)
            assertTrue(sessionCleared)
            assertNull(vm.state.value.deleteError)
            assertFalse(vm.state.value.isDeletingAccount)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `delete account failure shows error and preserves session`() = runTest {
        var sessionCleared = false
        val vm = ProfileViewModel(
            updateProfile = { _, _ -> error("not called") },
            changePasswordRequest = { _, _ -> error("not called") },
            deleteAccountRequest = { AppResult.NoConnection() },
            initialUser = citizen,
            onAccountDeleted = { sessionCleared = true },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.deleteAccount()
            runCurrent()

            assertFalse(sessionCleared)
            assertEquals("Sem ligação ao servidor.", vm.state.value.deleteError)

            vm.clearDeleteError()
            assertNull(vm.state.value.deleteError)
        } finally {
            vm.limpar()
        }
    }

    @Test
    fun `concurrent requests are ignored while an operation is in flight`() = runTest {
        val profileDeferred = CompletableDeferred<AppResult<AuthUserResponse>>()
        val passwordDeferred = CompletableDeferred<AppResult<Unit>>()
        val deleteDeferred = CompletableDeferred<AppResult<Unit>>()
        var profileCalls = 0
        var passwordCalls = 0
        var deleteCalls = 0

        val vm = ProfileViewModel(
            updateProfile = { _, _ ->
                profileCalls++
                profileDeferred.await()
            },
            changePasswordRequest = { _, _ ->
                passwordCalls++
                passwordDeferred.await()
            },
            deleteAccountRequest = {
                deleteCalls++
                deleteDeferred.await()
            },
            initialUser = citizen,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            vm.saveProfile()
            vm.saveProfile()
            runCurrent()
            assertTrue(vm.state.value.isSavingProfile)
            assertEquals(1, profileCalls)
            profileDeferred.complete(AppResult.Success(citizen))
            runCurrent()
            assertFalse(vm.state.value.isSavingProfile)

            vm.onCurrentPasswordChanged("atual1234")
            vm.onNewPasswordChanged("nova12345")
            vm.onConfirmPasswordChanged("nova12345")
            vm.changePassword()
            vm.changePassword()
            runCurrent()
            assertTrue(vm.state.value.isChangingPassword)
            assertEquals(1, passwordCalls)
            passwordDeferred.complete(AppResult.Success(Unit))
            runCurrent()
            assertFalse(vm.state.value.isChangingPassword)

            vm.deleteAccount()
            vm.deleteAccount()
            runCurrent()
            assertTrue(vm.state.value.isDeletingAccount)
            assertEquals(1, deleteCalls)
            deleteDeferred.complete(AppResult.Success(Unit))
            runCurrent()
            assertFalse(vm.state.value.isDeletingAccount)
        } finally {
            vm.limpar()
        }
    }
}
