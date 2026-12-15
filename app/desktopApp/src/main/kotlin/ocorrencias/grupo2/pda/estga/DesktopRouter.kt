package ocorrencias.grupo2.pda.estga

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import ocorrencias.grupo2.pda.estga.manager.*
import ocorrencias.grupo2.pda.estga.navigation.DesktopNavigator
import ocorrencias.grupo2.pda.estga.navigation.DesktopScreen
import ocorrencias.grupo2.pda.estga.screens.DesktopLoginScreen
import ocorrencias.grupo2.pda.estga.screens.DesktopLoginViewModel

@Composable
fun DesktopRouter() {
    val navigator = remember { DesktopNavigator() }
    val currentScreen by navigator.currentScreen.collectAsState()

    Crossfade(targetState = currentScreen) { screen ->
        when (screen) {
            is DesktopScreen.Login -> {
                val loginVm = DesktopLoginViewModel(
                    onLoginSuccess = { navigator.navigateTo(DesktopScreen.ManagerMap) }
                )
                DesktopLoginScreen(viewModel = loginVm)
            }
            is DesktopScreen.ManagerMap -> {
                DesktopManagerMapScreen(
                    onLogoutClick = { navigator.navigateTo(DesktopScreen.Login) },
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap)
                            ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
                            ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
                            ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
                        }
                    }
                )
            }
            is DesktopScreen.ManagerIncidents -> {
                DesktopManagerIncidentsScreen(
                    onLogoutClick = { navigator.navigateTo(DesktopScreen.Login) },
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap)
                            ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
                            ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
                            ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
                        }
                    }
                )
            }
            is DesktopScreen.ManagerProfile -> {
                DesktopManagerProfileScreen(
                    onLogoutClick = { navigator.navigateTo(DesktopScreen.Login) },
                    onTabSelected = { tab ->
                        when(tab) {
                            ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap)
                            ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
                            ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
                            ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
                        }
                    }
                )
            }
            is DesktopScreen.ManagerTechnicians -> {
                DesktopManagerTechniciansScreen(
                    onLogoutClick = { navigator.navigateTo(DesktopScreen.Login) },
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap)
                            ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
                            ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
                            ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
                        }
                    }
                )
            }
            is DesktopScreen.ManagerGestores -> {
                DesktopManagerGestoresScreen(
                    onLogoutClick = { navigator.navigateTo(DesktopScreen.Login) },
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap)
                            ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
                            ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
                            ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
                        }
                    }
                )
            }
            else -> {
                // Placeholder fallback
                DesktopManagerMapScreen(
                    onLogoutClick = { navigator.navigateTo(DesktopScreen.Login) },
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { navigator.navigateTo(DesktopScreen.ManagerMap) }
                )
            }
        }
    }
}
