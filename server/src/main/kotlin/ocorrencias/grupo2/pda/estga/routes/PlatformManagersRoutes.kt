package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.CreateAccountRequest
import ocorrencias.grupo2.pda.estga.auth.Roles
import ocorrencias.grupo2.pda.estga.auth.requireRole
import ocorrencias.grupo2.pda.estga.repositories.PlatformManagers

/**
 * Platform manager accounts (PEDDA-84, PLATFORM_MANAGER only). The own account is `/contas/eu`.
 *
 *   GET  /management/platform-managers?q=&page=&pageSize= → 200 Page<PlatformManagerDto>
 *   POST /management/platform-managers                    → 201 PlatformManagerDto
 */
fun Route.platformManagersRoutes(managers: PlatformManagers) {
    requireRole(Roles.PLATFORM_MANAGER) {
        route("/management/platform-managers") {
            get {
                call.respond(HttpStatusCode.OK, managers.list(call.searchText(), call.managementPage()))
            }

            post {
                val request = call.receive<CreateAccountRequest>()
                val created = managers.create(
                    name = validateAccountName(request.name),
                    email = validateAccountEmail(request.email),
                    passwordHash = validateAndHashPassword(request.password, request.confirmPassword),
                )
                call.respond(HttpStatusCode.Created, created)
            }
        }
    }
}
