package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.CreateIncidentRequest
import ocorrencias.grupo2.pda.estga.api.CreateIncidentResponse
import ocorrencias.grupo2.pda.estga.api.EntityIncidentsPageDto
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.auth.user
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.receiveMultipartRequest
import ocorrencias.grupo2.pda.estga.geo.LocalizadorFreguesias
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.incidents.IncidentSortOrder
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.photos.withSavedPhotos
import ocorrencias.grupo2.pda.estga.repositories.IncidentCreator
import ocorrencias.grupo2.pda.estga.repositories.IncidentListings
import ocorrencias.grupo2.pda.estga.repositories.IncidentScope
import ocorrencias.grupo2.pda.estga.repositories.IncidentsRepository
import ocorrencias.grupo2.pda.estga.rules.IncidentValidation

/**
 * Public incident routes:
 *
 *   GET /incidents?q=&categoryId=&lat=&lon=&radiusMeters=&includeClosed=&order=&page=&pageSize=
 *   GET /incidents/{id}
 */
fun Route.incidentsRoutes(incidents: IncidentsRepository) {
    route("/incidents") {
        get {
            val filter = call.readIncidentFilter()
            val (page, pageSize) = call.readPageParams()
            call.respond(HttpStatusCode.OK, incidents.listIncidents(filter, page, pageSize))
        }

        get("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }
                ?: throw ErroNegocio(HttpStatusCode.BadRequest, "ID de ocorrência inválido.")

            val incident = incidents.getIncidentDetail(id)
                ?: throw ErroNegocio(HttpStatusCode.NotFound, "Ocorrência não encontrada.")

            call.respond(HttpStatusCode.OK, incident)
        }
    }
}

/**
 * Authenticated incident listing routes (PEDDA-21):
 *
 *   GET /accounts/me/incidents?lat=&lon=&page=&pageSize=                                           → Page<IncidentSummaryDto> (CITIZEN)
 *   GET /entity/incidents?q=&stateId=&categoryId=&freguesiaId=&withoutTechnician=&includeClosed=   → EntityIncidentsPageDto (ENTITY_MANAGER)
 *   GET /technician/assigned-incidents?stateId=&includeClosed=&lat=&lon=&page=&pageSize=           → Page<IncidentSummaryDto> (TECHNICIAN)
 */
fun Route.incidentListingsRoutes(listings: IncidentListings) {
    requireRole(Roles.CITIZEN) {
        get("/accounts/me/incidents") {
            val filter = call.readIncidentFilter()
            val (page, pageSize) = call.readPageParams()
            call.respond(
                HttpStatusCode.OK,
                listings.list(IncidentScope.ReportedBy(call.user().userId), filter, page, pageSize),
            )
        }
    }

    requireRole(Roles.ENTITY_MANAGER) {
        get("/entity/incidents") {
            val entityId = call.user().entityId
                ?: throw ErroNegocio(HttpStatusCode.Forbidden, "Conta sem entidade associada.")
            val filter = call.readIncidentFilter()
            val (page, pageSize) = call.readPageParams()
            call.respond(
                HttpStatusCode.OK,
                EntityIncidentsPageDto(
                    page = listings.list(IncidentScope.ForEntity(entityId), filter, page, pageSize),
                    counts = listings.countsForEntity(entityId),
                ),
            )
        }
    }

    requireRole(Roles.TECHNICIAN) {
        get("/technician/assigned-incidents") {
            val filter = call.readIncidentFilter()
            val (page, pageSize) = call.readPageParams()
            call.respond(
                HttpStatusCode.OK,
                listings.list(IncidentScope.AssignedTo(call.user().userId), filter, page, pageSize),
            )
        }
    }
}

/**
 * Authenticated incident creation route (PEDDA-23):
 *
 *   POST /incidents → 201 CreateIncidentResponse (CITIZEN)
 *
 * Multipart parts: `dados` (CreateIncidentRequest as JSON) and optional `foto0`..`foto5`.
 * Points outside every freguesia (abroad, sea) are rejected: no entity would ever see the incident.
 */
fun Route.incidentCreationRoutes(
    creator: IncidentCreator,
    freguesias: LocalizadorFreguesias?,
    photosStorage: PhotosStorage,
) {
    requireRole(Roles.CITIZEN) {
        post("/incidents") {
            val (data, photos) = call.receiveMultipartRequest<CreateIncidentRequest>(photosStorage)

            val errors = IncidentValidation.validate(data, photos.size)
            if (errors.isNotEmpty()) {
                throw ErroNegocio(HttpStatusCode.BadRequest, errors.joinToString(" ") { it.message })
            }

            if (freguesias == null) {
                throw ErroNegocio(
                    HttpStatusCode.ServiceUnavailable,
                    "Criação de ocorrências indisponível: o servidor não tem os limites das freguesias configurados.",
                )
            }
            val freguesiaId = freguesias.procurar(lat = data.y, lon = data.x)?.id
                ?: throw ErroNegocio(HttpStatusCode.BadRequest, "A localização tem de ficar em Portugal.")

            val id = photosStorage.withSavedPhotos(photos) { refs ->
                creator.create(call.user().userId, data, freguesiaId, refs)
            }
            call.respond(HttpStatusCode.Created, CreateIncidentResponse(id))
        }
    }
}

private fun ApplicationCall.readIncidentFilter(): IncidentFilter {
    val q = request.queryParameters
    val order = when (q["order"]?.trim()?.uppercase()) {
        "DISTANCE" -> IncidentSortOrder.DISTANCE
        else -> IncidentSortOrder.RECENT
    }
    return IncidentFilter(
        text = q["q"]?.takeIf { it.isNotBlank() },
        categoryId = q["categoryId"]?.toIntOrNull(),
        stateId = q["stateId"]?.toIntOrNull(),
        freguesiaId = q["freguesiaId"]?.takeIf { it.isNotBlank() },
        lat = q["lat"]?.toDoubleOrNull(),
        lon = q["lon"]?.toDoubleOrNull(),
        radiusMeters = q["radiusMeters"]?.toIntOrNull()?.takeIf { it >= 0 },
        withoutTechnician = q["withoutTechnician"]?.toBooleanStrictOrNull(),
        includeClosed = q["includeClosed"]?.toBooleanStrictOrNull() ?: true,
        order = order,
    )
}

private fun ApplicationCall.readPageParams(): Pair<Int, Int> {
    val q = request.queryParameters
    val page = (q["page"]?.toIntOrNull() ?: IncidentFilter.DEFAULT_PAGE).coerceAtLeast(1)
    val pageSize = (q["pageSize"]?.toIntOrNull() ?: IncidentFilter.DEFAULT_PAGE_SIZE)
        .coerceIn(1, IncidentFilter.MAX_PAGE_SIZE)
    return page to pageSize
}
