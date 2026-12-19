package ocorrencias.grupo2.pda.estga.photos

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import ocorrencias.grupo2.pda.estga.comum.Configuracao
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

data class LoadedPhoto(
    val bytes: ByteArray,
    val contentType: ContentType,
    val isDefault: Boolean,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LoadedPhoto) return false
        return bytes.contentEquals(other.bytes) &&
                contentType == other.contentType &&
                isDefault == other.isDefault
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + contentType.hashCode()
        result = 31 * result + isDefault.hashCode()
        return result
    }
}

/**
 * Stores photographs in [photosDir]. Photographs missing there are also looked up in [legacyDir],
 * where they were stored before each schema had its own folder; nothing is written or deleted in it.
 */
class PhotosStorage(
    val photosDir: Path = Path.of(DEFAULT_PHOTOS_DIR),
    private val legacyDir: Path? = null,
    private val defaultPhotoResource: String = DEFAULT_PHOTO_RESOURCE,
    private val maxSizeBytes: Int = DEFAULT_MAX_SIZE_BYTES,
) {
    fun ensureDirectory() {
        Files.createDirectories(photosDir)
    }

    fun validate(bytes: ByteArray) {
        validateImage(bytes)
    }

    private fun validateImage(bytes: ByteArray): ImageFormat {
        if (bytes.isEmpty()) {
            throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "A imagem enviada está vazia."
            )
        }

        if (bytes.size > maxSizeBytes) {
            throw ErroNegocio(
                HttpStatusCode.PayloadTooLarge,
                "A imagem excede o tamanho máximo permitido " +
                        "(${maxSizeBytes / (1024 * 1024)} MB)."
            )
        }

        return detectImageFormat(bytes)
            ?: throw ErroNegocio(
                HttpStatusCode.BadRequest,
                "Formato de imagem não suportado. Envie JPEG, PNG ou WebP."
            )
    }

    fun save(bytes: ByteArray): String {
        val detected = validateImage(bytes)

        ensureDirectory()

        val ref = "${UUID.randomUUID()}.${detected.extension}"

        val target = resolveSafePath(ref)
            ?: throw ErroNegocio(
                HttpStatusCode.InternalServerError,
                "Nome de ficheiro gerado inválido."
            )

        val temporaryFile = Files.createTempFile(
            target.parent,
            ".photo-",
            ".tmp",
        )

        try {
            Files.write(temporaryFile, bytes)

            Files.move(
                temporaryFile,
                target,
                StandardCopyOption.ATOMIC_MOVE,
            )

            return ref
        } catch (failure: Throwable) {
            try {
                Files.deleteIfExists(temporaryFile)
            } catch (cleanupFailure: Exception) {
                failure.addSuppressed(cleanupFailure)
            }

            throw failure
        }
    }

    fun load(ref: String): LoadedPhoto? {
        val candidate = findPhoto(ref) ?: return null

        val bytes = Files.readAllBytes(candidate)

        if (bytes.isEmpty()) {
            return null
        }

        val format = detectImageFormat(bytes) ?: return null

        return LoadedPhoto(
            bytes = bytes,
            contentType = format.contentType,
            isDefault = false,
        )
    }

    fun loadOrDefault(ref: String?): LoadedPhoto {
        val trimmed = ref?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "default" || trimmed == "default.jpeg") {
            return loadDefault()
        }

        val candidate = findPhoto(trimmed) ?: return loadDefault()

        val bytes = runCatching { Files.readAllBytes(candidate) }.getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: return loadDefault()

        val contentType = detectImageFormat(bytes)?.contentType
            ?: contentTypeFromFileName(trimmed)

        return LoadedPhoto(
            bytes = bytes,
            contentType = contentType,
            isDefault = false,
        )
    }

    fun loadDefault(): LoadedPhoto {
        val stream = PhotosStorage::class.java.classLoader.getResourceAsStream(defaultPhotoResource)
            ?: throw IllegalStateException("Imagem default não encontrada nos resources: '$defaultPhotoResource'.")
        val bytes = stream.use { it.readBytes() }
        val contentType = detectImageFormat(bytes)?.contentType ?: ContentType.Image.JPEG
        return LoadedPhoto(
            bytes = bytes,
            contentType = contentType,
            isDefault = true,
        )
    }

    fun delete(ref: String?): Boolean {
        val target = resolveSafePath(ref?.trim().orEmpty()) ?: return false
        return Files.deleteIfExists(target)
    }

    private fun findPhoto(ref: String): Path? =
        listOfNotNull(photosDir, legacyDir)
            .mapNotNull { resolveSafePath(ref, it) }
            .firstOrNull { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }

    private fun resolveSafePath(fileName: String, dir: Path = photosDir): Path? {
        if (!SAFE_FILENAME_REGEX.matches(fileName) || fileName.contains("..")) {
            return null
        }
        val base = dir.toAbsolutePath().normalize()
        val resolved = base.resolve(fileName).normalize()
        if (resolved.parent != base) {
            return null
        }
        return resolved
    }

    private fun contentTypeFromFileName(fileName: String): ContentType {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "png" -> ContentType.Image.PNG
            "webp" -> CONTENT_TYPE_WEBP
            else -> ContentType.Image.JPEG
        }
    }

    private fun detectImageFormat(bytes: ByteArray): ImageFormat? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return ImageFormat("jpeg", ContentType.Image.JPEG)
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return ImageFormat("png", ContentType.Image.PNG)
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return ImageFormat("webp", CONTENT_TYPE_WEBP)
        }
        return null
    }

    private data class ImageFormat(
        val extension: String,
        val contentType: ContentType,
    )

    companion object {
        const val DEFAULT_PHOTOS_DIR = "server/src/main/resources/photos/users"
        const val DEFAULT_PHOTO_RESOURCE = "photos/default/default.jpeg"
        const val DEFAULT_MAX_SIZE_BYTES = 5 * 1024 * 1024

        private val SAFE_FILENAME_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
        private val CONTENT_TYPE_WEBP = ContentType("image", "webp")

        /** Each database schema has its own folder, so test and demo photographs never mix. */
        fun fromConfig(config: Configuracao): PhotosStorage {
            val root = Path.of(config.fotosDir?.takeIf { it.isNotBlank() } ?: DEFAULT_PHOTOS_DIR)
            return PhotosStorage(
                photosDir = root.resolve(config.bd.schema),
                legacyDir = root,
            ).also { it.ensureDirectory() }
        }
    }
}
