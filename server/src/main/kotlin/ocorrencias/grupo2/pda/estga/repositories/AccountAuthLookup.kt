package ocorrencias.grupo2.pda.estga.repositories

fun interface AccountAuthLookup {

    suspend fun findAuthData(
        accountId: Int
    ): AccountAuthData?
}