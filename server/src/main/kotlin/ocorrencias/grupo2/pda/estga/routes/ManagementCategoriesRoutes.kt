package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.SaveCategoryRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.ManagementCategories

private const val MAX_CATEGORY_NAME_LENGTH = 100
private val CATEGORY_RADIUS_METERS = 100..100_000

/**
 * Category management routes (PEDDA-82, PLATFORM_MANAGER only). The listing is `GET /categorias`.
 *
 *   POST /management/categories      → 201 CategoryDto
 *   PUT  /management/categories/{id} → 200 CategoryDto
 */
fun Route.managementCategoriesRoutes(categories: ManagementCategories) {
    requireRole(Roles.PLATFORM_MANAGER) {
        route("/management/categories") {
            post {
                val request = call.receive<SaveCategoryRequest>().validated()
                call.respond(HttpStatusCode.Created, categories.create(request.name, request.radiusMeters))
            }

            put("/{id}") {
                val id = call.managementId("id", "ID de categoria inválido.")
                val request = call.receive<SaveCategoryRequest>().validated()
                call.respond(HttpStatusCode.OK, categories.edit(id, request.name, request.radiusMeters))
            }
        }
    }
}

private fun SaveCategoryRequest.validated(): SaveCategoryRequest {
    if (radiusMeters !in CATEGORY_RADIUS_METERS) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O raio tem de estar entre ${CATEGORY_RADIUS_METERS.first} e ${CATEGORY_RADIUS_METERS.last} metros.",
        )
    }
    return copy(name = validateRequiredName(name, MAX_CATEGORY_NAME_LENGTH))
}
