package ocorrencias.grupo2.pda.estga.incidents

import androidx.compose.ui.graphics.Color
import ocorrencias.grupo2.pda.estga.api.StateDto
import ocorrencias.grupo2.pda.estga.theme.cor_fechada
import ocorrencias.grupo2.pda.estga.theme.cor_fechada_bg

data class IncidentStateUi(
    val id: Int,
    val dbCode: String,
    val label: String,
    val textColor: Color,
    val backgroundColor: Color,
) {
    companion object {
        val DEFAULT = IncidentStateUi(
            id = 0,
            dbCode = "DESCONHECIDO",
            label = "DESCONHECIDO",
            textColor = cor_fechada,
            backgroundColor = cor_fechada_bg,
        )

        /**
         * Constrói o estado visual diretamente a partir do registo vindo do PostgreSQL.
         * Novos estados ou novas cores inseridos na tabela `state` funcionam automaticamente.
         */
        fun fromDto(dto: StateDto): IncidentStateUi {
            val normalizedCode = dto.state.trim().uppercase()
            return IncidentStateUi(
                id = dto.id,
                dbCode = normalizedCode,
                label = normalizedCode.replace('_', ' '),
                textColor = parseHexColorOrNull(dto.textColor) ?: cor_fechada,
                backgroundColor = parseHexColorOrNull(dto.bgColor) ?: cor_fechada_bg,
            )
        }

        private fun parseHexColorOrNull(hex: String?): Color? {
            val clean = hex?.trim()?.removePrefix("#") ?: return null
            if (clean.length != 6) return null
            val rgb = clean.toLongOrNull(16) ?: return null
            return Color(0xFF000000L or rgb)
        }
    }
}
