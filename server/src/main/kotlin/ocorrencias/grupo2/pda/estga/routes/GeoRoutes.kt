package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.listConcelhos
import ocorrencias.grupo2.pda.estga.bd.listDistritos
import ocorrencias.grupo2.pda.estga.bd.listFreguesiasSimple
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias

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
 * Rotas de geografia (`/geo/...`).
 */
fun Route.geoRoutes(freguesias: LocalizadorFreguesias?, bd: BaseDados? = null) {
    get("/geo/freguesia") {
        val (lat, lon) = validarCoordenadas(call.request.queryParameters["lat"], call.request.queryParameters["lon"])

        if (freguesias == null) {
            throw ErroNegocio(HttpStatusCode.ServiceUnavailable, "Localização de freguesias indisponível: o servidor não tem os limites configurados.")
        }

        val freguesia = freguesias.procurar(lat, lon)
            ?: throw ErroNegocio(HttpStatusCode.NotFound, "O ponto ($lat, $lon) não fica em nenhuma freguesia de Portugal.")
        call.respond(freguesia)
    }

    if (bd != null) {
        get("/geo/distritos") {
            val distritos = bd.listDistritos()
            call.respond(distritos)
        }

        get("/geo/concelhos") {
            val distritoId = call.request.queryParameters["distritoId"]
            val concelhos = bd.listConcelhos(distritoId)
            call.respond(concelhos)
        }

        get("/geo/freguesias") {
            val concelhoId = call.request.queryParameters["concelhoId"]
            val freguesiasList = bd.listFreguesiasSimple(concelhoId)
            call.respond(freguesiasList)
        }
    }
}
