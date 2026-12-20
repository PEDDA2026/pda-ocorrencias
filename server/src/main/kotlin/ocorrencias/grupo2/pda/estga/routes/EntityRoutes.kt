package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.api.CreateTechnicianRequest
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.api.UpdateTechnicianRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.repositories.EntityManagers
import ocorrencias.grupo2.pda.estga.repositories.EntityTechniciansService

/**
 * Authenticated entity technician management routes (PEDDA-60, ENTITY_MANAGER only;
 * entity ID always comes from the authenticated token):
 *
 *   GET   /entity/technicians?q=&filter=&page=&pageSize= → 200 EntityTechniciansPageDto
 *   POST  /entity/technicians                            → 201 EntityMemberDto
 *   GET   /entity/technicians/{id}                       → 200 EntityTechnicianDetailDto
 *   PATCH /entity/technicians/{id}                       → 200 EntityMemberDto
 */
fun Route.entityTechniciansRoutes(service: EntityTechniciansService) {
    requireRole(Roles.ENTITY_MANAGER) {
        route("/entity/technicians") {
            get {
                val entityId = call.requireEntityId()
                val text = call.request.queryParameters["q"]?.takeIf { it.isNotBlank() }
                val filter = call.readTechnicianFilter()
                val (page, pageSize) = call.readTechnicianPageParams()

                call.respond(
                    HttpStatusCode.OK,
                    service.listTechnicians(entityId, text, filter, page, pageSize),
                )
            }

            post {
                val entityId = call.requireEntityId()
                val request = call.receive<CreateTechnicianRequest>()
                val created = service.createTechnician(entityId, request)
                call.respond(HttpStatusCode.Created, created)
            }

            get("/{id}") {
                val entityId = call.requireEntityId()
                val technicianId = call.readTechnicianId()
                val detail = service.getTechnicianDetail(entityId, technicianId)
                call.respond(HttpStatusCode.OK, detail)
            }

            patch("/{id}") {
                val entityId = call.requireEntityId()
                val technicianId = call.readTechnicianId()
                val request = call.receive<UpdateTechnicianRequest>()
                val updated = service.editTechnician(entityId, technicianId, request)
                call.respond(HttpStatusCode.OK, updated)
            }
        }
    }
}

/**
 * Entity manager accounts for the caller's own entity (ENTITY_MANAGER only; no editing of peers):
 *
 *   GET  /entity/managers?q=&page=&pageSize= → 200 Page<EntityTeamMemberDto>
 *   POST /entity/managers                    → 201 EntityMemberDto
 */
fun Route.entityManagersRoutes(managers: EntityManagers) {
    requireRole(Roles.ENTITY_MANAGER) {
        route("/entity/managers") {
            get {
                call.respond(
                    HttpStatusCode.OK,
                    managers.list(call.requireEntityId(), call.searchText(), call.managementPage()),
                )
            }

            post {
                val request = call.receive<CreateAccountRequest>()
                val created = managers.create(
                    entityId = call.requireEntityId(),
                    name = validateAccountName(request.name),
                    email = validateAccountEmail(request.email),
                    passwordHash = validateAndHashPassword(request.password, request.confirmPassword),
                )
                call.respond(HttpStatusCode.Created, created)
            }
        }
    }
}

private fun ApplicationCall.requireEntityId(): Int =
    user().entityId
        ?: throw ErroNegocio(HttpStatusCode.Forbidden, "Conta sem entidade associada.")

private fun ApplicationCall.readTechnicianId(): Int =
    parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de técnico inválido.")

private fun ApplicationCall.readTechnicianFilter(): TechnicianAvailabilityFilter {
    val raw = request.queryParameters["filter"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: return TechnicianAvailabilityFilter.ALL

    return when (raw.uppercase()) {
        "ALL" -> TechnicianAvailabilityFilter.ALL
        "AVAILABLE" -> TechnicianAvailabilityFilter.AVAILABLE
        "IN_FIELD" -> TechnicianAvailabilityFilter.IN_FIELD
        else -> throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "Filtro de disponibilidade inválido ('$raw'). Use ALL, AVAILABLE ou IN_FIELD.",
        )
    }
}

private fun ApplicationCall.readTechnicianPageParams(): Pair<Int, Int> {
    val q = request.queryParameters
    val page = (q["page"]?.toIntOrNull() ?: IncidentFilter.DEFAULT_PAGE).coerceAtLeast(1)
    val pageSize = (q["pageSize"]?.toIntOrNull() ?: IncidentFilter.DEFAULT_PAGE_SIZE)
        .coerceIn(1, IncidentFilter.MAX_PAGE_SIZE)
    return page to pageSize
}
