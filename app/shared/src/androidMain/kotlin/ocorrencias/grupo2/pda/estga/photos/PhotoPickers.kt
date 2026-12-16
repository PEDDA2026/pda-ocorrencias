package ocorrencias.grupo2.pda.estga.photos

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.components.LocalPhoto
import ocorrencias.grupo2.pda.estga.components.LocalPhotosPreview
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import java.io.File
import java.io.IOException

private const val TAG = "PhotoPickers"
private const val CAMERA_CACHE_SUBDIR = "photos"
private const val FILE_PROVIDER_SUFFIX = ".fileprovider"

/**
 * Returns a launcher lambda that opens the system camera via [ActivityResultContracts.TakePicture]
 * using a temporary [FileProvider] URI persisted with [rememberSaveable] (survives rotation and
 * process death while the camera app is open), compresses the photo on [Dispatchers.IO], and
 * delivers the resulting [LocalPhoto] to [onPhotoTaken].
 */
@Composable
fun rememberTakePhoto(
    onPhotoTaken: (LocalPhoto) -> Unit,
    onError: (String) -> Unit = {},
    onProcessingChange: (Boolean) -> Unit = {},
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPhotoTaken by rememberUpdatedState(onPhotoTaken)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnProcessingChange by rememberUpdatedState(onProcessingChange)

    var pendingPhotoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = remember { ActivityResultContracts.TakePicture() },
    ) { success ->
        val uriString = pendingPhotoUriString
        val filePath = pendingPhotoPath
        pendingPhotoUriString = null
        pendingPhotoPath = null

        if (!success) {
            if (filePath != null) {
                scope.launch(Dispatchers.IO) { deleteQuietly(filePath) }
            }
            return@rememberLauncherForActivityResult
        }

        if (uriString == null) {
            currentOnError("Não foi possível recuperar a fotografia tirada.")
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            currentOnProcessingChange(true)
            try {
                val compressed = compressPhoto(context, uriString.toUri())
                withContext(Dispatchers.IO) { deleteQuietly(filePath) }
                currentOnPhotoTaken(compressed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process captured photo (uri=$uriString)", e)
                withContext(Dispatchers.IO) { deleteQuietly(filePath) }
                currentOnError("Não foi possível processar a fotografia tirada.")
            } finally {
                currentOnProcessingChange(false)
            }
        }
    }

    return remember(context, cameraLauncher) {
        {
            var createdFile: File? = null
            try {
                val tempFile = createTemporaryCameraFile(context)
                createdFile = tempFile
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}$FILE_PROVIDER_SUFFIX",
                    tempFile,
                )
                pendingPhotoUriString = uri.toString()
                pendingPhotoPath = tempFile.absolutePath
                cameraLauncher.launch(uri)
            } catch (_: ActivityNotFoundException) {
                pendingPhotoUriString = null
                pendingPhotoPath = null
                createdFile?.delete()
                currentOnError("Este dispositivo não tem uma aplicação de câmara disponível.")
            } catch (_: IOException) {
                pendingPhotoUriString = null
                pendingPhotoPath = null
                createdFile?.delete()
                currentOnError("Não foi possível preparar o ficheiro temporário para a fotografia.")
            } catch (_: SecurityException) {
                pendingPhotoUriString = null
                pendingPhotoPath = null
                createdFile?.delete()
                currentOnError("Não foi possível abrir a câmara por falta de permissão.")
            }
        }
    }
}

/**
 * Returns a launcher lambda that opens the photo gallery adapted to [remaining] available slots:
 * - `>= 2` → [ActivityResultContracts.PickMultipleVisualMedia] with `maxItems = remaining`
 * - `1` → [ActivityResultContracts.PickVisualMedia] (`PickMultipleVisualMedia` throws for `maxItems <= 1`)
 * - `<= 0` → safe no-op (buttons should also be disabled)
 *
 * Returned URIs are always trimmed to [remaining] with a warning via [onWarning] in case the
 * device fell back to `ACTION_OPEN_DOCUMENT` and ignored `maxItems`.
 */
