package ocorrencias.grupo2.pda.estga.incidents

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
        "$freguesiaName · $concelhoName · ${formatDistance()}"

    fun formatRelativeTime(): String = when {
        minutesAgo < 60 -> "há $minutesAgo min"
        minutesAgo < 1440 -> "há ${minutesAgo / 60} h"
        else -> "há ${minutesAgo / 1440} dias"
    }

    fun formatValidationsText(): String =
        "$validationsCount validações"
}
