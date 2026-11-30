package ocorrencias.grupo2.pda.estga.incidents

import ocorrencias.grupo2.pda.estga.users.User

import java.util.Date

class Response(
    val id: Int,
    var description: String,
    val date: Date = Date(),
    val user: User,
    val incident: Incident,
    val photos: MutableList<ResponsePhoto> = mutableListOf() // 0..6
)