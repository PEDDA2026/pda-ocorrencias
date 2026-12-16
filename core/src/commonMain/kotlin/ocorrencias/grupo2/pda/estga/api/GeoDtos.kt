package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/**
 * Resposta de `GET /geo/freguesia?lat=..&lon=..`: a freguesia onde fica um ponto.
 *
 * Os ids são os códigos oficiais (DICOFRE do INE / CAOP) e são as **chaves da BD**:
 * [id] = `freguesia.id`, [concelhoId] = `concelho.id`, [distritoId] = `distrito.id`.
 * Nas regiões autónomas o "distrito" é a ilha (ex.: `"41"` = Ilha de Santa Maria), como na BD.
 *
 * @property name nome curto (ex.: "Recardães e Espinhel")
 * @property officialName nome legal completo (ex.: "União das freguesias de Recardães e Espinhel")
 */
@Serializable
data class FreguesiaDto(
    val id: String,
    val name: String,
    val officialName: String,
    val concelhoId: String,
    val concelhoName: String,
    val distritoId: String,
    val distritoName: String,
)

@Serializable
data class DistritoDto(
    val id: String,
    val name: String,
)

@Serializable
data class ConcelhoDto(
    val id: String,
    val name: String,
    val distritoId: String,
)

@Serializable
data class FreguesiaSimpleDto(
    val id: String,
    val name: String,
    val concelhoId: String,
)

/**
 * Item das listas geográficas em cascata (`GET /geo/distritos`,
 * `GET /geo/distritos/{id}/concelhos`, `GET /geo/concelhos/{id}/freguesias`).
 */
@Serializable
data class GeoItemDto(
    val id: String,
    val name: String,
)
