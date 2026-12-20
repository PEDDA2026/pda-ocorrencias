package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest

data class UnassignTechnicianResult(
    val authorId: Int,
    val revertedToReported: Boolean,
)

/** Returns the id of the incident author. */
suspend fun SessaoBd.transitionIncident(
    incidentId: Int,
    userId: Int,
    request: TransitionIncidentRequest,
): Int =
    chamarFuncao(
        "pr_transition_incident",
        incidentId,
        userId,
        request.state,
        request.technicianId,
    ) { rs -> rs.getInt(1) }.single()

suspend fun SessaoBd.unassignTechnician(
    incidentId: Int,
    userId: Int,
    technicianId: Int,
): UnassignTechnicianResult =
    chamarFuncao(
        "pr_unassign_technician",
        incidentId,
        userId,
        technicianId,
    ) { rs ->
        UnassignTechnicianResult(
            authorId = rs.getInt("author_id"),
            revertedToReported = rs.getBoolean("reverted_to_reported"),
        )
    }.single()
