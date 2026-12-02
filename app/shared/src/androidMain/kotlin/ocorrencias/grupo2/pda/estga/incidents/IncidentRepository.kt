package ocorrencias.grupo2.pda.estga.incidents

interface IncidentRepository {
    suspend fun getIncidentsFeed(
        statesByCode: Map<String, IncidentStateUi> = emptyMap(),
    ): List<IncidentFeedItem>
}

/**
 * Repositório temporário
 * estados reais carregados da base de dados via statesByCode.
 * Quando o endpoint GET /incidents existir, basta criar ApiIncidentRepository : IncidentRepository.
 */
class FakeIncidentRepository : IncidentRepository {
    override suspend fun getIncidentsFeed(
        statesByCode: Map<String, IncidentStateUi>,
    ): List<IncidentFeedItem> {
        fun stateOf(code: String): IncidentStateUi =
            statesByCode[code] ?: IncidentStateUi.DEFAULT.copy(
                dbCode = code,
                label = code.replace('_', ' '),
            )

        return listOf(
            IncidentFeedItem(
                id = 1,
                title = "Exemplo Titulo",
                category = "🕳️ Categoria Exemplo",
                state = stateOf("TECNICO_ATRIBUIDO"),
                freguesiaName = "freguesia",
                concelhoName = "conselho",
                distanceMeters = 0,
                validationsCount = 0,
                likesCount = 0,
                minutesAgo = 67,
            )
        )
    }
}
