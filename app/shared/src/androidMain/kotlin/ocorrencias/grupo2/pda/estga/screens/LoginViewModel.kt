package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.contas.LoginViewModel

fun criarLoginViewModel(auth: AuthApi, sessionStore: SessionStore): LoginViewModel =
    LoginViewModel(
        entrar = auth::loginSession,
        aoEntrar = { sessao -> withContext(Dispatchers.IO) { sessionStore.save(sessao) } },
    )
