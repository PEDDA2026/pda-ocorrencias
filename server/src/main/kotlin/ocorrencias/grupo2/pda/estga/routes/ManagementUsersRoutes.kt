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
import ocorrencias.grupo2.pda.estga.api.BlockRequest
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.api.UpdateCitizenRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.repositories.ManagementUsers

/**
 * Account management routes (PEDDA-81, PLATFORM_MANAGER only):
 *
 *   GET  /management/users?q=&page=&pageSize=          → 200 Page<ManagedUserDto>
 *   GET  /management/users/{id}/incidents?page=&pageSize= → 200 Page<IncidentSummaryDto>, removed ones included
 *   POST /management/users                             → 201 AuthUserResponse (always a citizen)
 *   PUT  /management/users/{id}                        → 200 AuthUserResponse (citizens only)
 *   PUT  /management/users/{id}/block                  → 204 (any account but platform managers)
 */
fun Route.managementUsersRoutes(users: ManagementUsers) {
    requireRole(Roles.PLATFORM_MANAGER) {
        route("/management/users") {
            get {
                call.respond(HttpStatusCode.OK, users.list(call.searchText(), call.managementPage()))
            }

            post {
                val request = call.receive<CreateAccountRequest>()
                val created = users.createCitizen(
                    name = validateAccountName(request.name),
                    email = validateAccountEmail(request.email),
                    passwordHash = validateAndHashPassword(request.password, request.confirmPassword),
                )
                call.respond(HttpStatusCode.Created, created)
            }

            get("/{id}/incidents") {
                call.respond(HttpStatusCode.OK, users.incidents(call.userId(), call.managementPage()))
            }

            put("/{id}") {
                val userId = call.userId()
                val request = call.receive<UpdateCitizenRequest>()
                val updated = users.editCitizen(
                    userId = userId,
                    name = validateAccountName(request.name),
                    email = validateAccountEmail(request.email),
                    passwordHash = request.password?.let {
                        validateAndHashPassword(it, request.confirmPassword ?: it)
                    },
                )
                call.respond(HttpStatusCode.OK, updated)
            }

            put("/{id}/block") {
                users.setBlocked(call.userId(), call.receive<BlockRequest>().blocked)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun ApplicationCall.userId(): Int = managementId("id", "ID de utilizador inválido.")
