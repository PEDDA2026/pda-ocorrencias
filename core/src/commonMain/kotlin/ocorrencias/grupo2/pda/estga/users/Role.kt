package ocorrencias.grupo2.pda.estga.users

import pt.ocorrencias.model.User

class Role(
    val id: Int,
    val role: String,
    val users: MutableList<User> = mutableListOf()
)