package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedState
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

private val AVAILABLE_RADII_KM = listOf(1, 5, 10, 25, 50)

@Composable
fun FeedSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = "Pesquisar Ocorrência",
                color = cor_texto_secundario,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = cor_primaria,
            unfocusedBorderColor = cor_borda_input,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FeedFilterBar(
    state: FeedState,
    onToggleNearMe: () -> Unit,
    onSelectCategory: (Int?) -> Unit,
    onSelectRadiusMeters: (Int?) -> Unit,
    onToggleIncludeClosed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var categoryExpanded by rememberSaveable { mutableStateOf(false) }
    var radiusExpanded by rememberSaveable { mutableStateOf(false) }

    val selectedCategory = state.categories.firstOrNull { it.id == state.filter.categoryId }
    val categoryLabel = selectedCategory?.name?.ifBlank { "Categorias" } ?: "Categorias"
    val radiusMeters = state.filter.radiusMeters
    val radiusLabel = if (radiusMeters != null) "Raio: ${radiusMeters / 1000} km" else "Raio"
    val onlyOpen = !state.filter.includeClosed

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilterChipButton(
            label = "Perto de mim",
            selected = state.filter.nearMe,
            onClick = onToggleNearMe,
        )

        Box {
            FilterChipButton(
                label = categoryLabel,
                selected = state.filter.categoryId != null,
                onClick = { categoryExpanded = true },
            )
            DropdownMenu(
                expanded = categoryExpanded,
                onDismissRequest = { categoryExpanded = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Todas as categorias",
                            fontWeight = if (state.filter.categoryId == null) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelectCategory(null)
                        categoryExpanded = false
                    },
                )
                state.categories.forEach { category ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = category.name,
                                fontWeight = if (state.filter.categoryId == category.id) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSelectCategory(category.id)
                            categoryExpanded = false
                        },
                    )
                }
            }
        }

        Box {
            FilterChipButton(
                label = radiusLabel,
                selected = radiusMeters != null,
                onClick = { radiusExpanded = true },
            )
            DropdownMenu(
                expanded = radiusExpanded,
                onDismissRequest = { radiusExpanded = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Qualquer distância",
                            fontWeight = if (radiusMeters == null) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelectRadiusMeters(null)
                        radiusExpanded = false
                    },
                )
                AVAILABLE_RADII_KM.forEach { radiusKm ->
                    val meters = radiusKm * 1000
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "$radiusKm km",
                                fontWeight = if (radiusMeters == meters) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSelectRadiusMeters(meters)
                            radiusExpanded = false
                        },
                    )
                }
            }
        }

        FilterChipButton(
            label = if (onlyOpen) "Só abertas" else "Inclui fechadas",
            selected = onlyOpen,
            onClick = onToggleIncludeClosed,
        )
    }
}
