package ocorrencias.grupo2.pda.estga.notifications

/** Dados que o servidor envia em cada push (mensagem FCM do tipo *data*). */
data class PushMessage(
    val notificationId: Int,
    val incidentId: Int,
    val text: String,
) {
    companion object {
        /** Devolve `null` se faltar algum campo ou se um id não for um número. */
        fun fromData(data: Map<String, String>): PushMessage? {
            val notificationId = data["notificacaoId"]?.toIntOrNull() ?: return null
            val incidentId = data["ocorrenciaId"]?.toIntOrNull() ?: return null
            val text = data["texto"]?.takeIf { it.isNotBlank() } ?: return null
            return PushMessage(notificationId, incidentId, text)
        }
    }
}
