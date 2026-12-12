package ocorrencias.grupo2.pda.estga.comum

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.*
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentType
import io.ktor.server.request.receiveMultipart
import io.ktor.utils.io.*
import kotlinx.io.readByteArray
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import ocorrencias.grupo2.pda.estga.photos.PhotosStorage

data class MultipartRequest<T>(
    val data: T,
    val photos: List<ByteArray>,
)

private const val MAX_PHOTOS = 6
private const val MAX_JSON_BYTES = 64 * 1024
private const val MAX_PHOTO_BYTES = PhotosStorage.DEFAULT_MAX_SIZE_BYTES
private const val MAX_TOTAL_PHOTO_BYTES = MAX_PHOTOS * MAX_PHOTO_BYTES

private val PHOTO_FIELD_REGEX = Regex("^foto[0-5]$")

suspend inline fun <reified T> ApplicationCall.receiveMultipartRequest(
    photosStorage: PhotosStorage,
    json: Json = Json.Default,
): MultipartRequest<T> =
    receiveMultipartRequest(
        serializer = serializer<T>(),
        photosStorage = photosStorage,
        json = json,
    )

suspend fun <T> ApplicationCall.receiveMultipartRequest(
    serializer: KSerializer<T>,
    photosStorage: PhotosStorage,
    json: Json = Json.Default,
): MultipartRequest<T> {
    if (!request.contentType().match(ContentType.MultiPart.FormData)) {
        throw ErroNegocio(
            HttpStatusCode.UnsupportedMediaType,
            "O pedido deve utilizar multipart/form-data.",
        )
    }

    var jsonData: String? = null
    var totalPhotoBytes = 0

    val photos = sortedMapOf<Int, ByteArray>()

    val multipart = receiveMultipart(
        formFieldLimit = MAX_PHOTO_BYTES.toLong() + 1,
    )

    multipart.forEachPart { part ->
        try {
            when (part) {
                is PartData.FormItem -> {
                    if (part.name != "dados") {
                        throw ErroNegocio(
                            HttpStatusCode.BadRequest,
                            "Campo multipart inesperado: ${part.name}.",
                        )
                    }

                    if (jsonData != null) {
                        throw ErroNegocio(
                            HttpStatusCode.BadRequest,
                            "O campo dados não pode estar duplicado.",
                        )
                    }

                    if (part.value.encodeToByteArray().size > MAX_JSON_BYTES) {
                        throw ErroNegocio(
                            HttpStatusCode.PayloadTooLarge,
                            "O campo dados excede o tamanho máximo permitido.",
                        )
                    }

                    jsonData = part.value
                }

                is PartData.FileItem -> {
                    val fieldName = part.name.orEmpty()

                    if (!PHOTO_FIELD_REGEX.matches(fieldName)) {
                        throw ErroNegocio(
                            HttpStatusCode.BadRequest,
                            "Campo de fotografia inválido: $fieldName.",
                        )
                    }

                    val index = fieldName.removePrefix("foto").toInt()

                    if (photos.containsKey(index)) {
                        throw ErroNegocio(
                            HttpStatusCode.BadRequest,
                            "O campo $fieldName não pode estar duplicado.",
                        )
                    }

                    if (photos.size >= MAX_PHOTOS) {
                        throw ErroNegocio(
                            HttpStatusCode.BadRequest,
                            "Só podem ser enviadas $MAX_PHOTOS fotografias.",
                        )
                    }

                    val bytes = part.provider()
                        .readBuffer(MAX_PHOTO_BYTES.toLong() + 1)
                        .readByteArray()

                    if (bytes.size > MAX_PHOTO_BYTES) {
                        throw ErroNegocio(
                            HttpStatusCode.PayloadTooLarge,
                            "A fotografia excede o tamanho máximo permitido.",
                        )
                    }

                    totalPhotoBytes += bytes.size

                    if (totalPhotoBytes > MAX_TOTAL_PHOTO_BYTES) {
                        throw ErroNegocio(
                            HttpStatusCode.PayloadTooLarge,
                            "O tamanho total das fotografias excede o limite permitido.",
                        )
                    }

                    photosStorage.validate(bytes)

                    photos[index] = bytes
                }

                else -> {
                    throw ErroNegocio(
                        HttpStatusCode.BadRequest,
                        "Tipo de campo multipart não suportado.",
                    )
                }
            }
        } finally {
            part.release()
        }
    }

    val rawJson = jsonData
        ?: throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O campo dados é obrigatório.",
        )

    val data = try {
        json.decodeFromString(serializer, rawJson)
    } catch (exception: SerializationException) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O campo dados contém JSON inválido.",
        )
    }

    return MultipartRequest(
        data = data,
        photos = photos.values.toList(),
    )
}
