package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.auth.InvalidCredentialsException

private val EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private const val MAX_PASSWORD_BYTES = 72
private const val MAX_EMAIL_LENGTH = 254

/**
 * Public account routes: citizen registration and login.
 *
 *   POST /contas        → 201 LoginResponse (citizen registration + immediate session)
 *   POST /contas/sessao → 200 LoginResponse (login)
 */
fun Route.authRoutes(authService: AuthService) {
    route("/contas") {
        post {
            val request = call.receive<RegisterRequest>()

            val response = authService.register(
                name = request.name,
                email = request.email,
                password = request.password,
            )

            call.respond(HttpStatusCode.Created, response)
        }

        post("/sessao") {
            val request = call.receive<LoginRequest>()

            val email = request.email.trim().lowercase()
            val password = request.password

            if (
                email.isEmpty() ||
                email.length > MAX_EMAIL_LENGTH ||
                !EMAIL_REGEX.matches(email) ||
                password.isEmpty() ||
                password.encodeToByteArray().size > MAX_PASSWORD_BYTES
            ) {
                throw InvalidCredentialsException()
            }

            val response = authService.login(
                email = email,
                password = password,
            )

            call.respond(HttpStatusCode.OK, response)
        }
    }
}
