package ocorrencias.grupo2.pda.estga.bd

import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import java.time.OffsetDateTime

suspend fun SessaoBd.alertAreas(
    userId: Int,
): List<AlertAreaDto> =
    chamarFuncao("fn_alert_areas", userId) { rs ->
        AlertAreaDto(
            freguesiaId = rs.getString("freguesia_id").trim(),
            freguesiaName = rs.getString("freguesia_name"),
            concelhoId = rs.getString("concelho_id").trim(),
            concelhoName = rs.getString("concelho_name"),
            distritoId = rs.getString("distrito_id").trim(),
            distritoName = rs.getString("distrito_name"),
        )
    }

suspend fun SessaoBd.followArea(
    userId: Int,
    type: String,
    areaId: String,
) {
    chamarProcedure("pr_follow_area", userId, type, areaId)
}

suspend fun SessaoBd.unfollowArea(
    userId: Int,
    type: String,
    areaId: String,
) {
    chamarProcedure("pr_unfollow_area", userId, type, areaId)
}

suspend fun SessaoBd.notifications(
    userId: Int,
    since: OffsetDateTime? = null,
    limit: Int = 50,
): List<NotificationDto> =
    chamarFuncao("fn_notifications", userId, since, limit) { rs ->
        NotificationDto(
            id = rs.getInt("id"),
            incidentId = rs.getObject("incident_id", Int::class.javaObjectType),
            type = rs.getString("type"),
            message = rs.getString("message"),
            isRead = rs.getBoolean("is_read"),
            createdAt = rs.getObject("created_at", OffsetDateTime::class.java).toInstant().toString(),
            incidentTitle = rs.getString("incident_title"),
            freguesiaName = rs.getString("freguesia_name"),
            concelhoName = rs.getString("concelho_name"),
        )
    }

suspend fun SessaoBd.markNotificationRead(
    userId: Int,
    notificationId: Int,
    isRead: Boolean = true,
) {
    chamarProcedure("pr_mark_notification_read", userId, notificationId, isRead)
}
