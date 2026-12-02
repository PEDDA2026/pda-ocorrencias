package ocorrencias.grupo2.pda.estga.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun IncidentCard(
    incident: IncidentFeedItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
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
                    text = incident.category,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_texto_secundario,
                )
                StateBadge(state = incident.state)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = incident.title,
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
