package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.contas.LoginViewModel

fun criarLoginViewModelDesktop(
    auth: AuthApi,
    sessionStore: SessionStore,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
): LoginViewModel = LoginViewModel(
    entrar = auth::loginSession,
    aoEntrar = { sessionStore.save(it) },
    dispatcher = dispatcher,
)
