package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

enum class MessageType(
    val backgroundColor: Color,
    val contentColor: Color,
    val borderColor: Color,
    val icon: ImageVector,
) {
    ERROR(
        backgroundColor = Color(0xFFFEE2E2),
        contentColor = cor_light_red,
        borderColor = Color(0xFFFCA5A5),
        icon = Icons.Rounded.ErrorOutline,
    ),
    SUCCESS(
        backgroundColor = cor_light_green,
        contentColor = cor_primaria,
        borderColor = Color(0xFF6EE7B7),
        icon = Icons.Rounded.CheckCircleOutline,
    ),
}

class MessageBannerComponent(
    val type: MessageType,
    val text: String,
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        if (text.isBlank()) return

        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = type.backgroundColor,
            border = BorderStroke(1.dp, type.borderColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = type.icon,
                    contentDescription = null,
                    tint = type.contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = text,
                    color = type.contentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
fun MessageBanner(
    type: MessageType,
    text: String,
    modifier: Modifier = Modifier,
) = MessageBannerComponent(type = type, text = text).Render(modifier)

@Preview
@Composable
private fun MessageBannerEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            MessageBanner(
                type = MessageType.SUCCESS,
                text = "",
            )
        }
    }
}

@Preview
@Composable
private fun MessageBannerNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            MessageBanner(
                type = MessageType.SUCCESS,
                text = "Ocorrência registada com sucesso.",
            )
        }
    }
}

@Preview
@Composable
private fun MessageBannerErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            MessageBanner(
                type = MessageType.ERROR,
                text = "Não foi possível ligar ao servidor. Tente novamente.",
            )
        }
    }
}
