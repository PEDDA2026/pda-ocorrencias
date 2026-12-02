package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.theme.cor_light_red

/**
 * Contrato base orientado a objetos para todos os componentes visuais partilhados.
 */
interface UiComponent {
    @Composable
    fun Render(modifier: Modifier = Modifier)
}

/**
 * Classe base abstrata para componentes que suportam validação e apresentação de erro.
 */
abstract class ValidatableComponent : UiComponent {
    abstract val error: String?

    val hasError: Boolean
        get() = !error.isNullOrBlank()

    @Composable
    protected fun RenderError() {
        val message = error
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                color = cor_light_red,
                fontSize = 12.sp,
            )
        }
    }
}

/**
 * Classe base abstrata (Template Method) para componentes que alternam entre
 * estado vazio, conteúdo normal e mensagem de erro.
 */
abstract class EmptyStateComponent : ValidatableComponent() {
    protected abstract fun isEmpty(): Boolean

    @Composable
    protected abstract fun RenderEmpty()

    @Composable
    protected abstract fun RenderContent()

    @Composable
    final override fun Render(modifier: Modifier) {
        Column(modifier = modifier.fillMaxWidth()) {
            if (isEmpty()) {
                RenderEmpty()
            } else {
                RenderContent()
            }
            RenderError()
        }
    }
}