@Composable
fun rememberPickPhotos(
    remaining: Int,
    onPhotosPicked: (List<LocalPhoto>) -> Unit,
    onWarning: (String) -> Unit = {},
    onError: (String) -> Unit = {},
    onProcessingChange: (Boolean) -> Unit = {},
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clampedRemaining = remaining.coerceIn(0, MAX_PHOTOS)
    val currentRemaining by rememberUpdatedState(clampedRemaining)
    val currentOnPhotosPicked by rememberUpdatedState(onPhotosPicked)
    val currentOnWarning by rememberUpdatedState(onWarning)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnProcessingChange by rememberUpdatedState(onProcessingChange)

    val handleUris: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            val slots = currentRemaining
            val trim = trimToRemaining(uris, slots)
            if (trim.discardedCount > 0) {
                currentOnWarning(formatTrimmedPhotosWarning(slots, trim.discardedCount))
            }
            if (trim.kept.isNotEmpty()) {
                scope.launch {
                    currentOnProcessingChange(true)
                    try {
                        val compressed = mutableListOf<LocalPhoto>()
                        var failedCount = 0
                        for (uri in trim.kept) {
                            try {
                                compressed += compressPhoto(context, uri)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to process picked photo (uri=$uri)", e)
                                failedCount++
                            }
                        }
                        if (compressed.isNotEmpty()) {
                            currentOnPhotosPicked(compressed)
                        }
                        if (failedCount > 0) {
                            currentOnError(
                                if (failedCount == 1) {
                                    "Não foi possível processar 1 fotografia selecionada."
                                } else {
                                    "Não foi possível processar $failedCount fotografias selecionadas."
                                },
                            )
                        }
                    } finally {
                        currentOnProcessingChange(false)
                    }
                }
            }
        }
    }

    val singleLauncher = rememberLauncherForActivityResult(
        contract = remember { ActivityResultContracts.PickVisualMedia() },
    ) { uri ->
        if (uri != null) {
            handleUris(listOf(uri))
        }
    }

    val multiMaxItems = clampedRemaining.coerceAtLeast(2)
    val multiLauncher = rememberLauncherForActivityResult(
        contract = remember(multiMaxItems) {
            ActivityResultContracts.PickMultipleVisualMedia(maxItems = multiMaxItems)
        },
    ) { uris ->
        handleUris(uris)
    }

    return remember(singleLauncher, multiLauncher) {
        {
            val slots = currentRemaining
            if (slots > 0) {
                val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                try {
                    if (slots == 1) {
                        singleLauncher.launch(request)
                    } else {
                        multiLauncher.launch(request)
                    }
                } catch (_: ActivityNotFoundException) {
                    currentOnError("Não foi possível abrir o seletor de fotografias.")
                }
            }
        }
    }
}

/**
 * Reusable Android photo-picking section combining [rememberTakePhoto], [rememberPickPhotos],
 * remaining-slot enforcement, processing indicator, feedback messages, and [LocalPhotosPreview].
 */
@Composable
fun PhotoPickerSection(
    photos: List<LocalPhoto>,
    onPhotoAdded: (LocalPhoto) -> Unit,
    onPhotosAdded: (List<LocalPhoto>) -> Unit,
    onRemovePhoto: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxPhotos: Int = MAX_PHOTOS,
) {
    val remaining = remainingPhotoSlots(photos.size, maxPhotos)
    var feedbackMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isFeedbackError by rememberSaveable { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }

    val takePhoto = rememberTakePhoto(
        onPhotoTaken = { photo ->
            feedbackMessage = null
            onPhotoAdded(photo)
        },
        onError = { message ->
            isFeedbackError = true
            feedbackMessage = message
        },
        onProcessingChange = { isProcessing = it },
    )

    val pickPhotos = rememberPickPhotos(
        remaining = remaining,
        onPhotosPicked = onPhotosAdded,
        onWarning = { warning ->
            isFeedbackError = false
            feedbackMessage = warning
        },
        onError = { message ->
            isFeedbackError = true
            feedbackMessage = message
        },
        onProcessingChange = { isProcessing = it },
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Fotos (${photos.size}/$maxPhotos)",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
            if (isProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = cor_primaria,
                )
            }
        }

        val canAddMore = remaining > 0 && !isProcessing

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    feedbackMessage = null
                    takePhoto()
                },
                enabled = canAddMore,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, cor_borda_input),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_preto),
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Câmara")
            }

            OutlinedButton(
                onClick = {
                    feedbackMessage = null
                    pickPhotos()
                },
                enabled = canAddMore,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, cor_borda_input),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_preto),
            ) {
                Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Galeria")
            }
        }

        feedbackMessage?.let { message ->
            Text(
                text = message,
                color = if (isFeedbackError) MaterialTheme.colorScheme.error else cor_primaria,
                fontSize = 13.sp,
            )
        }

        LocalPhotosPreview(
            photos = photos,
            onRemove = { index ->
                feedbackMessage = null
                onRemovePhoto(index)
            },
        )
    }
}

internal fun formatTrimmedPhotosWarning(remaining: Int, discardedCount: Int): String {
    if (remaining <= 0) {
        return "Limite máximo de $MAX_PHOTOS fotos atingido."
    }
    val allowedLabel = if (remaining == 1) "1 foto" else "$remaining fotos"
    val ignoredLabel = if (discardedCount == 1) "1 foto extra foi ignorada" else "$discardedCount fotos extras foram ignoradas"
    return "Só podes adicionar mais $allowedLabel ($ignoredLabel)."
}

private fun createTemporaryCameraFile(context: Context): File {
    val photosDir = File(context.cacheDir, CAMERA_CACHE_SUBDIR)
    if (!photosDir.exists() && !photosDir.mkdirs()) {
        throw IOException("Não foi possível criar a pasta de cache para fotografias.")
    }
    return File.createTempFile("camera_", ".jpg", photosDir)
}

private fun deleteQuietly(path: String?) {
    if (path != null) {
        runCatching { File(path).delete() }
    }
}
