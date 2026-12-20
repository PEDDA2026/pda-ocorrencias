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
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_reportada
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

class IncidentCardComponent(
    val incident: IncidentFeedItem,
    val onClick: () -> Unit,
    val isNew: Boolean = false,
    val newBadgeText: String = "NOVO",
    val emptyCategoryText: String = "Sem categoria",
    val emptyTitleText: String = "Sem título",
    val border: BorderStroke? = null,
) : UiComponent {

    private val stateBadge = StateBadgeComponent(incident.state)

    @Composable
    override fun Render(modifier: Modifier) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            border = border,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = incident.category.ifBlank { emptyCategoryText },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_texto_secundario,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isNew) {
                            Surface(
                                color = cor_light_green,
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = newBadgeText,
                                    color = cor_primaria,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.3.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        stateBadge.Render()
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = incident.title.ifBlank { emptyTitleText },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                    lineHeight = 22.sp,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = incident.formatLocationLine(),
                    fontSize = 13.sp,
                    color = cor_texto_secundario,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "✓ ${incident.formatValidationsText()} · 👍 ${incident.likesCount} · ${incident.formatRelativeTime()}",
                    fontSize = 13.sp,
                    color = cor_texto_secundario,
                )
            }
        }
    }
}

@Composable
fun IncidentCard(
    incident: IncidentFeedItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    newBadgeText: String = "NOVO",
    emptyCategoryText: String = "Sem categoria",
    emptyTitleText: String = "Sem título",
    border: BorderStroke? = null,
) = IncidentCardComponent(
    incident = incident,
    onClick = onClick,
    isNew = isNew,
    newBadgeText = newBadgeText,
    emptyCategoryText = emptyCategoryText,
    emptyTitleText = emptyTitleText,
    border = border,
).Render(modifier)

@Preview
@Composable
private fun IncidentCardEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            IncidentCard(
                incident = IncidentFeedItem(
                    id = 0,
                    title = "",
                    category = "",
                    state = IncidentStateUi.DEFAULT.copy(dbCode = "", label = ""),
                    freguesiaName = "",
                    concelhoName = "",
                    distanceMeters = 0,
                    validationsCount = 0,
                    likesCount = 0,
                    minutesAgo = 0,
                ),
                onClick = {},
            )
        }
    }
}

@Preview
@Composable
private fun IncidentCardNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            IncidentCard(
                incident = IncidentFeedItem(
                    id = 1,
                    title = "Buraco no pavimento junto ao DETI",
                    category = "🕳️ Buraco na via pública",
                    state = IncidentStateUi(
                        id = 1,
                        dbCode = "REPORTADA",
                        label = "REPORTADA",
                        textColor = cor_reportada,
                        backgroundColor = Color(0xFFFEF3C7),
                    ),
                    freguesiaName = "Glória e Vera Cruz",
                    concelhoName = "Aveiro",
                    distanceMeters = 350,
                    validationsCount = 4,
                    likesCount = 7,
                    minutesAgo = 5,
                ),
                isNew = true,
                onClick = {},
            )
        }
    }
}

@Preview
@Composable
private fun IncidentCardErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            IncidentCard(
                incident = IncidentFeedItem(
                    id = 2,
                    title = "Ocorrência sem localização associada",
                    category = "❓ Outros",
                    state = IncidentStateUi.DEFAULT,
                    freguesiaName = "",
                    concelhoName = "",
                    distanceMeters = 12500,
                    validationsCount = 0,
                    likesCount = 0,
                    minutesAgo = 3 * 1440,
                ),
                onClick = {},
            )
        }
    }
}
