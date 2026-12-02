package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_em_analise
import ocorrencias.grupo2.pda.estga.theme.cor_reportada
import ocorrencias.grupo2.pda.estga.theme.cor_tecnico_atribuido

class StateBadgeComponent(
    val state: IncidentStateUi,
    val emptyLabel: String = "—",
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        Surface(
            modifier = modifier,
            color = state.backgroundColor,
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = state.label.ifBlank { emptyLabel },
                color = state.textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun StateBadge(
    state: IncidentStateUi,
    modifier: Modifier = Modifier,
    emptyLabel: String = "—",
) = StateBadgeComponent(
    state = state,
    emptyLabel = emptyLabel,
).Render(modifier)

@Preview
@Composable
private fun StateBadgeEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            StateBadge(
                state = IncidentStateUi.DEFAULT.copy(dbCode = "", label = ""),
            )
        }
    }
}

@Preview
@Composable
private fun StateBadgeNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StateBadge(
                    state = IncidentStateUi(
                        id = 1,
                        dbCode = "REPORTADA",
                        label = "REPORTADA",
                        textColor = cor_reportada,
                        backgroundColor = Color(0xFFFEF3C7),
                    ),
                )
                StateBadge(
                    state = IncidentStateUi(
                        id = 2,
                        dbCode = "TÉCNICO ATRIBUÍDO",
                        label = "TÉCNICO ATRIBUÍDO",
                        textColor = cor_tecnico_atribuido,
                        backgroundColor = Color(0xFFEDE9FE),
                    ),
                )
                StateBadge(
                    state = IncidentStateUi(
                        id = 3,
                        dbCode = "EM ANÁLISE",
                        label = "EM ANÁLISE",
                        textColor = cor_em_analise,
                        backgroundColor = Color(0xFFDBEAFE),
                    ),
                )
            }
        }
    }
}

@Preview
@Composable
private fun StateBadgeErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            StateBadge(
                state = IncidentStateUi.fromDto(
                    StateDto(
                        id = 0,
                        state = "DESCONHECIDO",
                        textColor = "cor-invalida",
                        bgColor = null,
                    ),
                ),
            )
        }
    }
}
