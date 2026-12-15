package ocorrencias.grupo2.pda.estga

import android.app.Application
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.SharedPreferencesSessionStore
import ocorrencias.grupo2.pda.estga.notifications.DeviceRegistration

class PdaApplication : Application() {
    internal val sessao by lazy { SharedPreferencesSessionStore(this) }
    internal val apis by lazy { Apis(ApiClient(BuildConfig.SERVIDOR_URL, sessao)) }
    internal val registoDispositivo by lazy { DeviceRegistration(sessao, apis.devices) }
}
