package ocorrencias.grupo2.pda.estga.comum

import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.request.contentType

const val MAX_MULTIPART_REQUEST_BYTES = 32L * 1024 * 1024
const val MAX_JSON_REQUEST_BYTES = 1024L * 1024

fun Application.configureRequestLimits() {
    install(RequestBodyLimit) {
        bodyLimit { call ->
            val contentType = call.request.contentType()

            when {
                contentType.match(ContentType.MultiPart.FormData) ->
                    MAX_MULTIPART_REQUEST_BYTES

                contentType.match(ContentType.Application.Json) ->
                    MAX_JSON_REQUEST_BYTES

                else ->
                    Long.MAX_VALUE
            }
        }
    }
}