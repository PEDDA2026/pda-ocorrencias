package ocorrencias.grupo2.pda.estga.auth

data class ServerSession(
    val userId: Int,
    val role: String,
    val entityId: Int?
)
