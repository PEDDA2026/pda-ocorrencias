package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.TransitionIncidentRequest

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
