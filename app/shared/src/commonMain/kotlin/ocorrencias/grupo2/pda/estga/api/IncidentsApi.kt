package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get
import io.ktor.client.request.parameter

/**
 * Ocorrências: listar, ver detalhe, criar, editar, votar, validar.
 *
 * Vazia de propósito: cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
@Suppress("unused")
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

    suspend fun getIncident(id: Int): AppResult<IncidentDetailDto> =
        client.request("Erro ao carregar o detalhe da ocorrência") {
            get("incidents/$id")
        }
}