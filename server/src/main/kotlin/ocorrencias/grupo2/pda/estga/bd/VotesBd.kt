package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.ValidateIncidentRequest

/** Returns the total number of validations of the incident. */
suspend fun SessaoBd.validateIncident(
    incidentId: Int,
    userId: Int,
    position: ValidateIncidentRequest,
): Int =
    chamarFuncao("pr_validate_incident", incidentId, userId, position.x, position.y) { rs -> rs.getInt(1) }.single()

/** Returns the total number of invalidations of the incident. */
suspend fun SessaoBd.invalidateIncident(
    incidentId: Int,
    userId: Int,
    position: ValidateIncidentRequest,
): Int =
    chamarFuncao("pr_invalidate_incident", incidentId, userId, position.x, position.y) { rs -> rs.getInt(1) }.single()

/** Returns the total number of interactions of the incident. */
suspend fun SessaoBd.setInteraction(incidentId: Int, userId: Int, isRelevant: Boolean): Int =
    chamarFuncao("pr_set_interaction", incidentId, userId, isRelevant) { rs -> rs.getInt(1) }.single()
