package ocorrencias.grupo2.pda.estga

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.notifications.AndroidNotifier
import ocorrencias.grupo2.pda.estga.notifications.DeviceRegistration

class MainActivity : ComponentActivity() {
    private val raiz: RaizViewModel by viewModels()
    private var incidentToOpen by mutableStateOf<Int?>(null)
    private val deviceRegistration = DeviceRegistration()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Só no arranque: ao rodar o ecrã o intent é o mesmo e voltava a abrir a ocorrência
        if (savedInstanceState == null) readNotificationIntent(intent)
        lifecycleScope.launch { deviceRegistration.observeSession() }

        val recursos = raiz
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                recursos.app.retomar()
                if (BuildConfig.DEBUG) Log.d("CicloAndroid", "App visível: retomar")
                try {
                    awaitCancellation()
                } finally {
                    recursos.app.pausar()
                    if (BuildConfig.DEBUG) Log.d("CicloAndroid", "App em segundo plano: pausar")
                }
            }
        }
        setContent { AppAndroid(recursos.app, recursos.modelosDeEcra) }
    }

    /** Tocar numa notificação com a app já aberta. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readNotificationIntent(intent)
    }

    private fun readNotificationIntent(intent: Intent) {
        // Reabrir a app pelos recentes repete o último intent, mas não é um toque na notificação
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return

        val incidentId = intent.getIntExtra(AndroidNotifier.EXTRA_INCIDENT_ID, NO_INCIDENT)
        if (incidentId == NO_INCIDENT) return

        Log.d("MainActivity", "Abrir a ocorrência $incidentId a partir da notificação")
        incidentToOpen = incidentId
    }

    private companion object {
        const val NO_INCIDENT = -1
    }
}
