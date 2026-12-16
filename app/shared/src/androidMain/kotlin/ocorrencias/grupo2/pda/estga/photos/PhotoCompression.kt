package ocorrencias.grupo2.pda.estga.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import java.io.ByteArrayOutputStream
import java.io.IOException

const val MAX_PHOTOS = 6
const val DEFAULT_MAX_SIDE_PX = 1600
const val DEFAULT_JPEG_QUALITY = 80
const val TARGET_MAX_SIZE_BYTES = 1 * 1024 * 1024
const val JPEG_MIME_TYPE = "image/jpeg"

internal data class TrimResult<T>(
    val kept: List<T>,
    val discardedCount: Int,
)

/**
 * Returns the remaining number of photo slots given [currentCount] already selected photos.
 */
fun remainingPhotoSlots(currentCount: Int, maxPhotos: Int = MAX_PHOTOS): Int =
    (maxPhotos - currentCount.coerceAtLeast(0)).coerceAtLeast(0)

/**
 * Trims [items] to at most [remaining] elements and reports how many extras were discarded.
 * Needed because devices without the system Photo Picker fall back to `ACTION_OPEN_DOCUMENT`
 * and ignore `PickMultipleVisualMedia(maxItems)`.
 */
internal fun <T> trimToRemaining(items: List<T>, remaining: Int): TrimResult<T> {
    val limit = remaining.coerceAtLeast(0)
    if (items.size <= limit) return TrimResult(kept = items, discardedCount = 0)
    return TrimResult(
        kept = items.take(limit),
        discardedCount = items.size - limit,
    )
}

/**
 * Power-of-two `BitmapFactory.Options.inSampleSize` so large photos (e.g. 48 MP) are
 * subsampled during decoding before allocating the full bitmap in memory.
 */
internal fun calculateInSampleSize(width: Int, height: Int, maxSidePx: Int): Int {
    if (width <= 0 || height <= 0 || maxSidePx <= 0) return 1
    var inSampleSize = 1
    val halfLongest = maxOf(width, height) / 2
    while (halfLongest / inSampleSize >= maxSidePx) {
        inSampleSize *= 2
    }
    return inSampleSize
}

/**
 * Uniform scale factor so the longest side is at most [maxSidePx] without upscaling.
 */
internal fun calculateScaleFactor(width: Int, height: Int, maxSidePx: Int): Float {
    if (width <= 0 || height <= 0 || maxSidePx <= 0) return 1f
    val longest = maxOf(width, height)
    return if (longest <= maxSidePx) 1f else maxSidePx.toFloat() / longest.toFloat()
}

/**
 * Quality steps used to stay within [TARGET_MAX_SIZE_BYTES] while starting at [initialQuality].
 */
internal fun qualitySteps(initialQuality: Int): List<Int> {
    val clamped = initialQuality.coerceIn(1, 100)
    return listOf(clamped, 70, 60, 50, 40)
        .filter { it <= clamped }
        .distinct()
}

internal fun normalizeJpegFileName(displayName: String?, fallbackTimestampMs: Long): String {
    val base = displayName
        ?.trim()
        ?.substringBeforeLast('.')
        ?.takeIf { it.isNotBlank() }
        ?: "photo_$fallbackTimestampMs"
    return "$base.jpg"
}

/**
 * Decodes [uri] off the main thread using `inSampleSize` (avoiding OOM on high-MP photos),
 * applies its EXIF orientation, resizes the longest side to at most [maxSidePx], and re-encodes
 * as JPEG (stripping EXIF/GPS metadata automatically) targeting <= [maxSizeBytes].
 */
suspend fun compressPhoto(
    context: Context,
    uri: Uri,
    maxSidePx: Int = DEFAULT_MAX_SIDE_PX,
    jpegQuality: Int = DEFAULT_JPEG_QUALITY,
    maxSizeBytes: Int = TARGET_MAX_SIZE_BYTES,
): LocalPhoto = withContext(Dispatchers.IO) {
    require(maxSidePx > 0) { "maxSidePx must be positive." }
    require(jpegQuality in 1..100) { "jpegQuality must be in 1..100." }
    require(maxSizeBytes > 0) { "maxSizeBytes must be positive." }

    val orientation = readExifOrientation(context, uri)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = context.contentResolver.openInputStream(uri)
        ?: throw IOException("Não foi possível abrir a fotografia selecionada.")
    boundsStream.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IOException("O ficheiro selecionado não é uma imagem válida.")
    }

    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }

    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOptions)
    } ?: throw IOException("Não foi possível descodificar a fotografia selecionada.")

    var transformed: Bitmap? = null
    var opaque: Bitmap? = null
    try {
        val scale = calculateScaleFactor(decoded.width, decoded.height, maxSidePx)
        val matrix = buildTransformMatrix(orientation, scale)
        transformed = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        } else {
            decoded
        }

        val finalBitmap = if (transformed.hasAlpha()) {
            createBitmap(transformed.width, transformed.height).also { canvasBitmap ->
                opaque = canvasBitmap
                Canvas(canvasBitmap).apply {
                    drawColor(Color.WHITE)
                    drawBitmap(transformed, 0f, 0f, null)
                }
            }
        } else {
            transformed
        }

        val jpegBytes = encodeJpegWithinLimit(finalBitmap, jpegQuality, maxSizeBytes)
        val fileName = normalizeJpegFileName(
            displayName = resolveDisplayName(context, uri),
            fallbackTimestampMs = System.currentTimeMillis(),
        )
        LocalPhoto(
            bytes = jpegBytes,
            mimeType = JPEG_MIME_TYPE,
            fileName = fileName,
        )
    } finally {
        opaque?.takeIf { !it.isRecycled }?.recycle()
        if (transformed != null && transformed !== decoded && !transformed.isRecycled) {
            transformed.recycle()
        }
        if (!decoded.isRecycled) {
            decoded.recycle()
        }
    }
}

private fun readExifOrientation(context: Context, uri: Uri): Int =
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

private fun buildTransformMatrix(orientation: Int, scale: Float): Matrix = Matrix().apply {
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            postRotate(90f)
            postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            postRotate(270f)
            postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
    }
    if (scale < 1f) {
        postScale(scale, scale)
    }
}

private fun encodeJpegWithinLimit(bitmap: Bitmap, initialQuality: Int, maxSizeBytes: Int): ByteArray {
    var smallest: ByteArray? = null
    for (quality in qualitySteps(initialQuality)) {
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
            throw IOException("Não foi possível comprimir a fotografia em JPEG.")
        }
        val bytes = out.toByteArray()
        if (bytes.size <= maxSizeBytes) {
            return bytes
        }
        if (smallest == null || bytes.size < smallest.size) {
            smallest = bytes
        }
    }
    return smallest ?: throw IOException("Não foi possível comprimir a fotografia.")
}

private fun resolveDisplayName(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
