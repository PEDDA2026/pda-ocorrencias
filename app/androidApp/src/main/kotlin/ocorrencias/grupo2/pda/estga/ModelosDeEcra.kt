package ocorrencias.grupo2.pda.estga

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavBackStackEntry
import ocorrencias.grupo2.pda.estga.presentation.ViewModelBase
import ocorrencias.grupo2.pda.estga.presentation.raiz.DestinoApp
import java.util.WeakHashMap

/** Guarda os modelos das entradas da pilha enquanto a raiz Android estiver viva. */
internal class ModelosDeEcra {
    private var destino: DestinoApp? = null
    private val modelos = mutableMapOf<String, ViewModelBase>()
    private val observados = WeakHashMap<NavBackStackEntry, Unit>()

    fun selecionarDestino(novo: DestinoApp) {
        if (destino != novo) {
            limpar()
            destino = novo
        }
    }

    fun obter(entrada: NavBackStackEntry, criar: () -> ViewModelBase): ViewModelBase =
        modelos.getOrPut(entrada.id, criar)

    fun observar(entrada: NavBackStackEntry, activity: Activity?) {
        if (observados.put(entrada, Unit) != null) return

        val modelo = modelos[entrada.id]
        entrada.lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: androidx.lifecycle.LifecycleOwner, event: Lifecycle.Event) {
                if (event != Lifecycle.Event.ON_DESTROY) return
                source.lifecycle.removeObserver(this)
                observados.remove(entrada)
                // A entrada mantém o mesmo ID quando a pilha é restaurada após rotação.
                if (activity?.isChangingConfigurations != true && modelos.remove(entrada.id, modelo)) {
                    modelo?.limpar()
                }
            }
        })
    }

    fun limpar() {
        modelos.values.forEach(ViewModelBase::limpar)
        modelos.clear()
    }
}

@Composable
internal inline fun <reified T : ViewModelBase> modeloDeEcra(
    modelos: ModelosDeEcra,
    entrada: NavBackStackEntry,
    noinline criar: () -> T,
): T {
    val activity = LocalActivity.current
    val modelo = remember(modelos, entrada) { modelos.obter(entrada, criar) as T }
    SideEffect { modelos.observar(entrada, activity) }
    return modelo
}
