package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.api.Page

suspend fun SessaoBd.managementUsers(text: String?, request: PageRequest): Page<ManagedUserDto> =
    managementPage("fn_management_users", text, request = request) { rs ->
        ManagedUserDto(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
            isBlocked = rs.getBoolean("is_blocked"),
            entityId = rs.getObject("entity_id", Int::class.javaObjectType),
            entityName = rs.getString("entity_name"),
            incidentsCount = rs.getInt("incidents_count"),
            removedIncidentsCount = rs.getInt("removed_incidents_count"),
        )
    }

/** Every incident reported by the account, removed ones included. */
suspend fun SessaoBd.managementUserIncidents(userId: Int, request: PageRequest): Page<IncidentSummaryDto> {
    val ids = managementPage("fn_management_user_incidents", userId, request = request) { it.getInt("id") }
    return Page(incidentSummaries(ids.items), ids.total, ids.page, ids.pageSize, ids.hasMore)
}

suspend fun SessaoBd.editCitizen(
    userId: Int,
    name: String,
    email: String,
    passwordHash: String?,
): AuthUserResponse =
    chamarFuncao("pr_edit_citizen", userId, name, email, passwordHash) { rs ->
        AuthUserResponse(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
        )
    }.single()

suspend fun SessaoBd.setUserBlocked(userId: Int, isBlocked: Boolean) =
    chamarProcedure("pr_set_user_blocked", userId, isBlocked)
