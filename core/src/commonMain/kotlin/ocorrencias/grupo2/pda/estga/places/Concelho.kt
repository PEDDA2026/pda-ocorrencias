package ocorrencias.grupo2.pda.estga.places

import pt.ocorrencias.model.Freguesia

class Concelho(
    val id: Int,
    var name: String,
    val distrito: Distrito,
    val freguesias: MutableList<Freguesia> = mutableListOf()
)