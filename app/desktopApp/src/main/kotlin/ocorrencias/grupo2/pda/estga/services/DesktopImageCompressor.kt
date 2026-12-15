package ocorrencias.grupo2.pda.estga.services

import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.max
import kotlin.math.roundToInt

enum class SupportedImageFormat(val extension: String) {
    JPEG("jpg"),
    PNG("png"),
    WEBP("webp"),
}

/**
 * Validação e compressão de imagens no Desktop via `ImageIO`:
 * redimensiona mantendo a proporção para o lado maior <= [maxDimensionPx] (1600 px)
 * e codifica em JPEG (~80 %) respeitando o limite do servidor ([maxSizeBytes]).
 */
class DesktopImageCompressor(
    val maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
    val jpegQuality: Float = DEFAULT_JPEG_QUALITY,
    val maxSizeBytes: Int = DEFAULT_MAX_SIZE_BYTES,
) {
    init {
        require(maxDimensionPx > 0) { "maxDimensionPx tem de ser positivo." }
        require(jpegQuality in 0.1f..1.0f) { "jpegQuality tem de estar entre 0.1 e 1.0." }
        require(maxSizeBytes > 0) { "maxSizeBytes tem de ser positivo." }
    }

    fun hasSupportedExtension(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in ALLOWED_EXTENSIONS
    }

    fun detectFormat(bytes: ByteArray): SupportedImageFormat? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return SupportedImageFormat.JPEG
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
            return SupportedImageFormat.PNG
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
            return SupportedImageFormat.WEBP
        }
        return null
    }

    fun compress(bytes: ByteArray): ByteArray? {
        if (bytes.isEmpty()) return null
        val format = detectFormat(bytes) ?: return null

        val sourceImage = runCatching {
            ImageIO.read(ByteArrayInputStream(bytes))
        }.getOrNull()

        if (sourceImage == null) {
            // O ImageIO padrão da JVM pode não ter codec WebP instalado; o servidor aceita WebP <= 5 MB.
            return if (format == SupportedImageFormat.WEBP && bytes.size <= maxSizeBytes) {
                bytes.copyOf()
            } else {
                null
            }
        }

        val (targetWidth, targetHeight) = calculateTargetDimensions(
            width = sourceImage.width,
            height = sourceImage.height,
            maxSide = maxDimensionPx,
        )

        val rgbImage = renderToRgb(sourceImage, targetWidth, targetHeight)
        return encodeJpegWithinLimit(rgbImage)
    }

    fun compressToLocalPhoto(bytes: ByteArray, originalFileName: String): LocalPhoto? {
        val compressed = compress(bytes) ?: return null
        val outputFormat = detectFormat(compressed) ?: return null
        val baseName = originalFileName.substringBeforeLast('.').ifBlank { "photo" }
        return LocalPhoto(
            bytes = compressed,
            fileName = "$baseName.${outputFormat.extension}",
        )
    }

    internal fun calculateTargetDimensions(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= maxSide) return width to height

        val scale = maxSide.toDouble() / longest.toDouble()
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        return targetWidth to targetHeight
    }

    private fun renderToRgb(source: BufferedImage, targetWidth: Int, targetHeight: Int): BufferedImage {
        val output = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB)
        val graphics = output.createGraphics()
        try {
            graphics.color = Color.WHITE
            graphics.fillRect(0, 0, targetWidth, targetHeight)
            graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC,
            )
            graphics.setRenderingHint(
                RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY,
            )
            graphics.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON,
            )
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null)
        } finally {
            graphics.dispose()
        }
        return output
    }

    private fun encodeJpegWithinLimit(image: BufferedImage): ByteArray? {
        val qualitySteps = listOf(jpegQuality, 0.70f, 0.60f, 0.50f, 0.40f)
            .filter { it <= jpegQuality }
            .distinct()

        for (quality in qualitySteps) {
            val encoded = encodeJpeg(image, quality) ?: return null
            if (encoded.size <= maxSizeBytes) {
                return encoded
            }
        }
        return null
    }

    private fun encodeJpeg(image: BufferedImage, quality: Float): ByteArray? {
        val writers = ImageIO.getImageWritersByFormatName("jpg")
        if (!writers.hasNext()) return null
        val writer = writers.next()
        val output = ByteArrayOutputStream()
        return try {
            ImageIO.createImageOutputStream(output).use { ios ->
                writer.output = ios
                val params = writer.defaultWriteParam.apply {
                    if (canWriteCompressed()) {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = quality
                    }
                }
                writer.write(null, IIOImage(image, null, null), params)
            }
            output.toByteArray()
        } catch (_: Exception) {
            null
        } finally {
            writer.dispose()
        }
    }

    companion object {
        const val DEFAULT_MAX_DIMENSION_PX = 1600
        const val DEFAULT_JPEG_QUALITY = 0.80f
        const val DEFAULT_MAX_SIZE_BYTES = 5 * 1024 * 1024

        private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

        val Default = DesktopImageCompressor()
    }
}
