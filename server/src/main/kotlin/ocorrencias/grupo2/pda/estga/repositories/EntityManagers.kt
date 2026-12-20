package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createMember
import ocorrencias.grupo2.pda.estga.bd.managementEntityTeam
import ocorrencias.grupo2.pda.estga.users.UserRoles

interface EntityManagers {
    suspend fun list(entityId: Int, text: String?, request: PageRequest): Page<EntityTeamMemberDto>
    suspend fun create(entityId: Int, name: String, email: String, passwordHash: String): EntityMemberDto
}

class DatabaseEntityManagers(private val bd: SessaoBd) : EntityManagers {
    override suspend fun list(entityId: Int, text: String?, request: PageRequest): Page<EntityTeamMemberDto> =
        bd.managementEntityTeam(entityId, UserRoles.ENTITY_MANAGER, text, request)

    override suspend fun create(
        entityId: Int,
        name: String,
        email: String,
        passwordHash: String,
    ): EntityMemberDto =
        bd.createMember(entityId, UserRoles.ENTITY_MANAGER, name, email, passwordHash)
}
