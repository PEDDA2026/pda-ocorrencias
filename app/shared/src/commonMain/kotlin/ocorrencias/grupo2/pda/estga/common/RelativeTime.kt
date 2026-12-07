package ocorrencias.grupo2.pda.estga.common

interface TimeFormatter {
    fun format(instantMillis: Long, nowMillis: Long): String
}

/**
 * Implementação orientada a objetos para formatação de tempo relativo legível.
 * Exemplos: "agora", "há 5 min", "há 2 h", "há 1 dia", "há 3 dias".
 */
class RelativeTimeFormatter : TimeFormatter {
    override fun format(instantMillis: Long, nowMillis: Long): String {
        val diffMillis = (nowMillis - instantMillis).coerceAtLeast(0L)
        val minutes = diffMillis / MILLIS_PER_MINUTE
        val hours = diffMillis / MILLIS_PER_HOUR
        val days = diffMillis / MILLIS_PER_DAY

        return when {
            minutes < 1L -> "agora"
            minutes < 60L -> "há $minutes min"
            hours < 24L -> "há $hours h"
            days == 1L -> "há 1 dia"
            else -> "há $days dias"
        }
    }

    fun formatFromMinutes(minutesAgo: Int): String =
        format(instantMillis = 0L, nowMillis = minutesAgo.coerceAtLeast(0) * MILLIS_PER_MINUTE)

    companion object {
        private const val MILLIS_PER_MINUTE = 60_000L
        private const val MILLIS_PER_HOUR = 3_600_000L
        private const val MILLIS_PER_DAY = 86_400_000L

        val Default: RelativeTimeFormatter = RelativeTimeFormatter()
    }
}

fun relativeTime(instantMillis: Long, nowMillis: Long): String =
    RelativeTimeFormatter.Default.format(instantMillis, nowMillis)

fun relativeTimeFromMinutes(minutesAgo: Int): String =
    RelativeTimeFormatter.Default.formatFromMinutes(minutesAgo)
