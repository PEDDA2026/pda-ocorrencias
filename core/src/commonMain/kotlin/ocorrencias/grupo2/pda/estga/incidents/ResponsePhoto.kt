package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.serialization.Serializable

@Serializable
class ResponsePhoto(
    val id: Int,
    var photo: String,
    val response: Response
)