package ocorrencias.grupo2.pda.estga.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ocorrencias.grupo2.pda.estga.MainActivity
import ocorrencias.grupo2.pda.estga.R

/** Mostra as notificações da app no telemóvel. */
class AndroidNotifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    /** Não faz nada se o utilizador não tiver permitido notificações. */
    @SuppressLint("MissingPermission") // areNotificationsEnabled() já cobre POST_NOTIFICATIONS
    fun show(message: PushMessage) {
        if (!manager.areNotificationsEnabled()) return

        // Criar um canal que já existe não tem efeito
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_incidents),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(message.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.text))
            .setContentIntent(openAppIntent(message))
            .setAutoCancel(true)
            .build()

        // O mesmo id substitui a notificação anterior em vez de a repetir
        manager.notify(message.notificationId, notification)
    }

    private fun openAppIntent(message: PushMessage): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_INCIDENT_ID, message.incidentId)

        // requestCode próprio: sem ele, uma notificação nova mudava a ocorrência das anteriores
        return PendingIntent.getActivity(
            context,
            message.notificationId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val EXTRA_INCIDENT_ID = "ocorrenciaId"
        private const val CHANNEL_ID = "ocorrencias"
    }
}
