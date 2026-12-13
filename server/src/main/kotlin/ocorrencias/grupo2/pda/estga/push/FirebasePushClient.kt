package ocorrencias.grupo2.pda.estga.push

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.AndroidConfig
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.io.File

/** Entrega as mensagens pelo Firebase Cloud Messaging. */
class FirebasePushClient private constructor(
    private val messaging: FirebaseMessaging,
) : PushClient {

    override suspend fun send(
        installationIds: List<String>,
        data: Map<String, String>,
    ): PushResult = withContext(Dispatchers.IO) {
        var sentCount = 0
        val invalid = mutableListOf<String>()

        installationIds.chunked(MAX_PER_REQUEST).forEach { group ->
            val message = MulticastMessage.builder()
                .addAllFids(group)
                .putAllData(data)
                // Sem prioridade alta, o Android adia a entrega com o ecrã desligado
                .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH).build())
                .build()

            // As respostas vêm pela mesma ordem dos ids
            messaging.sendEachForMulticast(message).responses.forEachIndexed { index, response ->
                when {
                    response.isSuccessful -> sentCount++
                    response.exception.messagingErrorCode == MessagingErrorCode.UNREGISTERED -> invalid += group[index]
                    else -> log.warn(
                        "Push recusado pelo Firebase: {} ({})",
                        response.exception.messagingErrorCode,
                        response.exception.message,
                    )
                }
            }
        }
        PushResult(sentCount, invalid)
    }

    companion object {
        private const val MAX_PER_REQUEST = 500 // limite do Firebase
        private val log = LoggerFactory.getLogger(FirebasePushClient::class.java)

        /**
         * Lê a chave da conta de serviço (`PDA_FIREBASE_CHAVE`).
         * Não é fatal: sem chave, ou com uma chave inválida, devolve `null` e não se enviam push.
         */
        fun fromKeyFile(keyFile: File?): FirebasePushClient? {
            if (keyFile == null) {
                log.info("PDA_FIREBASE_CHAVE não definida: não se enviam notificações push.")
                return null
            }
            return try {
                val credentials = keyFile.inputStream().use { GoogleCredentials.fromStream(it) }
                val app = FirebaseApp.initializeApp(
                    FirebaseOptions.builder().setCredentials(credentials).build(),
                )
                FirebasePushClient(FirebaseMessaging.getInstance(app))
            } catch (erro: Exception) {
                log.warn("Chave do Firebase inválida ({}): não se enviam notificações push.", erro.message)
                null
            }
        }
    }
}
