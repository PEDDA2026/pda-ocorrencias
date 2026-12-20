package ocorrencias.grupo2.pda.estga

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import ocorrencias.grupo2.pda.estga.navigation.DesktopScreen
import ocorrencias.grupo2.pda.estga.presentation.raiz.DesktopViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.DestinoDesktop
import ocorrencias.grupo2.pda.estga.screens.DesktopLoginScreen
import ocorrencias.grupo2.pda.estga.screens.createDesktopLoginViewModel
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed

@Composable
fun DesktopApp(vm: DesktopViewModel) {
    val destino by vm.destino.collectAsState()
    val rootError by vm.erro.collectAsState()
    val session by vm.apis.client.sessionStore.session.collectAsState()

    Surface(modifier = Modifier.fillMaxSize(), color = cor_fundo_feed) {
        key(vm, destino, session?.user?.id) {
            when (destino) {
                DestinoDesktop.Login -> {
                    val loginViewModel = remember(vm) {
                        createDesktopLoginViewModel(
                            auth = vm.apis.auth,
                            sessionStore = vm.apis.client.sessionStore,
                        )
                    }
                    DisposableEffect(loginViewModel) {
                        onDispose { loginViewModel.limpar() }
                    }
                    DesktopLoginScreen(
                        viewModel = loginViewModel,
                        externalError = rootError,
                        onClearExternalError = vm::limparErro,
                    )
                }

                DestinoDesktop.Entidade, DestinoDesktop.Gestor -> {
                    session?.user?.let { user ->
                        val initialScreen = when (destino) {
                            DestinoDesktop.Entidade -> DesktopScreen.ManagerMap()
                            else -> DesktopScreen.AdminIncidents
                        }
                        val owner = remember {
                            object : ViewModelStoreOwner {
                                override val viewModelStore = ViewModelStore()
                            }
                        }
                        DisposableEffect(owner) {
                            onDispose { owner.viewModelStore.clear() }
                        }
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                            DesktopRouter(
                                initialScreen = initialScreen,
                                user = user,
                                apis = vm.apis,
                                sessionStore = vm.apis.client.sessionStore,
                                onLogoutClick = vm::terminarSessao,
                            )
                        }
                    }
                }
            }
        }
    }
}
