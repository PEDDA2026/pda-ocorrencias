package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.AssignedTechnicianDto
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.FreguesiaDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.api.ResponseDto
import ocorrencias.grupo2.pda.estga.api.StateCountDto
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.api.UpdateIncidentRequest
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import java.sql.ResultSet
import java.util.UUID

/**
 * A stored incident; [isRepeated] when an earlier request with the same client id had already created it.
 * [notifiedUserIds] are the accounts that follow its freguesia and got a notification.
 */
data class CreatedIncident(
    val id: Int,
    val isRepeated: Boolean = false,
    val notifiedUserIds: List<Int> = emptyList(),
)

private data class IncidentPageRow(
    val id: Int,
    val total: Long,
)

private data class IncidentDetailBase(
    val id: Int,
    val title: String,
    val description: String,
    val x: Double,
    val y: Double,
    val dateIso8601: String,
    val isHidden: Boolean,
    val stateId: Int,
    val stateName: String,
    val stateTextColor: String?,
    val stateBgColor: String?,
    val reporterId: Int,
    val reporterName: String,
    val freguesiaId: String?,
    val freguesiaName: String?,
    val freguesiaOfficialName: String?,
    val concelhoId: String?,
    val concelhoName: String?,
    val distritoId: String?,
    val distritoName: String?,
    val validationsCount: Int,
    val invalidationsCount: Int,
    val interactionsCount: Int,
    val userValidated: Boolean,
    val userInvalidated: Boolean,
    val userInteracted: Boolean,
)

private fun ResultSet.toIncidentSummary(
    categoriesByIncident: Map<Int, List<String>>,
    photosByIncident: Map<Int, List<String>>,
): IncidentSummaryDto {
    val id = getInt("id")
    return IncidentSummaryDto(
        id = id,
        title = getString("title"),
        category = categoriesByIncident[id]?.firstOrNull().orEmpty(),
        state = StateDto(
            id = getInt("state_id"),
            state = getString("state_name"),
            textColor = getString("state_text_color")?.trim(),
            bgColor = getString("state_bg_color")?.trim(),
        ),
        freguesiaName = getString("freguesia_name"),
        concelhoName = getString("concelho_name"),
        distanceMeters = getInt("distance_meters"),
        validationsCount = getInt("validations_count"),
        interactionsCount = getInt("interactions_count"),
        dateIso8601 = getString("date_iso8601"),
        isHidden = getBoolean("is_hidden"),
        photos = photosByIncident[id].orEmpty(),
        x = getDouble("x"),
        y = getDouble("y"),
    )
}

/**
 * Fetches a paginated list of incidents for any [IncidentScope] using a fixed number of DB calls:
 * 1 call for IDs + total (via `COUNT(*) OVER()`), followed by 3 batch calls (categories, photos,
 * details) when the page is non-empty.
 */
