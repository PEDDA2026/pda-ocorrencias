package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.LoginRequest
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.auth.AuthService
import ocorrencias.grupo2.pda.estga.auth.InvalidCredentialsException
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.registerUser
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import ocorrencias.grupo2.pda.estga.comum.PasswordHasher

private val EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private const val MIN_PASSWORD_LENGTH = 8
private const val MAX_PASSWORD_BYTES = 72
private const val MAX_NAME_LENGTH = 100
private const val MAX_EMAIL_LENGTH = 254

/**
 * Registers all public authentication routes.
 */
fun Route.authRoutes(
    bd: BaseDados,
    authService: AuthService,
) {
    loginRoutes(authService)

    // Public registration endpoint
    route("/auth") {
        post("/register") {
            val request = call.receive<RegisterRequest>()

            val name = request.name.trim()
            val email = request.email.trim().lowercase()
            val password = request.password

            if (name.isEmpty()) {
                throw ErroNegocio(
                    HttpStatusCode.BadRequest,
                    "O nome é obrigatório.",
                )
            }

            if (name.length > MAX_NAME_LENGTH) {
                throw ErroNegocio(
                    HttpStatusCode.BadRequest,
                    "O nome não pode exceder $MAX_NAME_LENGTH caracteres.",
                )
            }

            if (
                email.isEmpty() ||
                email.length > MAX_EMAIL_LENGTH ||
                !EMAIL_REGEX.matches(email)
            ) {
                throw ErroNegocio(
                    HttpStatusCode.BadRequest,
                    "O endereço de email não é válido.",
                )
            }

            if (password.length < MIN_PASSWORD_LENGTH) {
                throw ErroNegocio(
                    HttpStatusCode.BadRequest,
                    "A password deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres.",
                )
            }

            if (password.encodeToByteArray().size > MAX_PASSWORD_BYTES) {
                throw ErroNegocio(
                    HttpStatusCode.BadRequest,
                    "A password não pode exceder $MAX_PASSWORD_BYTES bytes.",
                )
            }

            val passwordHash = withContext(Dispatchers.Default) {
                PasswordHasher.hash(password)
            }

            val createdUser = bd.registerUser(
                name = name,
                email = email,
                passwordHash = passwordHash,
            )

            call.respond(HttpStatusCode.Created, createdUser)
        }
    }
}

/**
 * Registers the public login endpoint independently of the
 * database connection, allowing isolated HTTP integration tests.
 */
fun Route.loginRoutes(authService: AuthService) {
    route("/contas") {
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