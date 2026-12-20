package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.IncidentsApi

interface IncidentRepository {
    suspend fun getIncidentsFeed(
        statesByCode: Map<String, IncidentStateUi> = emptyMap(),
    ): List<IncidentFeedItem>

    suspend fun getIncidentsFeedResult(
        statesByCode: Map<String, IncidentStateUi> = emptyMap(),
    ): AppResult<List<IncidentFeedItem>> = AppResult.Success(getIncidentsFeed(statesByCode))

    suspend fun getMyIncidents(
        statesByCode: Map<String, IncidentStateUi> = emptyMap(),
    ): List<IncidentFeedItem> = getIncidentsFeed(statesByCode)
}

/**
 * Repositório real que consome a API de Ocorrências e converte os DTOs em IncidentFeedItem.
 */
class ApiIncidentRepository(
    private val api: IncidentsApi = IncidentsApi(ApiClient.default),
) : IncidentRepository {

    override suspend fun getIncidentsFeedResult(
        statesByCode: Map<String, IncidentStateUi>,
    ): AppResult<List<IncidentFeedItem>> = mapPageResult(api.getIncidents(), statesByCode)

    override suspend fun getIncidentsFeed(
        statesByCode: Map<String, IncidentStateUi>,
    ): List<IncidentFeedItem> = when (val result = getIncidentsFeedResult(statesByCode)) {
        is AppResult.Success -> result.data
        is AppResult.Error -> emptyList()
    }

    override suspend fun getMyIncidents(
        statesByCode: Map<String, IncidentStateUi>,
    ): List<IncidentFeedItem> = when (val result = mapPageResult(api.getMyIncidents(), statesByCode)) {
        is AppResult.Success -> result.data
        is AppResult.Error -> emptyList()
    }

    private fun mapPageResult(
        result: AppResult<ocorrencias.grupo2.pda.estga.api.Page<ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto>>,
        statesByCode: Map<String, IncidentStateUi>,
    ): AppResult<List<IncidentFeedItem>> = when (result) {
        is AppResult.Success -> {
            val items = result.data.items.map { summaryDto ->
                val item = IncidentMapper.toFeedItem(summaryDto)
                val stateFromMap = statesByCode[summaryDto.state.state.trim().uppercase()]
                if (stateFromMap != null) item.copy(state = stateFromMap) else item
            }
            AppResult.Success(items)
        }
        is AppResult.Error -> result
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
