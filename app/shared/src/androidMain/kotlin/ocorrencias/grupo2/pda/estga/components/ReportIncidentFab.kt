package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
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
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_grey
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_secondaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

class ReportIncidentFabComponent(
    val onClick: () -> Unit,
    val label: String = "Reportar",
    val emptyLabel: String = "—",
    val enabled: Boolean = true,
    val contentDescription: String = label.ifBlank { emptyLabel },
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        val displayLabel = label.ifBlank { emptyLabel }
        val borderColor = if (enabled) cor_primaria else cor_grey
        val iconColor = if (enabled) cor_secondaria else cor_texto_secundario
        val textColor = if (enabled) cor_preto else cor_texto_secundario

        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, borderColor),
            shadowElevation = if (enabled) 4.dp else 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = contentDescription,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayLabel,
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun ReportIncidentFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Reportar",
    emptyLabel: String = "—",
    enabled: Boolean = true,
    contentDescription: String = label.ifBlank { emptyLabel },
) = ReportIncidentFabComponent(
    onClick = onClick,
    label = label,
    emptyLabel = emptyLabel,
    enabled = enabled,
    contentDescription = contentDescription,
).Render(modifier)

@Preview
@Composable
private fun ReportIncidentFabEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            ReportIncidentFab(
                label = "",
                onClick = {},
            )
        }
    }
}

@Preview
@Composable
private fun ReportIncidentFabNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            ReportIncidentFab(onClick = {})
        }
    }
}

@Preview
@Composable
private fun ReportIncidentFabDisabledPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            ReportIncidentFab(
                enabled = false,
                onClick = {},
            )
        }
    }
}
