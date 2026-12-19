package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.editCitizen
import ocorrencias.grupo2.pda.estga.bd.managementUserIncidents
import ocorrencias.grupo2.pda.estga.bd.managementUsers
import ocorrencias.grupo2.pda.estga.bd.registerUser
import ocorrencias.grupo2.pda.estga.bd.setUserBlocked

/** Management of every account by platform managers. */
interface ManagementUsers {
    suspend fun list(text: String?, request: PageRequest): Page<ManagedUserDto>
    suspend fun incidents(userId: Int, request: PageRequest): Page<IncidentSummaryDto>
    suspend fun createCitizen(name: String, email: String, passwordHash: String): AuthUserResponse
    suspend fun editCitizen(userId: Int, name: String, email: String, passwordHash: String?): AuthUserResponse
    suspend fun setBlocked(userId: Int, isBlocked: Boolean)
}

class DatabaseManagementUsers(private val bd: SessaoBd) : ManagementUsers {
    override suspend fun list(text: String?, request: PageRequest) = bd.managementUsers(text, request)
    override suspend fun incidents(userId: Int, request: PageRequest) = bd.managementUserIncidents(userId, request)
    override suspend fun createCitizen(name: String, email: String, passwordHash: String) =
        bd.registerUser(name, email, passwordHash)
    override suspend fun editCitizen(userId: Int, name: String, email: String, passwordHash: String?) =
        bd.editCitizen(userId, name, email, passwordHash)
    override suspend fun setBlocked(userId: Int, isBlocked: Boolean) = bd.setUserBlocked(userId, isBlocked)
}
