package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.PhotoSource
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

sealed interface RemoteImageLoadState {
    data object Empty : RemoteImageLoadState
    data object Loading : RemoteImageLoadState
    data class Loaded(val bitmap: ImageBitmap) : RemoteImageLoadState
    data class Error(val message: String) : RemoteImageLoadState
}

class RemoteImageComponent(
    val ref: String,
    val api: PhotoSource,
    val contentDescription: String? = null,
    val contentScale: ContentScale = ContentScale.Crop,
    val emptyText: String = "Sem imagem",
    val decodeErrorText: String = "Não foi possível abrir a imagem.",
    val fallbackDrawable: DrawableResource? = null,
    val fallbackBackgroundColor: Color = Color(0xFFF4F5F2),
    internal val previewBytes: ByteArray? = null,
    internal val previewError: String? = null,
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        val useFallbackDirectly = fallbackDrawable != null &&
            previewBytes == null &&
            previewError == null &&
            ref.trim().equals(PhotosApi.DEFAULT_REF, ignoreCase = true)

        val initialState = remember(ref, previewBytes, previewError, useFallbackDirectly) {
            when {
                previewError != null -> RemoteImageLoadState.Error(previewError)
                previewBytes != null -> decodeBytes(previewBytes)
                useFallbackDirectly || ref.isBlank() -> RemoteImageLoadState.Empty
                else -> RemoteImageLoadState.Loading
            }
        }

        var loadState by remember(ref, api, previewBytes, previewError, useFallbackDirectly) {
            mutableStateOf(initialState)
        }

        if (previewBytes == null && previewError == null && !useFallbackDirectly && ref.isNotBlank()) {
            LaunchedEffect(ref, api) {
                loadState = RemoteImageLoadState.Loading
                loadState = when (val result = api.getPhoto(ref)) {
                    is AppResult.Success -> decodeBytes(result.data)
                    is AppResult.Error -> RemoteImageLoadState.Error(result.message)
                }
            }
        }

        Box(
            modifier = modifier.clip(RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when (val current = loadState) {
                RemoteImageLoadState.Empty -> if (fallbackDrawable != null) {
                    FallbackPlaceholder(fallbackDrawable)
                } else {
                    EmptyPlaceholder(emptyText)
                }

                RemoteImageLoadState.Loading -> Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(12.dp),
                    color = cor_fundo_feed,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = cor_primaria,
                            strokeWidth = 2.5.dp,
                        )
                    }
                }

                is RemoteImageLoadState.Loaded -> Image(
                    bitmap = current.bitmap,
                    contentDescription = contentDescription ?: "Foto da ocorrência",
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )

                is RemoteImageLoadState.Error -> if (fallbackDrawable != null) {
                    FallbackPlaceholder(fallbackDrawable)
                } else {
                    ErrorPlaceholder(current.message)
                }
            }
        }
    }

    @Composable
    private fun FallbackPlaceholder(drawable: DrawableResource) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(12.dp),
            color = fallbackBackgroundColor,
        ) {
            Image(
                painter = painterResource(drawable),
                contentDescription = contentDescription ?: "Imagem predefinida da ocorrência",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    private fun decodeBytes(bytes: ByteArray): RemoteImageLoadState =
        runCatching { bytes.decodeToImageBitmap() }
            .fold(
                onSuccess = { RemoteImageLoadState.Loaded(it) },
                onFailure = { RemoteImageLoadState.Error(decodeErrorText) },
            )

    @Composable
    private fun EmptyPlaceholder(message: String) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(12.dp),
            color = cor_fundo_feed,
            border = BorderStroke(1.dp, cor_borda_input.copy(alpha = 0.5f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    tint = cor_texto_secundario,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = message,
                    color = cor_texto_secundario,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }

    @Composable
    private fun ErrorPlaceholder(message: String) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFFEE2E2),
            border = BorderStroke(1.dp, cor_light_red),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = "Erro ao carregar imagem",
                    tint = cor_light_red,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = message,
                    color = cor_light_red,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun RemoteImage(
    ref: String,
    api: PhotosApi,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    emptyText: String = "Sem imagem",
    decodeErrorText: String = "Não foi possível abrir a imagem.",
    fallbackDrawable: DrawableResource? = null,
) = RemoteImageComponent(
    ref = ref,
    api = api,
    contentDescription = contentDescription,
    contentScale = contentScale,
    emptyText = emptyText,
    decodeErrorText = decodeErrorText,
    fallbackDrawable = fallbackDrawable,
).Render(modifier)

private class PreviewPhotoSource : PhotoSource {
    override suspend fun getPhoto(ref: String): AppResult<ByteArray> =
        AppResult.Success(samplePreviewPngBytes)
}

@Preview
@Composable
private fun RemoteImageEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            RemoteImageComponent(
                ref = "",
                api = PreviewPhotoSource(),
            ).Render(Modifier.size(160.dp))
        }
    }
}

@Preview
@Composable
private fun RemoteImageNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            RemoteImageComponent(
                ref = "foto_1.jpeg",
                api = PreviewPhotoSource(),
                previewBytes = samplePreviewPngBytes,
            ).Render(Modifier.size(160.dp))
        }
    }
}

@Preview
@Composable
private fun RemoteImageErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            RemoteImageComponent(
                ref = "foto_erro.jpeg",
                api = PreviewPhotoSource(),
                previewError = "Não foi possível carregar a imagem.",
            ).Render(Modifier.size(160.dp))
        }
    }
}
