package ocorrencias.grupo2.pda.estga.places


class Distrito(
    val id: Int,
    var name: String,
    val concelhos: MutableList<Concelho> = mutableListOf()
)
