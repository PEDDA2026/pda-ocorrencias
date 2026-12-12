package ocorrencias.grupo2.pda.estga.auth

import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.routing.*

class AuthenticationRequiredException : RuntimeException(
    "Authentication is required."
)

class InsufficientRoleException : RuntimeException(
    "The user does not have the required role."
)

fun ApplicationCall.userOrNull(): ServerSession? =
    attributes.getOrNull(ServerSessionKey)

fun ApplicationCall.user(): ServerSession {
    return userOrNull()
        ?: throw AuthenticationRequiredException()
}

private class AuthorizationConfig {
    var roles: Set<String> = emptySet()
}

private val RoleAuthorization = createRouteScopedPlugin(
    name = "RoleAuthorization",
    createConfiguration = ::AuthorizationConfig
) {
    val allowedRoles = pluginConfig.roles.toSet()

    on(AuthenticationChecked) { call ->

        if (call.response.isCommitted) {
            return@on
        }

        val session = call.user()

        if (session.role !in allowedRoles) {
            throw InsufficientRoleException()
        }
    }
}

fun Route.requireRole(
    vararg roles: String,
    block: Route.() -> Unit
) {
    require(roles.isNotEmpty()) {
        "At least one role must be specified."
    }

    authenticate("jwt") {
        route("") {
            install(RoleAuthorization) {
                this.roles = roles.toSet()
            }

            block()
        }
    }
}
