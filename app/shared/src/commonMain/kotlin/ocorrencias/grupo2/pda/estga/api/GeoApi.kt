package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get
import io.ktor.client.request.parameter

/**
 * Geografia: distritos, concelhos e freguesias.
 */
class GeoApi(
    private val client: ApiClient = ApiClient.default,
) {
    /**
     * A freguesia onde fica o ponto ([lat], [lon]) — `GET /geo/freguesia?lat=..&lon=..` (pública).
     */
    suspend fun getFreguesia(lat: Double, lon: Double): AppResult<FreguesiaDto> =
        client.request("Erro ao identificar a freguesia") {
            get("geo/freguesia") {
                parameter("lat", lat)
                parameter("lon", lon)
            }
        }

    suspend fun getDistritos(): AppResult<List<DistritoDto>> =
        client.request("Erro ao carregar a lista de distritos") {
            get("geo/distritos")
        }

    suspend fun getConcelhos(distritoId: String? = null): AppResult<List<ConcelhoDto>> =
        client.request("Erro ao carregar a lista de concelhos") {
            get("geo/concelhos") {
                if (!distritoId.isNullOrBlank()) {
                    parameter("distritoId", distritoId)
                }
            }
        }

    suspend fun getFreguesias(concelhoId: String? = null): AppResult<List<FreguesiaSimpleDto>> =
        client.request("Erro ao carregar a lista de freguesias") {
            get("geo/freguesias") {
                if (!concelhoId.isNullOrBlank()) {
                    parameter("concelhoId", concelhoId)
                }
            }
        }

    suspend fun listDistritos(): AppResult<List<GeoItemDto>> =
        client.request("Erro ao carregar distritos.") {
            get("geo/distritos")
        }

    suspend fun listConcelhos(distritoId: String): AppResult<List<GeoItemDto>> =
        client.request("Erro ao carregar concelhos.") {
            get("geo/distritos/$distritoId/concelhos")
        }

    suspend fun listFreguesias(concelhoId: String): AppResult<List<GeoItemDto>> =
        client.request("Erro ao carregar freguesias.") {
            get("geo/concelhos/$concelhoId/freguesias")
        }
}
