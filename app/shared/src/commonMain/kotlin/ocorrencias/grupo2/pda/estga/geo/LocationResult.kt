package ocorrencias.grupo2.pda.estga.geo

/**
 * Outcome of reading the device's location, distinguishing permission issues,
 * disabled system location, and missing GPS/network signal.
 */
sealed interface LocationResult {
    data class Success(
        val coordinate: Coordinate,
        val accuracyMeters: Float? = null,
    ) : LocationResult

    data object PermissionDenied : LocationResult
    data object PrecisePermissionRequired : LocationResult
    data object LocationDisabled : LocationResult
    data object NoSignal : LocationResult

    fun toErrorMessage(): String = when (this) {
        is Success -> ""
        PermissionDenied -> PERMISSION_DENIED_MESSAGE
        PrecisePermissionRequired -> PRECISE_PERMISSION_REQUIRED_MESSAGE
        LocationDisabled -> LOCATION_DISABLED_MESSAGE
        NoSignal -> NO_SIGNAL_MESSAGE
    }

    companion object {
        const val PERMISSION_DENIED_MESSAGE = "Sem permissão de localização."
        const val PRECISE_PERMISSION_REQUIRED_MESSAGE = "É preciso localização precisa."
        const val LOCATION_DISABLED_MESSAGE = "Liga a localização."
        const val NO_SIGNAL_MESSAGE = "Sem sinal de GPS, tenta ao ar livre."
        const val MAP_NO_SIGNAL_MESSAGE = "Sem sinal de GPS."
    }
}
