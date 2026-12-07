package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.PhotoSource
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

class PhotoCarouselComponent(
    val refs: List<String>,
    val api: PhotoSource,
    override val error: String? = null,
    val emptyText: String = "Nenhuma foto disponível.",
    val itemWidth: Dp = 180.dp,
    val itemHeight: Dp = 135.dp,
    internal val previewBytesByRef: Map<String, ByteArray>? = null,
    internal val previewErrorByRef: Map<String, String>? = null,
) : EmptyStateComponent() {

    override fun isEmpty(): Boolean = refs.isEmpty()

    @Composable
    override fun RenderEmpty() {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = cor_fundo_feed,
            border = BorderStroke(1.dp, if (hasError) cor_light_red else cor_borda_input),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = cor_texto_secundario,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = emptyText,
                    color = cor_texto_secundario,
                    fontSize = 13.sp,
                )
            }
        }
    }

    @Composable
    override fun RenderContent() {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(refs) { index, ref ->
                Box(modifier = Modifier.size(width = itemWidth, height = itemHeight)) {
                    RemoteImageComponent(
                        ref = ref,
                        api = api,
                        contentDescription = "Foto ${index + 1} de ${refs.size}",
                        previewBytes = previewBytesByRef?.get(ref),
                        previewError = previewErrorByRef?.get(ref),
                    ).Render(Modifier.size(width = itemWidth, height = itemHeight))

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.6f),
                    ) {
                        Text(
                            text = "${index + 1}/${refs.size}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoCarousel(
    refs: List<String>,
    api: PhotosApi,
    modifier: Modifier = Modifier,
    error: String? = null,
    emptyText: String = "Nenhuma foto disponível.",
    itemWidth: Dp = 180.dp,
    itemHeight: Dp = 135.dp,
) = PhotoCarouselComponent(
    refs = refs,
    api = api,
    error = error,
    emptyText = emptyText,
    itemWidth = itemWidth,
    itemHeight = itemHeight,
).Render(modifier)

private class PreviewCarouselPhotoSource : PhotoSource {
    override suspend fun getPhoto(ref: String): AppResult<ByteArray> =
        AppResult.Success(samplePreviewPngBytes)
}

@Preview
@Composable
private fun PhotoCarouselEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            PhotoCarouselComponent(
                refs = emptyList(),
                api = PreviewCarouselPhotoSource(),
            ).Render()
        }
    }
}

@Preview
@Composable
private fun PhotoCarouselNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            PhotoCarouselComponent(
                refs = listOf("foto_1.jpeg", "foto_2.jpeg"),
                api = PreviewCarouselPhotoSource(),
                previewBytesByRef = mapOf(
                    "foto_1.jpeg" to samplePreviewPngBytes,
                    "foto_2.jpeg" to samplePreviewPngBytes,
                ),
            ).Render()
        }
    }
}

@Preview
@Composable
private fun PhotoCarouselErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            PhotoCarouselComponent(
                refs = listOf("foto_erro.jpeg"),
                api = PreviewCarouselPhotoSource(),
                error = "Algumas fotos não puderam ser carregadas.",
                previewErrorByRef = mapOf("foto_erro.jpeg" to "Falha de ligação"),
            ).Render()
        }
    }
}
