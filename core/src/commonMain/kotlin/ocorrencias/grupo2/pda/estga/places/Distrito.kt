package ocorrencias.grupo2.pda.estga.places

import pt.ocorrencias.model.Concelho

class Distrito(
    val id: Int,
    var name: String,
    val concelhos: MutableList<Concelho> = mutableListOf()
)
