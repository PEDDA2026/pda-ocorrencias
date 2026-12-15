package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

class SelectorComponent<T>(
    val items: List<T>,
    val selected: T?,
    val label: (T) -> String,
    val onSelect: (T) -> Unit,
    val title: String? = null,
    val placeholder: String = "Selecionar...",
    val emptyText: String = "Sem opções disponíveis.",
    override val error: String? = null,
    val enabled: Boolean = true,
) : ValidatableComponent() {

    @Composable
    override fun Render(modifier: Modifier) {
        var expanded by remember { mutableStateOf(false) }
        val isInteractive = enabled && items.isNotEmpty()
        val displayText = when {
            selected != null -> label(selected)
            items.isEmpty() -> emptyText
            else -> placeholder
        }
        val borderColor = when {
            hasError -> cor_light_red
            expanded -> cor_primaria
            else -> cor_borda_input
        }

        Column(modifier = modifier.fillMaxWidth()) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasError) cor_light_red else cor_preto,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = isInteractive) { expanded = !expanded },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isInteractive) Color.White else cor_fundo_feed,
                    border = BorderStroke(if (expanded || hasError) 1.5.dp else 1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = displayText,
                            fontSize = 14.sp,
                            color = if (selected != null && isInteractive) cor_preto else cor_texto_secundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (expanded) "Fechar opções" else "Abrir opções",
                            tint = if (isInteractive) cor_preto else cor_texto_secundario,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    items.forEach { item ->
                        val isSelected = item == selected
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label(item),
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) cor_primaria else cor_preto,
                                )
                            },
                            onClick = {
                                expanded = false
                                onSelect(item)
                            },
                        )
                    }
                }
            }

            RenderError()
        }
    }
}

@Composable
fun <T> Selector(
    items: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    placeholder: String = "Selecionar...",
    emptyText: String = "Sem opções disponíveis.",
    error: String? = null,
    enabled: Boolean = true,
) = SelectorComponent(
    items = items,
    selected = selected,
    label = label,
    onSelect = onSelect,
    title = title,
    placeholder = placeholder,
    emptyText = emptyText,
    error = error,
    enabled = enabled,
).Render(modifier)

@Preview
@Composable
private fun SelectorEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            Selector(
                items = emptyList<String>(),
                selected = null,
                label = { it },
                onSelect = {},
                title = "Estado",
            )
        }
    }
}

@Preview
@Composable
private fun SelectorNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            Selector(
                items = listOf("REPORTADA", "EM ANÁLISE", "TÉCNICO ATRIBUÍDO", "FECHADA"),
                selected = "EM ANÁLISE",
                label = { it },
                onSelect = {},
                title = "Estado",
            )
        }
    }
}

@Preview
@Composable
private fun SelectorErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            Selector(
                items = listOf("Aveiro", "Águeda", "Ílhavo"),
                selected = null,
                label = { it },
                onSelect = {},
                title = "Concelho",
                error = "Selecione um concelho.",
            )
        }
    }
}
