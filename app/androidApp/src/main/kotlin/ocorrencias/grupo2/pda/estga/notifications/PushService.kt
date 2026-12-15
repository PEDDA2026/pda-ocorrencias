package ocorrencias.grupo2.pda.estga.notifications

import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.PdaApplication

/** Recebe as mensagens do Firebase Cloud Messaging, com a app aberta ou fechada. */
class PushService : FirebaseMessagingService() {

    private val pda get() = application as PdaApplication

    override fun onMessageReceived(message: RemoteMessage) {
        if (pda.sessao.read() == null) return
        val push = PushMessage.fromData(message.data)
        if (push == null) {
            Log.w(TAG, "Push ignorado: faltam dados ou são inválidos (chaves recebidas: ${message.data.keys})")
            if (isDebuggable) message.data.forEach { (key, value) -> Log.d(TAG, "$key = \"$value\"") }
            return
        }
        AndroidNotifier(this).show(push)
    }

    // Identifica esta instalação da app; é para este id que o servidor envia os pushes.
    override fun onRegistered(installationId: String) {
        if (isDebuggable) Log.d(TAG, "FID: $installationId")
        // O Firebase chama isto fora da thread principal e espera que acabe
        runBlocking { pda.registoDispositivo.register(installationId) }
    }

    private val isDebuggable: Boolean
        get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private companion object {
        const val TAG = "PushService"
    }
}
