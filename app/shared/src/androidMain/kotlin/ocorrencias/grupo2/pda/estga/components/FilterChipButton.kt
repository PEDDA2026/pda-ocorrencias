package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

class FilterChipButtonComponent(
    val label: String,
    val onClick: () -> Unit,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val isError: Boolean = false,
    val emptyLabel: String = "—",
    val contentDescription: String = "Abrir filtro ${label.ifBlank { emptyLabel }}",
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        val displayLabel = label.ifBlank { emptyLabel }
        val borderColor = when {
            isError -> cor_light_red
            selected -> cor_primaria
            else -> cor_borda_input
        }
        val containerColor = when {
            isError -> Color(0xFFFEE2E2)
            selected -> cor_light_green
            else -> Color.White
        }
        val contentColor = when {
            isError -> cor_light_red
            selected -> cor_primaria
            else -> cor_preto
        }

        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(36.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, borderColor),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = containerColor,
                contentColor = contentColor,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        ) {
            Text(
                text = displayLabel,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun FilterChipButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    isError: Boolean = false,
    emptyLabel: String = "—",
    contentDescription: String = "Abrir filtro ${label.ifBlank { emptyLabel }}",
) = FilterChipButtonComponent(
    label = label,
    onClick = onClick,
    selected = selected,
    enabled = enabled,
    isError = isError,
    emptyLabel = emptyLabel,
    contentDescription = contentDescription,
).Render(modifier)

@Preview
@Composable
private fun FilterChipButtonEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            FilterChipButton(
                label = "",
                onClick = {},
            )
        }
    }
}

@Preview
@Composable
private fun FilterChipButtonNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipButton(
                    label = "Localização",
                    onClick = {},
                )
                FilterChipButton(
                    label = "Categorias",
                    selected = true,
                    onClick = {},
                )
            }
        }
    }
}

@Preview
@Composable
private fun FilterChipButtonErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            FilterChipButton(
                label = "Raio",
                isError = true,
                onClick = {},
            )
        }
    }
}
