package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.repositories.ModerationFilter

/** Visible and removed incidents; a null [minInvalidations] does not filter. */
suspend fun SessaoBd.managementIncidents(
    filter: ModerationFilter,
    minInvalidations: Int?,
    request: PageRequest,
): Page<ManagedIncidentDto> {
    val rows = managementPage(
        "fn_management_incidents",
        filter.text,
        filter.isRemoved,
        minInvalidations,
        filter.freguesiaId,
        request = request,
    ) { rs -> rs.getInt("id") to rs.getInt("invalidations_count") }
    val invalidations = rows.items.toMap()

    return Page(
        items = incidentSummaries(rows.items.map { it.first }).map {
            ManagedIncidentDto(incident = it, invalidationsCount = invalidations.getValue(it.id))
        },
        total = rows.total,
        page = rows.page,
        pageSize = rows.pageSize,
        hasMore = rows.hasMore,
    )
}

/** Returns the id of the author. */
suspend fun SessaoBd.removeIncident(incidentId: Int): Int =
    chamarFuncao("pr_remove_incident", incidentId) { it.getInt(1) }.single()

suspend fun SessaoBd.restoreIncident(incidentId: Int) =
    chamarProcedure("pr_restore_incident", incidentId)
