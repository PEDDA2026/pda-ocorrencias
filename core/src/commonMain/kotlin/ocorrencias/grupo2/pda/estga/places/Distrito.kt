package ocorrencias.grupo2.pda.estga.places

import kotlinx.serialization.Serializable


@Serializable
class Distrito(
    val id: CharArray,
    var name: String,
    val concelhos: MutableList<Concelho> = mutableListOf()
)
