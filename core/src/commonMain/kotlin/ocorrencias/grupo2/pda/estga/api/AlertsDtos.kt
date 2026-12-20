package ocorrencias.grupo2.pda.estga.api

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class AlertAreaDto(
    val freguesiaId: String,
    val freguesiaName: String,
    val concelhoId: String,
    val concelhoName: String,
    val distritoId: String,
    val distritoName: String,
)

@Serializable
data class AlertAreaRequest(
    val type: String,
    val areaId: String,
) {
    companion object {
        const val TYPE_DISTRITO = "DISTRITO"
        const val TYPE_CONCELHO = "CONCELHO"
        const val TYPE_FREGUESIA = "FREGUESIA"
    }
}

@Serializable
data class NotificationDto(
    val id: Int,
    val incidentId: Int? = null,
    val type: String,
    val message: String,
    val isRead: Boolean,
    val createdAt: String,
    val incidentTitle: String? = null,
    val freguesiaName: String? = null,
    val concelhoName: String? = null,
) {
    companion object {
        const val TYPE_INCIDENT_ALERT = "INCIDENT_ALERT"
        const val TYPE_INCIDENT_RESPONSE = "INCIDENT_RESPONSE"
    }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class MarkNotificationReadRequest(
    @JsonNames("lida")
    val isRead: Boolean = true,
)
