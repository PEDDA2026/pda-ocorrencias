package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.get
import io.ktor.client.request.parameter

/**
 * Geografia: distritos, concelhos e freguesias.
 *
 * Cada task de ViewModel acrescenta aqui as funções que usa,
 * no formato `suspend fun <verbo><Objeto>(...): AppResult<T> = client.request { ... }`.
 */
class GeoApi(
    private val client: ApiClient = ApiClient.default,
) {
    /**
     * A freguesia onde fica o ponto ([lat], [lon]) — `GET /geo/freguesia?lat=..&lon=..` (pública).
     *
     * Os ids devolvidos ([FreguesiaDto.id], `concelhoId`, `distritoId`) são as chaves da BD:
     * servem diretamente para criar a ocorrência.
     *
     * Erros que interessam ao ecrã:
     *  - `Rejected` 404 → o ponto não fica em nenhuma freguesia (mar, fora de Portugal):
     *    pedir ao cidadão para escolher a freguesia à mão;
     *  - `ServerFailure` 503 → o servidor não tem os limites configurados (idem, escolher à mão);
     *  - `NoConnection` → sem ligação.
     */
    suspend fun getFreguesia(lat: Double, lon: Double): AppResult<FreguesiaDto> =
        client.request("Erro ao identificar a freguesia") {
            get("geo/freguesia") {
                parameter("lat", lat)
                parameter("lon", lon)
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
