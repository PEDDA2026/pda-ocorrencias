package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.api.RegisterRequest
import ocorrencias.grupo2.pda.estga.auth.PasswordHasher
import ocorrencias.grupo2.pda.estga.bd.BaseDados
import ocorrencias.grupo2.pda.estga.bd.registerUser
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private const val MIN_PASSWORD_LENGTH = 8
private const val MAX_NAME_LENGTH = 100
private const val MAX_EMAIL_LENGTH = 254

fun Route.authRoutes(bd: BaseDados) {
    route("/auth") {
        post("/register") {
            val request = call.receive<RegisterRequest>()

            val name = request.name.trim()
            val email = request.email.trim().lowercase()
            val password = request.password

            if (name.isEmpty()) {
                throw ErroNegocio(HttpStatusCode.BadRequest, "O nome é obrigatório.")
            }
            if (name.length > MAX_NAME_LENGTH) {
                throw ErroNegocio(HttpStatusCode.BadRequest, "O nome não pode exceder $MAX_NAME_LENGTH caracteres.")
            }
            if (email.isEmpty() || email.length > MAX_EMAIL_LENGTH || !EMAIL_REGEX.matches(email)) {
                throw ErroNegocio(HttpStatusCode.BadRequest, "O endereço de email não é válido.")
            }
            if (password.length < MIN_PASSWORD_LENGTH) {
                throw ErroNegocio(
                    HttpStatusCode.BadRequest,
                    "A password deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres.",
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