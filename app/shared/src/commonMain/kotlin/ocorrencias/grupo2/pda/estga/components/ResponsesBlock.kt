package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.PhotoSource
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.api.ResponseDto
import ocorrencias.grupo2.pda.estga.common.RelativeTimeFormatter
import ocorrencias.grupo2.pda.estga.common.TimeFormatter
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario
import kotlin.time.Instant

data class ResponseItem(
    val id: Int,
    val authorName: String,
    val authorEntity: String?,
    val description: String,
    val createdAtMillis: Long,
    val photoRefs: List<String> = emptyList(),
)

fun ResponseDto.toResponseItem(): ResponseItem = ResponseItem(
    id = id,
    authorName = userName,
    authorEntity = entityName,
    description = description,
    createdAtMillis = Instant.parse(dateIso8601).toEpochMilliseconds(),
    photoRefs = photos,
)

class ResponsesBlockComponent(
    val responses: List<ResponseItem>,
    val nowMillis: Long,
    override val error: String? = null,
    val title: String = "Respostas (${responses.size})",
    val emptyText: String = "Ainda não existem respostas para esta ocorrência.",
    val attachedPhotosText: (Int) -> String = { count -> "📷 $count foto(s) anexada(s)" },
    private val timeFormatter: TimeFormatter = RelativeTimeFormatter.Default,
    val api: PhotoSource? = null,
    val photoContent: (@Composable (List<String>) -> Unit)? = null,
) : ValidatableComponent() {

    @Composable
    override fun Render(modifier: Modifier) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )
            }

            if (hasError) {
                MessageBannerComponent(
                    type = MessageType.ERROR,
                    text = error.orEmpty(),
                ).Render()
                return
            }

            if (responses.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cor_fundo_feed,
                    border = BorderStroke(1.dp, cor_borda_input.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = emptyText,
                        fontSize = 13.sp,
                        color = cor_texto_secundario,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                return
            }

            responses.forEach { response ->
                ResponseCard(response)
            }
        }
    }

    @Composable
    private fun ResponseCard(response: ResponseItem) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = response.authorName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cor_preto,
                        )
                        response.authorEntity?.let { entity ->
                            Text(
                                text = entity,
                                fontSize = 12.sp,
                                color = cor_primaria,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Text(
                        text = timeFormatter.format(response.createdAtMillis, nowMillis),
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = response.description,
                    fontSize = 14.sp,
                    color = cor_preto,
                    lineHeight = 20.sp,
                )

                if (response.photoRefs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    when {
                        photoContent != null -> photoContent.invoke(response.photoRefs)
                        api != null -> PhotoCarouselComponent(
                            refs = response.photoRefs,
                            api = api,
                        ).Render()
                        else -> Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cor_light_green,
                        ) {
                            Text(
                                text = attachedPhotosText(response.photoRefs.size),
                                fontSize = 12.sp,
                                color = cor_primaria,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ResponsesBlock(
    responses: List<ResponseItem>,
    nowMillis: Long,
    modifier: Modifier = Modifier,
    error: String? = null,
    title: String = "Respostas (${responses.size})",
    emptyText: String = "Ainda não existem respostas para esta ocorrência.",
    attachedPhotosText: (Int) -> String = { count -> "📷 $count foto(s) anexada(s)" },
    api: PhotosApi? = null,
    photoContent: (@Composable (List<String>) -> Unit)? = null,
) = ResponsesBlockComponent(
    responses = responses,
    nowMillis = nowMillis,
    error = error,
    title = title,
    emptyText = emptyText,
    attachedPhotosText = attachedPhotosText,
    api = api,
    photoContent = photoContent,
).Render(modifier)

private const val PREVIEW_NOW = 1_700_000_000_000L

@Preview
@Composable
private fun ResponsesBlockEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            ResponsesBlock(
                responses = emptyList(),
                nowMillis = PREVIEW_NOW,
            )
        }
    }
}

@Preview
@Composable
private fun ResponsesBlockNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            ResponsesBlock(
                responses = listOf(
                    ResponseItem(
                        id = 1,
                        authorName = "Técnico CM Aveiro 1",
                        authorEntity = "Câmara Municipal de Aveiro",
                        description = "Equipa no local a sinalizar o buraco e preparar reparação do piso.",
                        createdAtMillis = PREVIEW_NOW - 2 * 3_600_000L,
                        photoRefs = listOf("resp_1_a.jpg", "resp_1_b.jpg"),
                    ),
                    ResponseItem(
                        id = 2,
                        authorName = "Gestor CM Aveiro 1",
                        authorEntity = "Câmara Municipal de Aveiro",
                        description = "Intervenção agendada para hoje à tarde.",
                        createdAtMillis = PREVIEW_NOW - 5 * 60_000L,
                    ),
                ),
                nowMillis = PREVIEW_NOW,
            )
        }
    }
}

@Preview
@Composable
private fun ResponsesBlockErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            ResponsesBlock(
                responses = emptyList(),
                nowMillis = PREVIEW_NOW,
                error = "Não foi possível carregar as respostas.",
            )
        }
    }
}
