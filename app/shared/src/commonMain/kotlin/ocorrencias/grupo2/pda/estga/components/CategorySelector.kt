package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.incidents.Category
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

class CategorySelectorComponent(
    val categories: List<Category>,
    val selectedIds: Set<Int>,
    val onToggle: (Int) -> Unit,
    override val error: String? = null,
    val emptyText: String = "Nenhuma categoria disponível.",
) : EmptyStateComponent() {

    override fun isEmpty(): Boolean = categories.isEmpty()

    @Composable
    override fun RenderEmpty() {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, if (hasError) cor_light_red else cor_borda_input),
        ) {
            Text(
                text = emptyText,
                color = cor_texto_secundario,
                fontSize = 13.sp,
                modifier = Modifier.padding(14.dp),
            )
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun RenderContent() {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                val selected = category.id in selectedIds
                FilterChip(
                    selected = selected,
                    onClick = { onToggle(category.id) },
                    label = {
                        Text(
                            text = category.category,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White,
                        labelColor = cor_preto,
                        selectedContainerColor = cor_light_green,
                        selectedLabelColor = cor_primaria,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = if (hasError) cor_light_red else cor_borda_input,
                        selectedBorderColor = cor_primaria,
                    ),
                )
            }
        }
    }
}

@Composable
fun CategorySelector(
    categories: List<Category>,
    selectedIds: Set<Int>,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    emptyText: String = "Nenhuma categoria disponível.",
) = CategorySelectorComponent(
    categories = categories,
    selectedIds = selectedIds,
    onToggle = onToggle,
    error = error,
    emptyText = emptyText,
).Render(modifier)

private val previewCategories = listOf(
    Category(id = 1, category = "🕳️ Buraco na via pública", validationRadius = 1000.0),
    Category(id = 2, category = "💧 Rotura de Conduta", validationRadius = 1000.0),
    Category(id = 3, category = "🌳 Queda de Árvore", validationRadius = 2000.0),
    Category(id = 4, category = "🚧 Estrada Cortada", validationRadius = 1000.0),
)

@Preview
@Composable
private fun CategorySelectorEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            CategorySelector(
                categories = emptyList(),
                selectedIds = emptySet(),
                onToggle = {},
            )
        }
    }
}

@Preview
@Composable
private fun CategorySelectorNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            CategorySelector(
                categories = previewCategories,
                selectedIds = setOf(1, 3),
                onToggle = {},
            )
        }
    }
}

@Preview
@Composable
private fun CategorySelectorErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            CategorySelector(
                categories = previewCategories,
                selectedIds = emptySet(),
                error = "Selecione pelo menos uma categoria.",
                onToggle = {},
            )
        }
    }
}
