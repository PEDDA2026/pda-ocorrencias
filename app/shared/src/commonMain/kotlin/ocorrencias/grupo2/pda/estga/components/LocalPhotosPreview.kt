package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

data class LocalPhoto(
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
    val fileName: String = "",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LocalPhoto) return false
        return bytes.contentEquals(other.bytes) &&
            mimeType == other.mimeType &&
            fileName == other.fileName
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + fileName.hashCode()
        return result
    }
}

class LocalPhotosPreviewComponent(
    val photos: List<LocalPhoto>,
    val onRemove: (Int) -> Unit,
    override val error: String? = null,
    val emptyText: String = "Nenhuma foto selecionada.",
    val invalidPhotoText: String = "Inválida",
) : EmptyStateComponent() {

    override fun isEmpty(): Boolean = photos.isEmpty()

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
            itemsIndexed(photos) { index, photo ->
                val bitmap = remember(photo.bytes) {
                    runCatching { photo.bytes.decodeToImageBitmap() }.getOrNull()
                }

                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = photo.fileName.ifBlank { "Foto ${index + 1}" },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEE2E2),
                            border = BorderStroke(1.dp, cor_light_red),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BrokenImage,
                                    contentDescription = "Foto inválida",
                                    tint = cor_light_red,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = invalidPhotoText,
                                    color = cor_light_red,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onRemove(index) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(22.dp)
                            .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remover foto",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LocalPhotosPreview(
    photos: List<LocalPhoto>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    emptyText: String = "Nenhuma foto selecionada.",
    invalidPhotoText: String = "Inválida",
) = LocalPhotosPreviewComponent(
    photos = photos,
    onRemove = onRemove,
    error = error,
    emptyText = emptyText,
    invalidPhotoText = invalidPhotoText,
).Render(modifier)

// PNG 1x1 válido (#059669) para pré-visualização sem dependências externas
internal val samplePreviewPngBytes = byteArrayOf(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
    0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
    0x08, 0x02, 0x00, 0x00, 0x00, 0x90.toByte(), 0x77, 0x53,
    0xDE.toByte(), 0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41,
    0x54, 0x78, 0x9C.toByte(), 0x63, 0x60, 0x9D.toByte(), 0x96.toByte(), 0x09,
    0x00, 0x01, 0xA8.toByte(), 0x01, 0x05, 0xC4.toByte(), 0x70, 0x51,
    0xDC.toByte(), 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E,
    0x44, 0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
)

@Preview
@Composable
private fun LocalPhotosPreviewEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            LocalPhotosPreview(
                photos = emptyList(),
                onRemove = {},
            )
        }
    }
}

@Preview
@Composable
private fun LocalPhotosPreviewNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            LocalPhotosPreview(
                photos = listOf(
                    LocalPhoto(bytes = samplePreviewPngBytes, fileName = "buraco_1.png"),
                    LocalPhoto(bytes = samplePreviewPngBytes, fileName = "buraco_2.png"),
                ),
                onRemove = {},
            )
        }
    }
}

@Preview
@Composable
private fun LocalPhotosPreviewErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            LocalPhotosPreview(
                photos = listOf(LocalPhoto(bytes = byteArrayOf(1, 2, 3), fileName = "corrompida.jpg")),
                error = "Não foi possível descodificar uma das fotos.",
                onRemove = {},
            )
        }
    }
}
