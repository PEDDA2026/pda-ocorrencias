package ocorrencias.grupo2.pda.estga

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import ocorrencias.grupo2.pda.estga.screens.DesktopLoginScreen

fun main() = application {
    val windowState = rememberWindowState(size = DpSize(1200.dp, 800.dp))
    Window(
        onCloseRequest = ::exitApplication,
        title = "OcorrênciasPT - Iniciar sessão",
        state = windowState
    ) {
        DesktopLoginScreen()
    }
}