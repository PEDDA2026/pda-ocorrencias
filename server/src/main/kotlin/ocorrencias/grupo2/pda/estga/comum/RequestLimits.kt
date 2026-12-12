package ocorrencias.grupo2.pda.estga.comum

import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.request.contentType

const val MAX_MULTIPART_REQUEST_BYTES = 32L * 1024 * 1024

fun Application.configureRequestLimits() {
    install(RequestBodyLimit) {
        bodyLimit { call ->
            if (
                call.request.contentType()
                    .match(ContentType.MultiPart.FormData)
            ) {
                MAX_MULTIPART_REQUEST_BYTES
            } else {
                Long.MAX_VALUE
            }
        }
    }
}
