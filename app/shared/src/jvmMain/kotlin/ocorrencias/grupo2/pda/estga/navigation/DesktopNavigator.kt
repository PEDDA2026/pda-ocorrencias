package ocorrencias.grupo2.pda.estga.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class DesktopScreen {
    // Gestor
    object ManagerIncidents : DesktopScreen()
    data class ManagerMap(
        val focusIncidentId: Int? = null,
        val focusLat: Double? = null,
        val focusLon: Double? = null,
    ) : DesktopScreen()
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

val LocalDesktopNavigator = staticCompositionLocalOf<DesktopNavigator?> { null }

class DesktopNavigator(initialScreen: DesktopScreen) {
    private val history = mutableListOf(initialScreen)
    private var currentIndex = 0

    private val _currentScreen = MutableStateFlow(initialScreen)
    val currentScreen: StateFlow<DesktopScreen> = _currentScreen.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    fun navigateTo(screen: DesktopScreen) {
        if (history[currentIndex] == screen) return
        while (history.size > currentIndex + 1) {
            history.removeAt(history.lastIndex)
        }
        history.add(screen)
        currentIndex = history.lastIndex
        syncState()
    }

    fun goBack() {
        if (currentIndex > 0) {
            currentIndex--
            syncState()
        }
    }

    fun goForward() {
        if (currentIndex < history.lastIndex) {
            currentIndex++
            syncState()
        }
    }

    private fun syncState() {
        _currentScreen.value = history[currentIndex]
        _canGoBack.value = currentIndex > 0
        _canGoForward.value = currentIndex < history.lastIndex
    }
}
