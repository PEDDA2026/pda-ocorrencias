package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.AuthUserResponse

internal fun interface CitizenRegistrar {
    suspend fun registerCitizen(
        name: String,
        email: String,
        passwordHash: String,
    ): AuthUserResponse
}
