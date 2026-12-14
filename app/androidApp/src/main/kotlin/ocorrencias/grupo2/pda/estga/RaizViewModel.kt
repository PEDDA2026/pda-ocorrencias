package ocorrencias.grupo2.pda.estga

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.SharedPreferencesSessionStore
import ocorrencias.grupo2.pda.estga.presentation.raiz.AppViewModel

/** Recursos da app que sobrevivem à recriação da Activity, incluindo a rotação. */
class RaizViewModel(application: Application) : AndroidViewModel(application) {
    init {
        // Mantém a configuração usada pelos componentes ainda não migrados para injeção.
        configureAndroidServerBaseUrl(BuildConfig.SERVIDOR_URL)
    }

    val sessao = SharedPreferencesSessionStore(application)
    private val cliente = ApiClient(
        baseUrl = BuildConfig.SERVIDOR_URL,
        sessionStore = sessao,
    )
    val apis = Apis(cliente)
    val app = AppViewModel(apis, sessao)
    internal val modelosDeEcra = ModelosDeEcra()

    init {
        if (BuildConfig.DEBUG) Log.d(TAG, "Raiz Android criada")
    }

    override fun onCleared() {
        try {
            modelosDeEcra.limpar()
            app.limpar()
        } finally {
            cliente.close()
            if (BuildConfig.DEBUG) Log.d(TAG, "Raiz Android libertada")
            super.onCleared()
        }
    }

    private companion object {
        const val TAG = "RaizViewModel"
    }
}
