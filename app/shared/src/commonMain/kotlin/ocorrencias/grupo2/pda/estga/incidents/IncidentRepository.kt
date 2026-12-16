package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentsApi

interface IncidentRepository {
    suspend fun getIncidentsFeed(
        statesByCode: Map<String, IncidentStateUi> = emptyMap(),
    ): List<IncidentFeedItem>
}

/**
 * Repositório real que consome a API de Ocorrências e converte os DTOs em IncidentFeedItem.
 */
class ApiIncidentRepository(
    private val api: IncidentsApi = IncidentsApi(ApiClient.default),
) : IncidentRepository {

    override suspend fun getIncidentsFeed(
        statesByCode: Map<String, IncidentStateUi>,
    ): List<IncidentFeedItem> {
        return when (val result = api.getIncidents()) {
            is AppResult.Success -> {
                result.data.map { summaryDto ->
                    val item = IncidentMapper.toFeedItem(summaryDto)
                    val stateFromMap = statesByCode[summaryDto.state.state.trim().uppercase()]
                    if (stateFromMap != null) {
                        item.copy(state = stateFromMap)
                    } else {
                        item
                    }
                }
            }
            else -> emptyList()
        }
    }
}

/**
 * Repositório temporário/fake para testes e previews sem rede.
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
                state = stateOf("TÉCNICO ATRIBUÍDO"),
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
