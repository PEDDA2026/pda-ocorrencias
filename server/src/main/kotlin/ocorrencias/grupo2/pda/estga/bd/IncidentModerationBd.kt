package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.FalseReportThreshold
import ocorrencias.grupo2.pda.estga.api.ManagedIncidentDto
import ocorrencias.grupo2.pda.estga.api.Page
import ocorrencias.grupo2.pda.estga.repositories.ModerationFilter

private data class ModerationRow(
    val id: Int,
    val invalidationsCount: Int,
    val isPossibleFalseReport: Boolean,
)

suspend fun SessaoBd.managementIncidents(
    filter: ModerationFilter,
    threshold: FalseReportThreshold,
    request: PageRequest,
): Page<ManagedIncidentDto> {
    val rows = managementPage(
        "fn_management_incidents",
        filter.text,
        filter.isRemoved,
        filter.onlyFlagged,
        threshold.minTotalVotes,
        threshold.minInvalidationPercent,
        filter.freguesiaId,
        request = request,
    ) { rs ->
        ModerationRow(
            id = rs.getInt("id"),
            invalidationsCount = rs.getInt("invalidations_count"),
            isPossibleFalseReport = rs.getBoolean("is_possible_false_report"),
        )
    }
    val rowsById = rows.items.associateBy { it.id }

    return Page(
        items = incidentSummaries(rows.items.map { it.id }).map {
            val row = rowsById.getValue(it.id)
            ManagedIncidentDto(
                incident = it,
                invalidationsCount = row.invalidationsCount,
                isPossibleFalseReport = row.isPossibleFalseReport,
            )
        },
        total = rows.total,
        page = rows.page,
        pageSize = rows.pageSize,
        hasMore = rows.hasMore,
    )
}

suspend fun SessaoBd.removeIncident(incidentId: Int): Int =
    chamarFuncao("pr_remove_incident", incidentId) { it.getInt(1) }.single()

suspend fun SessaoBd.restoreIncident(incidentId: Int) =
    chamarProcedure("pr_restore_incident", incidentId)
