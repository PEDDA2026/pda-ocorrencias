package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.changePassword
import ocorrencias.grupo2.pda.estga.bd.deleteAccount
import ocorrencias.grupo2.pda.estga.bd.updateProfile
import ocorrencias.grupo2.pda.estga.bd.userPasswordHash
import ocorrencias.grupo2.pda.estga.bd.userProfile

/** Operações da própria conta (/contas/eu). */
interface AccountProfileRepository {
    suspend fun getProfile(userId: Int): AuthUserResponse?
    suspend fun getPasswordHash(userId: Int): String?
    suspend fun updateProfile(userId: Int, name: String, email: String): AuthUserResponse
    suspend fun changePassword(userId: Int, passwordHash: String)
    suspend fun deleteAccount(userId: Int)
}

class DatabaseAccountProfileRepository(
    private val bd: SessaoBd,
) : AccountProfileRepository {
    override suspend fun getProfile(userId: Int): AuthUserResponse? =
        bd.userProfile(userId)

    override suspend fun getPasswordHash(userId: Int): String? =
        bd.userPasswordHash(userId)

    override suspend fun updateProfile(
        userId: Int,
        name: String,
        email: String,
    ): AuthUserResponse = bd.updateProfile(userId, name, email)

    override suspend fun changePassword(userId: Int, passwordHash: String) =
        bd.changePassword(userId, passwordHash)

    override suspend fun deleteAccount(userId: Int) =
        bd.deleteAccount(userId)
}
