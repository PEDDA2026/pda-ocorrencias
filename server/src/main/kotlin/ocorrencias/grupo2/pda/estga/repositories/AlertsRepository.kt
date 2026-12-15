package ocorrencias.grupo2.pda.estga.repositories

import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import ocorrencias.grupo2.pda.estga.bd.SessaoBd
import ocorrencias.grupo2.pda.estga.bd.alertAreas
import ocorrencias.grupo2.pda.estga.bd.followArea
import ocorrencias.grupo2.pda.estga.bd.markNotificationRead
import ocorrencias.grupo2.pda.estga.bd.notifications
import ocorrencias.grupo2.pda.estga.bd.unfollowArea
import java.time.OffsetDateTime

/** Áreas de alerta seguidas por cidadãos e notificações de utilizadores. */
interface AlertsRepository {
    suspend fun listAlertAreas(userId: Int): List<AlertAreaDto>
    suspend fun followArea(userId: Int, type: String, areaId: String)
    suspend fun unfollowArea(userId: Int, type: String, areaId: String)
    suspend fun listNotifications(
        userId: Int,
        since: OffsetDateTime? = null,
        limit: Int = 50,
    ): List<NotificationDto>
    suspend fun markNotificationRead(userId: Int, notificationId: Int, isRead: Boolean = true)
}

class DatabaseAlertsRepository(
    private val bd: SessaoBd,
) : AlertsRepository {
    override suspend fun listAlertAreas(userId: Int): List<AlertAreaDto> =
        bd.alertAreas(userId)

    override suspend fun followArea(userId: Int, type: String, areaId: String) =
        bd.followArea(userId, type, areaId)

    override suspend fun unfollowArea(userId: Int, type: String, areaId: String) =
        bd.unfollowArea(userId, type, areaId)

    override suspend fun listNotifications(
        userId: Int,
        since: OffsetDateTime?,
        limit: Int,
    ): List<NotificationDto> = bd.notifications(userId, since, limit)

    override suspend fun markNotificationRead(
        userId: Int,
        notificationId: Int,
        isRead: Boolean,
    ) = bd.markNotificationRead(userId, notificationId, isRead)
}
