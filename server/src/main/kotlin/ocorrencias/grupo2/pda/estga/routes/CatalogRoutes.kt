package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.CatalogRepository

/**
 * Rotas públicas de catálogo e listas geo em cascata (PEDDA-22 / PEDDA-92).
 *
 *   GET /categorias                       → 200 List<CategoryDto>
 *   GET /geo/distritos                    → 200 List<GeoItemDto>
 *   GET /geo/distritos/{id}/concelhos     → 200 List<GeoItemDto> (404 se distrito inexistente)
 *   GET /geo/concelhos/{id}/freguesias    → 200 List<GeoItemDto> (404 se concelho inexistente)
 */
fun Route.catalogRoutes(catalog: CatalogRepository) {
    get("/categorias") {
        call.respond(HttpStatusCode.OK, catalog.listCategories())
    }

    get("/geo/distritos") {
        call.respond(HttpStatusCode.OK, catalog.listDistritos())
    }

    get("/geo/distritos/{id}/concelhos") {
        val distritoId = call.parameters["id"]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Identificador de distrito inválido.")

        call.respond(HttpStatusCode.OK, catalog.listConcelhos(distritoId))
    }

    get("/geo/concelhos/{id}/freguesias") {
        val concelhoId = call.parameters["id"]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Identificador de concelho inválido.")

        call.respond(HttpStatusCode.OK, catalog.listFreguesias(concelhoId))
    }
}
