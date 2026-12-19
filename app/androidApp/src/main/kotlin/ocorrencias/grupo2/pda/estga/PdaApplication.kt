package ocorrencias.grupo2.pda.estga

import android.app.Application
import android.util.Log
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.SharedPreferencesSessionStore
import ocorrencias.grupo2.pda.estga.notifications.DeviceRegistration
import ocorrencias.grupo2.pda.estga.offline.CategoryCache
import ocorrencias.grupo2.pda.estga.offline.OfflineQueue
import ocorrencias.grupo2.pda.estga.offline.PendingSubmission
import java.io.File

class PdaApplication : Application() {
    internal val sessao by lazy { SharedPreferencesSessionStore(this) }
    internal val apis by lazy { Apis(ApiClient(BuildConfig.SERVIDOR_URL, sessao)) }
    internal val registoDispositivo by lazy { DeviceRegistration(sessao, apis.devices) }
    internal val categorias by lazy { CategoryCache(File(filesDir, "categorias.json"), apis.incidents::listCategories) }
    internal val filaOffline by lazy {
        OfflineQueue(
            directory = File(filesDir, "fila_offline"), // Excluída das cópias de segurança em res/xml.
            send = { envio, fotos ->
                when (envio) {
                    is PendingSubmission.Incident -> apis.incidents.createIncident(envio.request, fotos)
                    is PendingSubmission.Response ->
                        apis.incidents.createResponse(envio.incidentId, envio.request, fotos)
                }
            },
            log = { Log.w("OfflineQueue", it) },
        )
    }
}
