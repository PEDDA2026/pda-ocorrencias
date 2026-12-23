package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.common.RelativeTimeFormatter
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario
import kotlin.time.Clock
import kotlin.time.Instant

@Composable
fun DetailSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun DetailSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = cor_texto_secundario,
    )
}

@Composable
fun DetailInfoIconBox(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
) {
    Surface(
        modifier = Modifier.size(36.dp),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
fun DetailInfoRow(
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DetailInfoIconBox(
            icon = icon,
            containerColor = iconContainerColor,
            iconTint = iconTint,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = cor_texto_secundario,
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = cor_preto,
            )
        }
    }
}

@Composable
fun DetailMetricTile(
    value: String,
    label: String,
    containerColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = cor_texto_secundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DetailConsensusBar(
    validationsCount: Int,
    invalidationsCount: Int,
    modifier: Modifier = Modifier,
) {
    if (validationsCount + invalidationsCount <= 0) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50)),
    ) {
        if (validationsCount > 0) {
            Box(
                modifier = Modifier
                    .weight(validationsCount.toFloat())
                    .fillMaxHeight()
                    .background(cor_primaria),
            )
        }
        if (invalidationsCount > 0) {
            Box(
                modifier = Modifier
                    .weight(invalidationsCount.toFloat())
                    .fillMaxHeight()
                    .background(cor_light_red),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailCategoryPills(
    categories: List<String>,
    modifier: Modifier = Modifier,
) {
    val nonBlankCategories = categories.filter { it.isNotBlank() }
    if (nonBlankCategories.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        nonBlankCategories.forEach { category ->
            Surface(
                shape = RoundedCornerShape(50),
                color = cor_fundo_feed,
            ) {
                Text(
                    text = category,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_preto,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

fun formatDetailRelativeTime(dateIso8601: String?, fallback: String): String {
    val raw = dateIso8601?.takeIf { it.isNotBlank() } ?: return fallback
    return runCatching {
        val instantMillis = Instant.parse(raw).toEpochMilliseconds()
        RelativeTimeFormatter.Default.format(
            instantMillis = instantMillis,
            nowMillis = Clock.System.now().toEpochMilliseconds(),
        )
    }.getOrDefault(fallback)
}
