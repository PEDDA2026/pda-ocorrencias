package ocorrencias.grupo2.pda.estga.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

//lightColorScheme adaptado para nossas cores,
//tem muito mais variaveis de cor que podem ser adaptadas..
private val LightColorScheme = lightColorScheme(
    primary = cor_primaria,
    onPrimary = cor_branco,
    secondary = cor_secondaria,
    onSecondary = cor_branco,
    background = cor_branco,
    onBackground = cor_preto,
    surface = cor_branco,
    onSurface = cor_preto,
    surfaceVariant = cor_grey,
    onSurfaceVariant = cor_preto
)

@Composable
fun AppTheme(content: @Composable () -> Unit){
    MaterialTheme (colorScheme = LightColorScheme, content = content)
}