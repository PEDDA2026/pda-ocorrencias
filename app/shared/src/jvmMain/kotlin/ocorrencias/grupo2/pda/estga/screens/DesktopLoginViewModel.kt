package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.api.toSessionResult
import ocorrencias.grupo2.pda.estga.presentation.contas.LoginViewModel

fun createDesktopLoginViewModel(
    auth: AuthApi,
    sessionStore: SessionStore,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
): LoginViewModel = LoginViewModel(
    signIn = { email, password -> auth.login(email, password).toSessionResult() },
    onLoginSuccess = { sessionStore.save(it) },
    dispatcher = dispatcher,
)