suspend fun SessaoBd.incidentPage(
    scope: IncidentScope,
    filter: IncidentFilter = IncidentFilter(),
    page: Int = IncidentFilter.DEFAULT_PAGE,
    pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
): Page<IncidentSummaryDto> {
    val safePage = page.coerceAtLeast(1)
    val safePageSize = pageSize.coerceIn(1, IncidentFilter.MAX_PAGE_SIZE)
    val offset = (safePage - 1) * safePageSize

    val idRows = when (scope) {
        IncidentScope.Public -> chamarFuncao(
            "fn_incidents_feed",
            filter.text,
            filter.categoryId,
            filter.lat,
            filter.lon,
            filter.radiusMeters,
            filter.includeClosed,
            filter.order.name,
            safePageSize,
            offset,
        ) { rs -> IncidentPageRow(rs.getInt("id"), rs.getLong("total")) }

        is IncidentScope.ReportedBy -> chamarFuncao(
            "fn_incidents_by_author",
            scope.userId,
            safePageSize,
            offset,
        ) { rs -> IncidentPageRow(rs.getInt("id"), rs.getLong("total")) }

        is IncidentScope.ForEntity -> chamarFuncao(
            "fn_incidents_by_entity",
            scope.entityId,
            filter.text,
            filter.stateId,
            filter.categoryId,
            filter.freguesiaId,
            filter.withoutTechnician,
            filter.includeClosed,
            safePageSize,
            offset,
        ) { rs -> IncidentPageRow(rs.getInt("id"), rs.getLong("total")) }

        is IncidentScope.AssignedTo -> chamarFuncao(
            "fn_incidents_by_technician",
            scope.technicianId,
            filter.stateId,
            filter.includeClosed,
            safePageSize,
            offset,
            filter.text,
            filter.categoryId,
            filter.lat,
            filter.lon,
            filter.radiusMeters,
            filter.order.name,
        ) { rs -> IncidentPageRow(rs.getInt("id"), rs.getLong("total")) }
    }

    if (idRows.isEmpty()) {
        return Page(
            items = emptyList(),
            total = 0L,
            page = safePage,
            pageSize = safePageSize,
            hasMore = false,
        )
    }

    val total = idRows.first().total
    val items = incidentSummaries(idRows.map { it.id }, filter.lat, filter.lon)

    return Page(
        items = items,
        total = total,
        page = safePage,
        pageSize = safePageSize,
        hasMore = offset.toLong() + items.size < total,
    )
}

/** Summaries of the given incidents, in the same order. Does not filter: hidden incidents are returned too. */
internal suspend fun SessaoBd.incidentSummaries(
    incidentIds: List<Int>,
    lat: Double? = null,
    lon: Double? = null,
): List<IncidentSummaryDto> {
    if (incidentIds.isEmpty()) return emptyList()
    val ids = incidentIds.toIntArray()

    val categoriesByIncident = chamarFuncao("fn_incidents_categories", ids) { rs ->
        rs.getInt("incident_id") to rs.getString("category")
    }.groupBy({ it.first }, { it.second })

    val photosByIncident = chamarFuncao("fn_incidents_photos", ids) { rs ->
        rs.getInt("incident_id") to rs.getString("foto")
    }.groupBy({ it.first }, { it.second })

    return chamarFuncao("fn_incidents_details", ids, lat, lon) { rs ->
        rs.toIncidentSummary(categoriesByIncident, photosByIncident)
    }
}

suspend fun SessaoBd.entityIncidentCounts(entityId: Int): List<StateCountDto> =
    chamarFuncao("fn_entity_incident_counts", entityId) { rs ->
        StateCountDto(
            state = rs.getString("state_name"),
            total = rs.getLong("total"),
        )
    }

