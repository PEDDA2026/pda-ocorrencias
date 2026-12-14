package ocorrencias.grupo2.pda.estga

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

class MainActivity : ComponentActivity() {
    private val raiz: RaizViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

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
}
