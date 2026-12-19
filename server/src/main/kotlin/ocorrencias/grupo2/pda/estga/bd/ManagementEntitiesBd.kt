package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.EntityAreaDto
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import java.sql.ResultSet

private fun ResultSet.toEntitySummary() = ManagedEntitySummaryDto(
    id = getInt("id"),
    name = getString("name"),
    isBlocked = getBoolean("is_blocked"),
)

suspend fun SessaoBd.managementEntities(text: String?, request: PageRequest): Page<ManagedEntitySummaryDto> =
    managementPage("fn_management_entities", text, request = request) { it.toEntitySummary() }

suspend fun SessaoBd.managementEntity(entityId: Int): ManagedEntityDto? {
    val entity = chamarFuncao("fn_management_entity", entityId) { it.toEntitySummary() }.singleOrNull()
        ?: return null

    return ManagedEntityDto(
        id = entity.id,
        name = entity.name,
        isBlocked = entity.isBlocked,
        categories = chamarFuncao("fn_management_entity_categories", entityId) { it.toCategory() },
        areas = chamarFuncao("fn_management_entity_areas", entityId) { rs ->
            EntityAreaDto(
                freguesiaId = rs.getString("freguesia_id"),
                freguesiaName = rs.getString("freguesia_name"),
                concelhoId = rs.getString("concelho_id"),
                concelhoName = rs.getString("concelho_name"),
                distritoId = rs.getString("distrito_id"),
                distritoName = rs.getString("distrito_name"),
            )
        },
    )
}

suspend fun SessaoBd.createEntity(request: SaveEntityRequest): Int =
    chamarFuncao(
        "pr_create_entity",
        request.name,
        request.categoryIds.toIntArray(),
        request.areaTypes(),
        request.areaIds(),
    ) { it.getInt(1) }.single()

suspend fun SessaoBd.editEntity(entityId: Int, request: SaveEntityRequest) =
    chamarProcedure(
        "pr_edit_entity",
        entityId,
        request.name,
        request.categoryIds.toIntArray(),
        request.areaTypes(),
        request.areaIds(),
    )

suspend fun SessaoBd.setEntityBlocked(entityId: Int, isBlocked: Boolean) =
    chamarProcedure("pr_set_entity_blocked", entityId, isBlocked)

suspend fun SessaoBd.managementEntityTeam(
    entityId: Int,
    role: String?,
    text: String?,
    request: PageRequest,
): Page<EntityTeamMemberDto> =
    managementPage("fn_management_entity_team", entityId, role, text, request = request) { rs ->
        EntityTeamMemberDto(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
            isBlocked = rs.getBoolean("is_blocked"),
        )
    }

private fun SaveEntityRequest.areaTypes(): Array<String> = areas.map { it.type }.toTypedArray()

private fun SaveEntityRequest.areaIds(): Array<String> = areas.map { it.id }.toTypedArray()
