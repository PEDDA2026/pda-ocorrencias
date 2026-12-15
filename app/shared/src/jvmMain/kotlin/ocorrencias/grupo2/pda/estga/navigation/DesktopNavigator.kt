package ocorrencias.grupo2.pda.estga.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class DesktopScreen {
    object Login : DesktopScreen()

    // Gestor
    object ManagerIncidents : DesktopScreen()
    object ManagerMap : DesktopScreen()
    object ManagerTechnicians : DesktopScreen()
    object ManagerGestores : DesktopScreen()
    object ManagerProfile : DesktopScreen() // Edição de conta
    
    // Admin (Gestor Plataforma)
    object AdminIncidents : DesktopScreen()
    object AdminUsers : DesktopScreen()
    object AdminCategories : DesktopScreen()
    object AdminEntities : DesktopScreen()
    object AdminTeam : DesktopScreen()
    object AdminPlatformManagers : DesktopScreen()
    object AdminProfile : DesktopScreen()
}

class DesktopNavigator {
    private val _currentScreen = MutableStateFlow<DesktopScreen>(DesktopScreen.Login)
    val currentScreen: StateFlow<DesktopScreen> = _currentScreen.asStateFlow()

    fun navigateTo(screen: DesktopScreen) {
        _currentScreen.value = screen
    }
}
