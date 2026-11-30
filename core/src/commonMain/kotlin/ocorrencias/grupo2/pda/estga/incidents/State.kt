package ocorrencias.grupo2.pda.estga.incidents

class State(
    val id: Int,
    val state: String,
    val textColor: String,
    val bgColor: String,
    val incidents: MutableList<Incident> = mutableListOf()
)
