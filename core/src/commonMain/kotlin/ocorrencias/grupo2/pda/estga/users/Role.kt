package ocorrencias.grupo2.pda.estga.users

import kotlinx.serialization.Serializable

@Serializable
class Role(
    val id: Int,
    val role: String,
    val users: MutableList<User> = mutableListOf()
)