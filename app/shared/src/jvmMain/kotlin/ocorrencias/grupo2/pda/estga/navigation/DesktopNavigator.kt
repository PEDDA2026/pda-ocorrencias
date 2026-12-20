package ocorrencias.grupo2.pda.estga.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class DesktopScreen {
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
    data class AdminTeam(val entityId: Int, val entityName: String) : DesktopScreen()
    object AdminPlatformManagers : DesktopScreen()
    object AdminProfile : DesktopScreen()
}

class DesktopNavigator(initialScreen: DesktopScreen) {
    private val _currentScreen = MutableStateFlow(initialScreen)
    val currentScreen: StateFlow<DesktopScreen> = _currentScreen.asStateFlow()
    private var previousScreen: DesktopScreen = initialScreen

    fun navigateTo(screen: DesktopScreen) {
        val current = _currentScreen.value
        if (current != screen && current != DesktopScreen.ManagerProfile && current != DesktopScreen.AdminProfile) {
            previousScreen = current
        }
        _currentScreen.value = screen
    }

    fun goBack() {
        _currentScreen.value = previousScreen
    }
}
