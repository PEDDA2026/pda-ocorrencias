package ocorrencias.grupo2.pda.estga.incidents

import pt.ocorrencias.model.ResponsePhoto
import java.util.Date

class Response(
    val id: Int,
    var description: String,
    val date: Date = Date(),
    val user: User? = null,
    val incident: Incident,
    val photos: MutableList<ResponsePhoto> = mutableListOf() // 0..6
)