package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.common.relativeTimeFromMinutes

data class IncidentFeedItem(
    val id: Int,
    val title: String,
    val category: String,
    val state: IncidentStateUi,
    val freguesiaName: String,
    val concelhoName: String,
    val distanceMeters: Int,
    val validationsCount: Int,
    val likesCount: Int,
    val minutesAgo: Int,
    val x: Double = 0.0,
    val y: Double = 0.0,
) {
    /**
     * Extrai o ícone até ao primeiro espaço (seguro para emojis com 2 ou 3 Chars UTF-16).
     */
    fun categoryIcon(): String {
        val firstToken = category.trim().substringBefore(' ', missingDelimiterValue = "")
        return if (firstToken.isNotEmpty() && !firstToken.first().isLetterOrDigit()) {
            firstToken
        } else {
            ""
        }
    }

    /**
     * Devolve o nome da categoria sem o emoji inicial (útil para ordenar A-Z ou pesquisar).
     */
    fun categoryNameOnly(): String {
        val icon = categoryIcon()
        return if (icon.isNotEmpty()) {
            category.trim().removePrefix(icon).trim()
        } else {
            category.trim()
        }
    }

    fun formatDistance(): String {
        return if (distanceMeters < 1000) {
            "a $distanceMeters m"
        } else {
            val km = distanceMeters / 1000
            val tenths = (distanceMeters % 1000) / 100
            if (tenths == 0) "a $km km" else "a $km,$tenths km"
        }
    }

    fun formatLocationLine(): String =
        listOf(freguesiaName, concelhoName)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .let { place ->
                if (place.isBlank()) formatDistance() else "$place · ${formatDistance()}"
            }

    fun formatRelativeTime(): String = relativeTimeFromMinutes(minutesAgo)

    fun formatValidationsText(): String =
        "$validationsCount validações"
}
