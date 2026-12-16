package ocorrencias.grupo2.pda.estga.incidents

/** Canonical incident state names matching the `state.state` column in PostgreSQL. */
object IncidentStates {
    const val REPORTED = "REPORTADA"
    const val ASSIGNED_TECHNICIAN = "TÉCNICO ATRIBUÍDO"
    const val IN_ANALYSIS = "EM ANÁLISE"
    const val CLOSED = "FECHADA"

    val ALL: Set<String> = setOf(
        REPORTED,
        ASSIGNED_TECHNICIAN,
        IN_ANALYSIS,
        CLOSED,
    )

    fun normalize(value: String): String = value.trim().uppercase()
}
