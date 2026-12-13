package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.Serializable

/** Telemóvel a registar para receber push: id da instalação da app no Firebase (FID). */
@Serializable
data class RegisterDeviceRequest(
    val installationId: String,
)
