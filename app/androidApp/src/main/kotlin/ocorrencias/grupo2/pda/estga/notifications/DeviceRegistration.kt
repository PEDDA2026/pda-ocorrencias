package ocorrencias.grupo2.pda.estga.notifications

import android.util.Log
import com.google.firebase.installations.FirebaseInstallations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.DevicesApi
import ocorrencias.grupo2.pda.estga.api.SessionStore
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Liga este telemóvel à conta com sessão iniciada, para o servidor lhe enviar push.
 *
 * Só depende da [SessionStore]: quem faz o login guarda lá a sessão e o registo acontece sozinho.
 * Uma falha nunca impede o uso da app; volta a tentar-se no próximo arranque ou login.
 */
class DeviceRegistration(
    private val sessions: SessionStore = ApiClient.default.sessionStore,
    private val devices: DevicesApi = DevicesApi(),
) {
    /** Fica a ouvir a sessão e regista o telemóvel sempre que há uma nova. Não termina. */
    suspend fun observeSession() {
        sessions.session.collect { session ->
            if (session != null) register()
        }
    }

    /** Também chamado quando o Firebase muda o id desta instalação. Sem sessão não faz nada. */
    suspend fun register() {
        if (sessions.read() == null) return
        val installationId = currentInstallationId() ?: return

        when (val result = devices.registerDevice(installationId)) {
            is AppResult.Success -> Log.d(TAG, "Telemóvel registado para receber notificações")
            is AppResult.Error -> Log.w(TAG, "Telemóvel não registado: ${result.message}")
        }
    }

    /** Termina a sessão. Apaga primeiro o registo, que precisa do token. */
    suspend fun signOut() {
        val session = sessions.read() ?: return

        currentInstallationId()?.let { installationId ->
            val result = devices.deleteDevice(installationId)
            if (result is AppResult.Error) Log.w(TAG, "Registo do telemóvel não apagado: ${result.message}")
        }
        // Entretanto pode ter entrado outra conta: essa sessão não se apaga
        if (sessions.read() == session) sessions.clear()
    }

    private suspend fun currentInstallationId(): String? = try {
        suspendCancellableCoroutine { continuation ->
            FirebaseInstallations.getInstance().id
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener { continuation.resumeWithException(it) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Sem id de instalação do Firebase: ${e.message}")
        null
    }

    private companion object {
        const val TAG = "DeviceRegistration"
    }
}
