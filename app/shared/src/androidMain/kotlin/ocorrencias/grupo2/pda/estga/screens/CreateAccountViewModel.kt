package ocorrencias.grupo2.pda.estga.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.AuthApi
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.presentation.contas.CreateAccountViewModel

fun createCreateAccountViewModel(auth: AuthApi, sessionStore: SessionStore): CreateAccountViewModel =
    CreateAccountViewModel(
        api = auth,
        onAccountCreated = { session -> withContext(Dispatchers.IO) { sessionStore.save(session) } },
    )
