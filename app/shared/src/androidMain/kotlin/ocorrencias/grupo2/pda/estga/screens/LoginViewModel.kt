package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.api.toSessionResult
import ocorrencias.grupo2.pda.estga.presentation.contas.LoginViewModel

fun createLoginViewModel(auth: AuthApi, sessionStore: SessionStore): LoginViewModel =
    LoginViewModel(
        signIn = { email, password -> auth.login(email, password).toSessionResult() },
        onLoginSuccess = { session -> withContext(Dispatchers.IO) { sessionStore.save(session) } },
    )
