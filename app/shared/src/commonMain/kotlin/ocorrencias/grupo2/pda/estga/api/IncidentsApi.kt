package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder

/**
 * Ocorrências e respetivo catálogo de categorias.
 */
class IncidentsApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun getIncidents(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar a lista de ocorrências") {
            get("incidents") {
                applyFilter(filter)
                applyPagination(page, pageSize)
            }
        }

    suspend fun getMyIncidents(
        lat: Double? = null,
        lon: Double? = null,
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar as minhas ocorrências") {
            get("accounts/me/incidents") {
                if (lat != null && lon != null) {
                    parameter("lat", lat)
                    parameter("lon", lon)
                }
                applyPagination(page, pageSize)
            }
        }

    suspend fun getEntityIncidents(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<EntityIncidentsPageDto> =
        client.request("Erro ao carregar as ocorrências da entidade") {
            get("entity/incidents") {
                applyFilter(filter)
                applyPagination(page, pageSize)
            }
        }

    suspend fun getTechnicianTasks(
        filter: IncidentFilter = IncidentFilter(),
        page: Int = IncidentFilter.DEFAULT_PAGE,
        pageSize: Int = IncidentFilter.DEFAULT_PAGE_SIZE,
    ): AppResult<Page<IncidentSummaryDto>> =
        client.request("Erro ao carregar as tarefas") {
            get("technician/assigned-incidents") {
                applyFilter(filter)
                applyPagination(page, pageSize)
            }
        }

    suspend fun getIncident(id: Int): AppResult<IncidentDetailDto> =
        client.request("Erro ao carregar o detalhe da ocorrência") {
            get("incidents/$id")
        }

    suspend fun listCategories(): AppResult<List<CategoryDto>> =
        client.request("Erro ao carregar categorias.") {
            get("categorias")
        }

    private fun HttpRequestBuilder.applyFilter(filter: IncidentFilter) {
        filter.text?.takeIf { it.isNotBlank() }?.let { parameter("q", it) }
        filter.categoryId?.let { parameter("categoryId", it) }
        filter.stateId?.let { parameter("stateId", it) }
        filter.freguesiaId?.takeIf { it.isNotBlank() }?.let { parameter("freguesiaId", it) }
        if (filter.lat != null && filter.lon != null) {
            parameter("lat", filter.lat)
            parameter("lon", filter.lon)
        }
        filter.radiusMeters?.let { parameter("radiusMeters", it) }
        filter.withoutTechnician?.let { parameter("withoutTechnician", it) }
        if (!filter.includeClosed) {
            parameter("includeClosed", false)
        }
        if (filter.order != IncidentSortOrder.RECENT) {
            parameter("order", filter.order.name)
        }
    }

    private fun HttpRequestBuilder.applyPagination(page: Int, pageSize: Int) {
        parameter("page", page.coerceAtLeast(1))
        parameter("pageSize", pageSize.coerceIn(1, IncidentFilter.MAX_PAGE_SIZE))
    }
}
