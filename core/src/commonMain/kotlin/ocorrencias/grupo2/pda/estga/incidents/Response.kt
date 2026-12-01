package ocorrencias.grupo2.pda.estga.incidents

import kotlinx.serialization.Serializable
import ocorrencias.grupo2.pda.estga.users.User

import java.util.Date
import kotlin.time.Instant

@Serializable
class Response(
    val id: Int,
    var description: String,
    val date: Instant, // Serializes automatically as an ISO-8601 string
    val user: User,
    val incident: Incident,
    val photos: MutableList<ResponsePhoto> = mutableListOf() // 0..6
)