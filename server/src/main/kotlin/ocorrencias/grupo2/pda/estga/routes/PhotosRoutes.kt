package ocorrencias.grupo2.pda.estga.routes

import io.ktor.http.CacheControl
import io.ktor.http.HttpHeaders
import io.ktor.server.response.cacheControl
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage

fun Route.photosRoutes(photosStorage: PhotosStorage) {
    route("/photos") {
        get("/default") {
            val photo = withContext(Dispatchers.IO) {
                photosStorage.loadDefault()
            }
            call.response.cacheControl(CacheControl.MaxAge(maxAgeSeconds = 300))
            call.response.header(HttpHeaders.ContentDisposition, "inline")
            call.respondBytes(bytes = photo.bytes, contentType = photo.contentType)
        }

        get("/{ref}") {
            val ref = call.parameters["ref"].orEmpty()
            val photo = withContext(Dispatchers.IO) {
                photosStorage.loadOrDefault(ref)
            }
            if (!photo.isDefault) {
                call.response.cacheControl(CacheControl.MaxAge(maxAgeSeconds = 3600))
            } else {
                call.response.cacheControl(CacheControl.NoCache(null))
            }
            call.response.header(HttpHeaders.ContentDisposition, "inline")
            call.respondBytes(bytes = photo.bytes, contentType = photo.contentType)
        }
    }
}
