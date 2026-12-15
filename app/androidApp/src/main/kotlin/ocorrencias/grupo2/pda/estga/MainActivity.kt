package ocorrencias.grupo2.pda.estga

import android.content.Intent
import android.os.BadParcelableException
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.notifications.AndroidNotifier

class MainActivity : ComponentActivity() {
    private val raiz: RaizViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Só no arranque: ao rodar o ecrã o intent é o mesmo e voltava a abrir a ocorrência
        if (savedInstanceState == null) readNotificationIntent(intent)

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
        setContent { AppAndroid(recursos) }
    }

    /** Tocar numa notificação com a app já aberta. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotificationIntent(intent)
    }

    private fun readNotificationIntent(intent: Intent) {
        // Reabrir a app pelos recentes repete o último intent, mas não é um toque na notificação
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return

        val incidentId = try {
            intent.getIntExtra(AndroidNotifier.EXTRA_INCIDENT_ID, 0)
        } catch (_: BadParcelableException) {
            return
        }
        if (incidentId > 0) raiz.abrirOcorrencia(incidentId)
    }
}
