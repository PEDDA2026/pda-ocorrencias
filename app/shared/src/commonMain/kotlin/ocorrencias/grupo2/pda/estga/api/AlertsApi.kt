package ocorrencias.grupo2.pda.estga.api

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** Áreas de alerta seguidas pelo cidadão e notificações da conta. */
class AlertsApi(
    private val client: ApiClient = ApiClient.default,
) {
    suspend fun listAlertAreas(): AppResult<List<AlertAreaDto>> =
        client.request("Erro ao carregar áreas de alerta.") {
            get("contas/eu/areas-alerta")
        }

    suspend fun followArea(type: String, areaId: String): AppResult<Unit> =
        client.request("Erro ao seguir área de alerta.") {
            post("contas/eu/areas-alerta") {
                contentType(ContentType.Application.Json)
                setBody(AlertAreaRequest(type = type, areaId = areaId))
            }
        }

    suspend fun unfollowArea(type: String, areaId: String): AppResult<Unit> =
        client.request("Erro ao remover área de alerta.") {
            delete("contas/eu/areas-alerta") {
                parameter("type", type)
                parameter("areaId", areaId)
            }
        }

    suspend fun listNotifications(
        since: String? = null,
        limit: Int? = null,
    ): AppResult<List<NotificationDto>> =
        client.request("Erro ao carregar notificações.") {
            get("notificacoes") {
                since?.let { parameter("desde", it) }
                limit?.let { parameter("limite", it) }
            }
        }

    suspend fun markNotificationRead(
        notificationId: Int,
        isRead: Boolean = true,
    ): AppResult<Unit> =
        client.request("Erro ao atualizar notificação.") {
            patch("notificacoes/$notificationId") {
                contentType(ContentType.Application.Json)
                setBody(MarkNotificationReadRequest(isRead = isRead))
            }
        }
}
