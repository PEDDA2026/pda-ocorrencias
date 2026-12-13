package ocorrencias.grupo2.pda.estga.incidents

data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float? = null,
)
