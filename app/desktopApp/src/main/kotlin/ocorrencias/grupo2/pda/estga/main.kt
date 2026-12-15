package ocorrencias.grupo2.pda.estga

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import ocorrencias.grupo2.pda.estga.api.ApiClient
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.InMemorySessionStore
import ocorrencias.grupo2.pda.estga.presentation.raiz.DesktopViewModel
import ocorrencias.grupo2.pda.estga.services.DesktopServices
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import java.awt.Dimension

private const val MIN_WINDOW_WIDTH = 1024
private const val MIN_WINDOW_HEIGHT = 700

fun main() = application {
    val services = remember { DesktopServices() }
    val sessionStore = remember { InMemorySessionStore() }
    val client = remember(services) {
        ApiClient(
            baseUrl = services.serverUrl,
            sessionStore = sessionStore,
        )
    }
    val apis = remember(client) { Apis(client) }
    val vm = remember(apis, sessionStore) { DesktopViewModel(apis, sessionStore) }
    val windowState = rememberWindowState(size = DpSize(1200.dp, 740.dp))

    Window(
        title = "Ocorrências",
        state = windowState,
        onCloseRequest = {
            try {
                vm.limpar()
            } finally {
                client.close()
                exitApplication()
            }
        },
    ) {
        LaunchedEffect(window) {
            window.minimumSize = Dimension(MIN_WINDOW_WIDTH, MIN_WINDOW_HEIGHT)
        }
        AppTheme {
            DesktopApp(vm = vm, services = services)
        }
    }
}
