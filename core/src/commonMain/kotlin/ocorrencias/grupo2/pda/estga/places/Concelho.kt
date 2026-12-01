package ocorrencias.grupo2.pda.estga.places

import kotlinx.serialization.Serializable

@Serializable
class Concelho(
    val id: CharArray,
    var name: String,
    val distrito: Distrito,
    val freguesias: MutableList<Freguesia> = mutableListOf()
)