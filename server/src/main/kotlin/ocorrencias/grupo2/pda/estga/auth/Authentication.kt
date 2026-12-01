package ocorrencias.grupo2.pda.estga.auth

import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*

fun Application.configurarAutenticacao(
    jwtService: JwtService
) {

    install(Authentication) {

        jwt("jwt") {

            realm = "ocorrencias-api"

            verifier(jwtService.verifier)

            validate { credential ->

                val userId = credential.payload
                    .subject
                    ?.toIntOrNull()

                if (userId != null) {

                    ServerSession(
                        userId = userId,
                        roleId = emptySet()
                    )

                } else {
                    null
                }
            }
        }
    }
}