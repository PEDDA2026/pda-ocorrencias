package ocorrencias.grupo2.pda.estga.presentation

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Estado de apresentação independente do mecanismo de ViewModel do Android. */
abstract class ViewModelBase(dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) {
    protected val scope = CoroutineScope(SupervisorJob() + dispatcher)

    /** O proprietário da raiz chama este método ao terminar o seu ciclo de vida. */
    open fun limpar() {
        scope.cancel()
    }
}
