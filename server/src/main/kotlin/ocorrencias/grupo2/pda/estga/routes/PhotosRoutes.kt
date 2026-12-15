package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.CacheControl
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.cacheControl
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.auth.userOrNull
import ocorrencias.grupo2.pda.estga.comum.ErroApi
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage
import ocorrencias.grupo2.pda.estga.repositories.PhotoVisibilityLookup

private val PHOTO_REFERENCE_REGEX = Regex(
    "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-" +
        "[0-9a-f]{4}-[0-9a-f]{12}\\.(jpeg|png|webp)$",
)

fun Route.photosRoutes(
    photosStorage: PhotosStorage,
    photoVisibilityLookup: PhotoVisibilityLookup? = null,
    authenticationEnabled: Boolean = false,
) {
    route("/photos") {
        get("/default") {
            val photo = withContext(Dispatchers.IO) {
                photosStorage.loadDefault()
            }

            call.response.cacheControl(
                CacheControl.MaxAge(maxAgeSeconds = 300),
            )

            call.response.header(
                HttpHeaders.ContentDisposition,
                "inline",
            )

            call.respondBytes(
                bytes = photo.bytes,
                contentType = photo.contentType,
            )
        }

        if (authenticationEnabled) {
            authenticate("jwt", optional = true) {
                get("/{ref}") {
                    call.serveAuthorizedPhoto(
                        photosStorage,
                        photoVisibilityLookup,
                    )
                }
            }
        } else {
            get("/{ref}") {
                call.serveAuthorizedPhoto(
                    photosStorage,
                    null,
                )
            }
        }
    }
}

private suspend fun ApplicationCall.serveAuthorizedPhoto(
    photosStorage: PhotosStorage,
    photoVisibilityLookup: PhotoVisibilityLookup?,
) {
    response.header(
        HttpHeaders.CacheControl,
        "private, no-store",
    )

    val reference = parameters["ref"].orEmpty()

    if (!PHOTO_REFERENCE_REGEX.matches(reference)) {
        respondPhotoNotFound()
        return
    }

    if (photoVisibilityLookup == null) {
        respond(
            HttpStatusCode.ServiceUnavailable,
            ErroApi(
                codigo = HttpStatusCode.ServiceUnavailable.value,
                mensagem = "Verificação de visibilidade indisponível.",
                codigoErro = "VISIBILIDADE_INDISPONIVEL",
            ),
        )
        return
    }

    val userId = userOrNull()?.userId

    if (!photoVisibilityLookup.isVisible(reference, userId)) {
        respondPhotoNotFound()
        return
    }

    val photo = withContext(Dispatchers.IO) {
        photosStorage.load(reference)
    }

    if (photo == null) {
        respondPhotoNotFound()
        return
    }

    response.header(
        HttpHeaders.ContentDisposition,
        "inline",
    )

    response.header(
        "X-Content-Type-Options",
        "nosniff",
    )

    respondBytes(
        bytes = photo.bytes,
        contentType = photo.contentType,
    )
}

private suspend fun ApplicationCall.respondPhotoNotFound() {
    respond(
        HttpStatusCode.NotFound,
        ErroApi(
            codigo = HttpStatusCode.NotFound.value,
            mensagem = "Fotografia não encontrada.",
            codigoErro = "FOTOGRAFIA_NAO_ENCONTRADA",
        ),
    )
}