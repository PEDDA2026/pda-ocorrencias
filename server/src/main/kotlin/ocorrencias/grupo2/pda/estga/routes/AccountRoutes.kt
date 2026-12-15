package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.ChangePasswordRequest
import ocorrencias.grupo2.pda.estga.api.UpdateProfileRequest
import ocorrencias.grupo2.pda.estga.auth.AccountService
import ocorrencias.grupo2.pda.estga.auth.user

/**
 * Authenticated self-account routes (PEDDA-22 / PEDDA-90).
 *
 *   GET    /contas/eu          → 200 AuthUserResponse
 *   PATCH  /contas/eu          → 200 AuthUserResponse
 *   PUT    /contas/eu/password → 204 No Content
 *   DELETE /contas/eu          → 204 No Content
 */
fun Route.accountRoutes(accountService: AccountService) {
    authenticate("jwt") {
        route("/contas/eu") {
            get {
                val profile = accountService.getProfile(call.user().userId)
                call.respond(HttpStatusCode.OK, profile)
            }

            patch {
                val request = call.receive<UpdateProfileRequest>()
                val updated = accountService.updateProfile(
                    userId = call.user().userId,
                    name = request.name,
                    email = request.email,
                )
                call.respond(HttpStatusCode.OK, updated)
            }

            put("/password") {
                val request = call.receive<ChangePasswordRequest>()
                accountService.changePassword(
                    userId = call.user().userId,
                    currentPassword = request.currentPassword,
                    newPassword = request.newPassword,
                )
                call.respond(HttpStatusCode.NoContent)
            }

            delete {
                accountService.deleteAccount(call.user().userId)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}
