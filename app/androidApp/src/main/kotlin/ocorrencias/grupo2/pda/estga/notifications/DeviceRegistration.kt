package ocorrencias.grupo2.pda.estga.notifications

import android.util.Log
import com.google.firebase.installations.FirebaseInstallations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    private val sessions: SessionStore,
    private val devices: DevicesApi,
) {
    private val registrationLock = Mutex()

    /** Fica a ouvir a sessão e regista o telemóvel sempre que há uma nova. Não termina. */
    suspend fun observeSession() {
        sessions.session.collect { session ->
            if (session != null) register()
        }
    }

    /** Também chamado quando o Firebase muda o id desta instalação. Sem sessão não faz nada. */
    suspend fun register(installationId: String? = null) {
        registrationLock.withLock {
            val session = sessions.read() ?: return
            val id = installationId ?: withTimeoutOrNull(FIREBASE_ID_TIMEOUT_MS) {
                currentInstallationId()
            } ?: return
            if (sessions.read()?.token != session.token) return

            when (val result = devices.registerDevice(id)) {
                is AppResult.Success -> Log.d(TAG, "Telemóvel registado para receber notificações")
                is AppResult.Error -> Log.w(TAG, "Telemóvel não registado: ${result.message}")
            }
        }
    }

    /** Remove o registo com o token ainda válido e termina a sessão mesmo sem rede. */
    suspend fun signOut() {
        val token = sessions.read()?.token ?: return
        registrationLock.withLock {
            if (sessions.read()?.token != token) return

            val removed = withTimeoutOrNull(SIGN_OUT_TIMEOUT_MS) {
                val id = currentInstallationId() ?: return@withTimeoutOrNull false
                if (sessions.read()?.token != token) return@withTimeoutOrNull false
                devices.deleteDevice(id) is AppResult.Success
            }
            if (removed != true) Log.w(TAG, "Não foi possível remover o registo do telemóvel")
            withContext(Dispatchers.IO) { sessions.clearIfTokenMatches(token) }
        }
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
        const val FIREBASE_ID_TIMEOUT_MS = 3_000L
        const val SIGN_OUT_TIMEOUT_MS = 3_000L
    }
}
