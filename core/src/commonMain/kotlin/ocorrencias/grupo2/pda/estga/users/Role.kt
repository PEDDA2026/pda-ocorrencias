package ocorrencias.grupo2.pda.estga.users


class Role(
    val id: Int,
    val role: String,
    val users: MutableList<User> = mutableListOf()
)