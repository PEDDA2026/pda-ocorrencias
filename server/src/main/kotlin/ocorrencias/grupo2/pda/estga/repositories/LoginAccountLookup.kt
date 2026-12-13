package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.bd.LoginAccount

internal fun interface LoginAccountLookup {
    suspend fun findLoginAccount(email: String): LoginAccount?
}