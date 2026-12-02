package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi

@Composable
fun StateBadge(
    state: IncidentStateUi,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = state.backgroundColor,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = state.label,
            color = state.textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
