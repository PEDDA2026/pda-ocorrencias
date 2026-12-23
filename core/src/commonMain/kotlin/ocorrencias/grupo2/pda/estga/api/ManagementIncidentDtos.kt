package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

data class FalseReportThreshold(
    val minTotalVotes: Int = DEFAULT_MIN_TOTAL_VOTES,
    val minInvalidationPercent: Int = DEFAULT_MIN_INVALIDATION_PERCENT,
) {
    init {
        require(minTotalVotes > 0) { "minTotalVotes must be greater than zero." }
        require(minInvalidationPercent in 1..100) { "minInvalidationPercent must be between 1 and 100." }
    }

    fun isPossibleFalseReport(validationsCount: Int, invalidationsCount: Int): Boolean {
        if (validationsCount < 0 || invalidationsCount < 0) return false
        val totalVotes = validationsCount.toLong() + invalidationsCount.toLong()
        return totalVotes >= minTotalVotes &&
            invalidationsCount.toLong() * 100L >= minInvalidationPercent.toLong() * totalVotes
    }

    companion object {
        const val DEFAULT_MIN_TOTAL_VOTES = 10
        const val DEFAULT_MIN_INVALIDATION_PERCENT = 20
        val DEFAULT = FalseReportThreshold()
    }
}

@Serializable
data class ManagedIncidentDto(
    val incident: IncidentSummaryDto,
    val invalidationsCount: Int,
    val isPossibleFalseReport: Boolean = false,
)
