package ocorrencias.grupo2.pda.estga.auth


data class ServerSession(
    val userId: Int,
    val roleId: Set<String>
) 