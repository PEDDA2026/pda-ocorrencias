package ocorrencias.grupo2.pda.estga.comum

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.cio.CIOMultipartDataBase
import io.ktor.http.content.*
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.request.contentLength
import io.ktor.server.request.contentType
import io.ktor.server.request.header
import io.ktor.server.request.receiveChannel
import io.ktor.utils.io.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.io.IOException
import kotlinx.io.bytestring.encodeToByteString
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

// A raw null character, or its JSON escape when the backslash is not itself escaped.
private val NULL_CHARACTER_REGEX = Regex("""\x00|(?<!\\)(?:\\\\)*+\\u0000""")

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

    forEachPartOfCompleteBody { part ->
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

    if (NULL_CHARACTER_REGEX.containsMatchIn(rawJson)) {
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O texto não pode conter o carácter nulo.",
        )
    }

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

/**
 * Like `receiveMultipart().forEachPart`, but fails with 400 when the body ends before the final boundary.
 *
 * Ktor takes any end of the body as the end of the last part. A chunked upload whose connection drops
 * would then be accepted with its last photo truncated.
 */
@OptIn(InternalAPI::class)
private suspend fun ApplicationCall.forEachPartOfCompleteBody(
    onPart: suspend (PartData) -> Unit,
) {
    val boundary = request.contentType().parameter("boundary")
        ?: throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O pedido multipart não indica o boundary.",
        )
    val finalBoundary = "\r\n--$boundary--".encodeToByteString()
    val body = receiveChannel()
    var complete = false

    try {
        coroutineScope {
            // Unconfined, like Ktor's own parser: releasing a part may block this thread until the part is read.
            val checkedBody = writer(Dispatchers.Unconfined) {
                body.readUntil(finalBoundary, channel)
                complete = true
                channel.writeFully(finalBoundary.toByteArray())
                body.copyTo(channel)
            }.channel

            CIOMultipartDataBase(
                coroutineContext = coroutineContext + Dispatchers.Unconfined,
                channel = checkedBody,
                contentType = request.header(HttpHeaders.ContentType).orEmpty(),
                contentLength = request.contentLength(),
                formFieldLimit = MAX_MULTIPART_REQUEST_BYTES,
            ).forEachPart(onPart)
        }
    } catch (exception: PayloadTooLargeException) {
        throw exception
    } catch (exception: IOException) {
        if (complete) throw exception
        throw ErroNegocio(
            HttpStatusCode.BadRequest,
            "O pedido chegou incompleto. Tente novamente.",
        )
    }
}
