package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.bd.PageRequest
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.createEntity
import ocorrencias.grupo2.pda.estga.bd.createMember
import ocorrencias.grupo2.pda.estga.bd.editEntity
import ocorrencias.grupo2.pda.estga.bd.editMember
import ocorrencias.grupo2.pda.estga.bd.managementEntities
import ocorrencias.grupo2.pda.estga.bd.managementEntity
import ocorrencias.grupo2.pda.estga.bd.managementEntityTeam
import ocorrencias.grupo2.pda.estga.bd.setEntityBlocked

/** Management of entities and their teams by platform managers. */
interface ManagementEntities {
    suspend fun list(text: String?, request: PageRequest): Page<ManagedEntitySummaryDto>
    suspend fun find(entityId: Int): ManagedEntityDto?

    /** Returns the id of the new entity. */
    suspend fun create(request: SaveEntityRequest): Int
    suspend fun edit(entityId: Int, request: SaveEntityRequest)
    suspend fun setBlocked(entityId: Int, isBlocked: Boolean)

    suspend fun team(entityId: Int, role: String?, text: String?, request: PageRequest): Page<EntityTeamMemberDto>
    suspend fun createMember(
        entityId: Int,
        role: String,
        name: String,
        email: String,
        passwordHash: String,
    ): EntityMemberDto
    suspend fun editMember(
        entityId: Int,
        role: String,
        memberId: Int,
        name: String?,
        email: String?,
        passwordHash: String?,
    ): EntityMemberDto
}

class DatabaseManagementEntities(private val bd: SessaoBd) : ManagementEntities {
    override suspend fun list(text: String?, request: PageRequest) = bd.managementEntities(text, request)
    override suspend fun find(entityId: Int) = bd.managementEntity(entityId)
    override suspend fun create(request: SaveEntityRequest) = bd.createEntity(request)
    override suspend fun edit(entityId: Int, request: SaveEntityRequest) = bd.editEntity(entityId, request)
    override suspend fun setBlocked(entityId: Int, isBlocked: Boolean) = bd.setEntityBlocked(entityId, isBlocked)

    override suspend fun team(entityId: Int, role: String?, text: String?, request: PageRequest) =
        bd.managementEntityTeam(entityId, role, text, request)

    override suspend fun createMember(
        entityId: Int,
        role: String,
        name: String,
        email: String,
        passwordHash: String,
    ) = bd.createMember(entityId, role, name, email, passwordHash)

    override suspend fun editMember(
        entityId: Int,
        role: String,
        memberId: Int,
        name: String?,
        email: String?,
        passwordHash: String?,
    ) = bd.editMember(entityId, role, memberId, name, email, passwordHash)
}
