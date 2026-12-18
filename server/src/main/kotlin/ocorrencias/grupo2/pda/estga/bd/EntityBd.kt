package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.EntityMemberDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansCountsDto
import ocorrencias.grupo2.pda.estga.api.EntityTechniciansPageDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAssignedIncidentDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.TechnicianResponseDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter

private data class EntityTechnicianRow(
    val summary: EntityTechnicianSummaryDto,
    val total: Long,
    val available: Long,
    val inFieldTotal: Long,
    val filteredTotal: Long,
)

private data class TechnicianDetailBase(
    val id: Int,
    val name: String,
    val email: String,
    val inField: Boolean,
    val assignedCount: Int,
    val openCount: Int,
)

suspend fun SessaoBd.entityTechnicians(
    entityId: Int,
    text: String? = null,
    filter: TechnicianAvailabilityFilter = TechnicianAvailabilityFilter.ALL,
    page: Int = IncidentFilter.DEFAULT_PAGE,
    pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
): EntityTechniciansPageDto {
    val safePage = page.coerceAtLeast(1)
    val safePageSize = pageSize.coerceIn(1, IncidentFilter.MAX_PAGE_SIZE)
    val offset = (safePage - 1) * safePageSize

    val rows = chamarFuncao(
        "fn_entity_technicians",
        entityId,
        text?.takeIf { it.isNotBlank() },
        filter.name,
        safePageSize,
        offset,
    ) { rs ->
        EntityTechnicianRow(
            summary = EntityTechnicianSummaryDto(
                id = rs.getInt("id"),
                name = rs.getString("name"),
                email = rs.getString("email"),
                inField = rs.getBoolean("in_field"),
                assignedCount = rs.getInt("assigned_count"),
                openCount = rs.getInt("open_count"),
            ),
            total = rs.getLong("total"),
            available = rs.getLong("available"),
            inFieldTotal = rs.getLong("in_field_total"),
            filteredTotal = rs.getLong("filtered_total"),
        )
    }

    if (rows.isEmpty()) {
        val counts = chamarFuncao("fn_entity_technician_counts", entityId) { rs ->
            EntityTechniciansCountsDto(
                total = rs.getLong("total"),
                available = rs.getLong("available"),
                inField = rs.getLong("in_field_total"),
            )
        }.singleOrNull() ?: EntityTechniciansCountsDto(total = 0L, available = 0L, inField = 0L)

        return EntityTechniciansPageDto(
            page = Page(
                items = emptyList(),
                total = 0L,
                page = safePage,
                pageSize = safePageSize,
                hasMore = false,
            ),
            counts = counts,
        )
    }

    val first = rows.first()
    val items = rows.map { it.summary }

    return EntityTechniciansPageDto(
        page = Page(
            items = items,
            total = first.filteredTotal,
            page = safePage,
            pageSize = safePageSize,
            hasMore = offset.toLong() + items.size < first.filteredTotal,
        ),
        counts = EntityTechniciansCountsDto(
            total = first.total,
            available = first.available,
            inField = first.inFieldTotal,
        ),
    )
}

suspend fun SessaoBd.createMember(
    entityId: Int,
    role: String,
    name: String,
    email: String,
    passwordHash: String,
): EntityMemberDto =
    chamarFuncao("pr_create_member", entityId, role, name, email, passwordHash) { rs ->
        EntityMemberDto(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
            entityId = rs.getInt("entity_id"),
        )
    }.single()

suspend fun SessaoBd.editMember(
    entityId: Int,
    role: String,
    memberId: Int,
    name: String?,
    email: String?,
    passwordHash: String?,
): EntityMemberDto =
    chamarFuncao("pr_edit_member", entityId, role, memberId, name, email, passwordHash) { rs ->
        EntityMemberDto(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            role = rs.getString("role"),
            entityId = rs.getInt("entity_id"),
        )
    }.single()

suspend fun SessaoBd.getTechnicianDetail(
    entityId: Int,
    technicianId: Int,
): EntityTechnicianDetailDto? {
    val base = chamarFuncao("fn_technician_detail", entityId, technicianId) { rs ->
        TechnicianDetailBase(
            id = rs.getInt("id"),
            name = rs.getString("name"),
            email = rs.getString("email"),
            inField = rs.getBoolean("in_field"),
            assignedCount = rs.getInt("assigned_count"),
            openCount = rs.getInt("open_count"),
        )
    }.singleOrNull() ?: return null

    val assignedIncidents = chamarFuncao("fn_technician_assigned_incidents", entityId, technicianId) { rs ->
        TechnicianAssignedIncidentDto(
            id = rs.getInt("incident_id"),
            title = rs.getString("title"),
            state = StateDto(
                id = rs.getInt("state_id"),
                state = rs.getString("state_name"),
                textColor = rs.getString("state_text_color")?.trim(),
                bgColor = rs.getString("state_bg_color")?.trim(),
            ),
            freguesiaName = rs.getString("freguesia_name"),
            concelhoName = rs.getString("concelho_name"),
            dateIso8601 = rs.getString("date_iso8601"),
        )
    }

    val responses = chamarFuncao("fn_technician_responses", entityId, technicianId) { rs ->
        val photosArray = rs.getArray("photos_array")?.array as? Array<*> ?: emptyArray<String>()
        TechnicianResponseDto(
            id = rs.getInt("id"),
            incidentId = rs.getInt("incident_id"),
            incidentTitle = rs.getString("incident_title"),
            description = rs.getString("description"),
            dateIso8601 = rs.getString("date_iso8601"),
            photos = photosArray.map { it.toString() },
        )
    }

    return EntityTechnicianDetailDto(
        id = base.id,
        name = base.name,
        email = base.email,
        inField = base.inField,
        assignedCount = base.assignedCount,
        openCount = base.openCount,
        assignedIncidents = assignedIncidents,
        responses = responses,
    )
}
