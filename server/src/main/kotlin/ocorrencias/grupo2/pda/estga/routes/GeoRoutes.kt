package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias

/*
 * Em que freguesia fica um ponto (PEDDA-57, limites CAOP2025).
 *
 *   GET /geo/freguesia?lat=40.6303&lon=-8.6575
 *   200 → {"id":"010517","name":"Glória e Vera Cruz","officialName":"União das freguesias de Glória e Vera Cruz",
 *          "concelhoId":"0105","concelhoName":"Aveiro","distritoId":"01","distritoName":"Aveiro"}
 *
 * Os ids são as chaves da BD (freguesia.id, concelho.id, distrito.id): a app pode usá-los
 * diretamente ao criar a ocorrência. A rota é PÚBLICA (sem sessão).
 *
 * Respostas:
 *  - 200 → FreguesiaDto (core/api/GeoDtos.kt)
 *  - 400 → lat/lon em falta, não numéricos ou fora de [-90, 90] / [-180, 180]
 *  - 404 → o ponto não fica em nenhuma freguesia (mar, fora de Portugal) → a app pede ao cidadão para escolher
 *  - 503 → servidor sem os limites (PDA_FREGUESIAS_FICHEIRO em falta ou ficheiro inválido; ver './pda mapa')
 * Os erros usam o JSON habitual (`ErroApi`, ver comum/Erros.kt).
 */

/** Valida `lat` e `lon` e devolve-os, ou lança [ErroNegocio] 400. */
internal fun validarCoordenadas(latTexto: String?, lonTexto: String?): Pair<Double, Double> {
    val lat = latTexto?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() && it in -90.0..90.0 }
    val lon = lonTexto?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() && it in -180.0..180.0 }
    if (lat == null || lon == null) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "Coordenadas inválidas: indique lat (entre -90 e 90) e lon (entre -180 e 180), ex.: ?lat=40.6303&lon=-8.6575.",
        )
    }
    return lat to lon
}

/**
 * `GET /geo/freguesia?lat=..&lon=..` — pública, ver o comentário no topo.
 *
 * @param freguesias polígonos carregados no arranque; `null` = limites não configurados → 503.
 */
fun Route.geoRoutes(freguesias: LocalizadorFreguesias?) {
    get("/geo/freguesia") {
        // Valida primeiro: um pedido mal formado é 400 mesmo sem os limites carregados.
        val (lat, lon) = validarCoordenadas(call.request.queryParameters["lat"], call.request.queryParameters["lon"])

        if (freguesias == null) {
            throw ErroNegocio(HttpStatusCode.ServiceUnavailable, "Localização de freguesias indisponível: o servidor não tem os limites configurados.")
        }

        val freguesia = freguesias.procurar(lat, lon)
            ?: throw ErroNegocio(HttpStatusCode.NotFound, "O ponto ($lat, $lon) não fica em nenhuma freguesia de Portugal.")
        call.respond(freguesia)
    }
}
