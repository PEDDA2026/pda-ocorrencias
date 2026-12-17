package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get
import io.ktor.client.request.parameter

/**
 * Ocorrências e respetivo catálogo de categorias.
 */
class IncidentsApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun getIncidents(lat: Double? = null, lon: Double? = null): AppResult<List<IncidentSummaryDto>> =
        client.request("Erro ao carregar a lista de ocorrências") {
            get("incidents") {
                if (lat != null && lon != null) {
                    parameter("lat", lat)
                    parameter("lon", lon)
                }
            }
        }

    suspend fun getMyIncidents(lat: Double? = null, lon: Double? = null): AppResult<List<IncidentSummaryDto>> =
        client.request("Erro ao carregar as minhas ocorrências") {
            get("contas/eu/ocorrencias") {
                if (lat != null && lon != null) {
                    parameter("lat", lat)
                    parameter("lon", lon)
                }
            }
        }

    suspend fun getTechnicianTasks(lat: Double? = null, lon: Double? = null): AppResult<List<IncidentSummaryDto>> =
        client.request("Erro ao carregar as tarefas") {
            get("tecnico/tarefas") {
                if (lat != null && lon != null) {
                    parameter("lat", lat)
                    parameter("lon", lon)
                }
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
}
