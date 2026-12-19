package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.AlertAreaRequest
import ocorrencias.grupo2.pda.estga.api.BlockRequest
import ocorrencias.grupo2.pda.estga.api.CreateTeamMemberRequest
import ocorrencias.grupo2.pda.estga.api.EntityAreaRequest
import ocorrencias.grupo2.pda.estga.api.ManagedEntityDto
import ocorrencias.grupo2.pda.estga.api.SaveEntityRequest
import ocorrencias.grupo2.pda.estga.api.UpdateTeamMemberRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.repositories.ManagementEntities
import ocorrencias.grupo2.pda.estga.users.UserRoles

private const val MAX_ENTITY_NAME_LENGTH = 150
private val AREA_TYPES = setOf(
    AlertAreaRequest.TYPE_DISTRITO,
    AlertAreaRequest.TYPE_CONCELHO,
    AlertAreaRequest.TYPE_FREGUESIA,
)
private val TEAM_ROLES = setOf(Roles.TECHNICIAN, Roles.ENTITY_MANAGER)

/**
 * Entity and team management routes (PEDDA-83, PLATFORM_MANAGER only):
 *
 *   GET  /management/entities?q=&page=&pageSize=                 → 200 Page<ManagedEntitySummaryDto>
 *   POST /management/entities                                    → 201 ManagedEntityDto
 *   GET  /management/entities/{id}                               → 200 ManagedEntityDto
 *   PUT  /management/entities/{id}                               → 200 ManagedEntityDto
 *   PUT  /management/entities/{id}/block                         → 204
 *   GET  /management/entities/{id}/team?role=&q=&page=&pageSize= → 200 Page<EntityTeamMemberDto>
 *   POST /management/entities/{id}/team                          → 201 EntityMemberDto
 *   PUT  /management/entities/{id}/team/{memberId}               → 200 EntityMemberDto
 *
 * A single member is blocked with `PUT /management/users/{id}/block`.
 */
fun Route.managementEntitiesRoutes(entities: ManagementEntities) {
    requireRole(Roles.PLATFORM_MANAGER) {
        route("/management/entities") {
            get {
                call.respond(HttpStatusCode.OK, entities.list(call.searchText(), call.managementPage()))
            }

            post {
                val request = call.receive<SaveEntityRequest>().validated()
                val entityId = entities.create(request)
                call.respond(HttpStatusCode.Created, entities.findOrFail(entityId))
            }

            route("/{id}") {
                get {
                    call.respond(HttpStatusCode.OK, entities.findOrFail(call.entityId()))
                }

                put {
                    val entityId = call.entityId()
                    entities.edit(entityId, call.receive<SaveEntityRequest>().validated())
                    call.respond(HttpStatusCode.OK, entities.findOrFail(entityId))
                }

                put("/block") {
                    entities.setBlocked(call.entityId(), call.receive<BlockRequest>().blocked)
                    call.respond(HttpStatusCode.NoContent)
                }

                entityTeamRoutes(entities)
            }
        }
    }
}

private fun Route.entityTeamRoutes(entities: ManagementEntities) {
    route("/team") {
        get {
            val role = call.request.queryParameters["role"]?.takeIf { it.isNotBlank() }?.let(::validateTeamRole)
            call.respond(
                HttpStatusCode.OK,
                entities.team(call.entityId(), role, call.searchText(), call.managementPage()),
            )
        }

        post {
            val entityId = call.entityId()
            val request = call.receive<CreateTeamMemberRequest>()
            val created = entities.createMember(
                entityId = entityId,
                role = validateTeamRole(request.role),
                name = validateAccountName(request.name),
                email = validateAccountEmail(request.email),
                passwordHash = validateAndHashPassword(request.password, request.confirmPassword),
            )
            call.respond(HttpStatusCode.Created, created)
        }

        put("/{memberId}") {
            val entityId = call.entityId()
            val memberId = call.managementId("memberId", "ID de membro inválido.")
            val request = call.receive<UpdateTeamMemberRequest>()
            val role = validateTeamRole(request.role)

            if (request.name == null && request.email == null && request.password == null) {
                throw ErroNegocio(HttpStatusCode.BadRequest, "Indique pelo menos um campo para atualizar.")
            }

            val updated = entities.editMember(
                entityId = entityId,
                role = role,
                memberId = memberId,
                name = request.name?.let(::validateAccountName),
                email = request.email?.let(::validateAccountEmail),
                passwordHash = request.password?.let {
                    validateAndHashPassword(it, request.confirmPassword ?: it)
                },
            )
            call.respond(HttpStatusCode.OK, updated)
        }
    }
}

private fun ApplicationCall.entityId(): Int = managementId("id", "ID de entidade inválido.")

private suspend fun ManagementEntities.findOrFail(entityId: Int): ManagedEntityDto =
    find(entityId) ?: throw ErroNegocio(HttpStatusCode.NotFound, "Entidade não encontrada.")

private fun SaveEntityRequest.validated(): SaveEntityRequest {
    val normalizedAreas = areas.map { EntityAreaRequest(type = it.type.trim().uppercase(), id = it.id.trim()) }
    val error = when {
        categoryIds.isEmpty() -> "Selecione pelo menos uma categoria."
        areas.isEmpty() -> "Selecione pelo menos uma área de atuação."
        normalizedAreas.any { it.type !in AREA_TYPES } ->
            "Tipo de área inválido. Use DISTRITO, CONCELHO ou FREGUESIA."
        else -> null
    }
    if (error != null) {
        throw ErroNegocio(HttpStatusCode.BadRequest, error)
    }
    normalizedAreas.forEach { rejectNullCharacter(it.id) }

    return copy(name = validateRequiredName(name, MAX_ENTITY_NAME_LENGTH), areas = normalizedAreas)
}

private fun validateTeamRole(rawRole: String): String =
    UserRoles.normalize(rawRole).takeIf { it in TEAM_ROLES }
        ?: throw ErroNegocio(HttpStatusCode.BadRequest, "Papel inválido. Use TECNICO ou GESTOR_ENTIDADE.")