suspend fun SessaoBd.getIncidentDetail(id: Int, userId: Int?): IncidentDetailDto? {
    val base = chamarFuncao("fn_incident_detail", id, userId) { rs ->
        IncidentDetailBase(
            id = rs.getInt("id"),
            title = rs.getString("title"),
            description = rs.getString("description"),
            x = rs.getDouble("x"),
            y = rs.getDouble("y"),
            dateIso8601 = rs.getString("date_iso8601"),
            isHidden = rs.getBoolean("is_hidden"),
            stateId = rs.getInt("state_id"),
            stateName = rs.getString("state_name"),
            stateTextColor = rs.getString("state_text_color")?.trim(),
            stateBgColor = rs.getString("state_bg_color")?.trim(),
            reporterId = rs.getInt("reporter_id"),
            reporterName = rs.getString("reporter_name"),
            freguesiaId = rs.getString("freguesia_id"),
            freguesiaName = rs.getString("freguesia_name"),
            freguesiaOfficialName = rs.getString("freguesia_official_name"),
            concelhoId = rs.getString("concelho_id"),
            concelhoName = rs.getString("concelho_name"),
            distritoId = rs.getString("distrito_id"),
            distritoName = rs.getString("distrito_name"),
            validationsCount = rs.getInt("validations_count"),
            invalidationsCount = rs.getInt("invalidations_count"),
            interactionsCount = rs.getInt("interactions_count"),
            userValidated = rs.getBoolean("user_validated"),
            userInvalidated = rs.getBoolean("user_invalidated"),
            userInteracted = rs.getBoolean("user_interacted"),
        )
    }.singleOrNull() ?: return null

    val categories = chamarFuncao("fn_incident_categories", id) { rs ->
        CategoryDto(
            id = rs.getInt("id"),
            name = rs.getString("category"),
            radiusMeters = rs.getInt("radius"),
        )
    }

    val technicians = chamarFuncao("fn_incident_assigned_technicians", id, userId) { rs ->
        AssignedTechnicianDto(
            id = rs.getInt("id"),
            technicianId = rs.getInt("technician_id"),
            technicianName = rs.getString("technician_name"),
            entityName = rs.getString("entity_name"),
            isOwnEntity = rs.getBoolean("is_own_entity"),
        )
    }

    val responses = chamarFuncao("fn_incident_responses", id) { rs ->
        val photosArray = rs.getArray("photos_array")?.array as? Array<*> ?: emptyArray<String>()
        ResponseDto(
            id = rs.getInt("id"),
            description = rs.getString("description"),
            dateIso8601 = rs.getString("date_iso8601"),
            userId = rs.getInt("user_id"),
            userName = rs.getString("user_name"),
            userRole = rs.getString("user_role"),
            photos = photosArray.map { it.toString() },
            entityName = rs.getString("entity_name"),
        )
    }

    val photos = chamarFuncao("fn_incident_photos", id) { rs ->
        rs.getString("foto")
    }

    val forwardedEntities = chamarFuncao("fn_incident_forwarded_entities", id) { rs ->
        rs.getString("entity_name")
    }

    return IncidentDetailDto(
        id = base.id,
        title = base.title,
        description = base.description,
        x = base.x,
        y = base.y,
        dateIso8601 = base.dateIso8601,
        isHidden = base.isHidden,
        state = StateDto(
            id = base.stateId,
            state = base.stateName,
            textColor = base.stateTextColor,
            bgColor = base.stateBgColor,
        ),
        reporterName = base.reporterName,
        reporterId = base.reporterId,
        freguesia = base.freguesiaId?.let { fId ->
            FreguesiaDto(
                id = fId,
                name = base.freguesiaName ?: "",
                officialName = base.freguesiaOfficialName ?: "",
                concelhoId = base.concelhoId ?: "",
                concelhoName = base.concelhoName ?: "",
                distritoId = base.distritoId ?: "",
                distritoName = base.distritoName ?: "",
            )
        },
        photos = photos,
        categories = categories,
        validationsCount = base.validationsCount,
        invalidationsCount = base.invalidationsCount,
        interactionsCount = base.interactionsCount,
        assignedTechnicians = technicians,
        responses = responses,
        userValidated = base.userValidated,
        userInvalidated = base.userInvalidated,
        userInteracted = base.userInteracted,
        forwardedEntities = forwardedEntities,
    )
}

suspend fun SessaoBd.createIncident(
    userId: Int,
    request: CreateIncidentRequest,
    freguesiaId: String?,
    photos: List<String>,
): CreatedIncident =
    chamarFuncao(
        "pr_create_incident",
        userId,
        request.title.trim(),
        request.description,
        request.x,
        request.y,
        freguesiaId,
        request.categoryIds.toIntArray(),
        photos.toTypedArray(),
        request.clientId?.let(UUID::fromString),
    ) { rs ->
        CreatedIncident(
            id = rs.getInt("incident_id"),
            isRepeated = rs.getBoolean("is_repeated"),
            notifiedUserIds = (rs.getArray("notified_user_ids").array as Array<*>).map { (it as Number).toInt() },
        )
    }.single()

suspend fun SessaoBd.updateIncident(
    incidentId: Int,
    userId: Int,
    request: UpdateIncidentRequest,
    freguesiaId: String?,
) = chamarProcedure(
    "pr_update_incident",
    incidentId,
    userId,
    request.title?.trim(),
    request.description,
    request.x,
    request.y,
    freguesiaId,
    request.categoryIds?.toIntArray(),
)
