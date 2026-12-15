package ocorrencias.grupo2.pda.estga

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import ocorrencias.grupo2.pda.estga.manager.*
import ocorrencias.grupo2.pda.estga.admin.*
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.navigation.DesktopNavigator
import ocorrencias.grupo2.pda.estga.navigation.DesktopScreen

@Composable
internal fun DesktopRouter(
    initialScreen: DesktopScreen,
    user: AuthUserResponse,
    onLogoutClick: () -> Unit,
) {
    val navigator = remember(initialScreen) { DesktopNavigator(initialScreen) }
    val currentScreen by navigator.currentScreen.collectAsState()

    Crossfade(targetState = currentScreen) { screen ->
        when (screen) {
            is DesktopScreen.ManagerMap -> {
                DesktopManagerMapScreen(
                    onLogoutClick = onLogoutClick,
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
                    onLogoutClick = onLogoutClick,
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
                    viewModel = remember(user) { DesktopManagerProfileViewModel(user.name, user.email) },
                    onLogoutClick = onLogoutClick,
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
                    onLogoutClick = onLogoutClick,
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
                    onLogoutClick = onLogoutClick,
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
            is DesktopScreen.AdminIncidents -> {
                DesktopAdminIncidentsScreen(
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    }
                )
            }
            is DesktopScreen.AdminUsers -> {
                DesktopAdminUsersScreen(
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    }
                )
            }
            is DesktopScreen.AdminCategories -> {
                DesktopAdminCategoriesScreen(
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    }
                )
            }
            is DesktopScreen.AdminEntities -> {
                DesktopAdminEntitiesScreen(
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    },
                    onTeamClick = { navigator.navigateTo(DesktopScreen.AdminTeam) }
                )
            }
            is DesktopScreen.AdminTeam -> {
                DesktopAdminTeamScreen(
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    }
                )
            }
            is DesktopScreen.AdminPlatformManagers -> {
                DesktopAdminPlatformManagersScreen(
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    }
                )
            }
            is DesktopScreen.AdminProfile -> {
                DesktopAdminProfileScreen(
                    viewModel = remember(user) { DesktopAdminProfileViewModel(user.name, user.email) },
                    onLogoutClick = onLogoutClick,
                    onProfileClick = {},
                    onTabSelected = { tab ->
                        when(tab) {
                            AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
                            AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
                            AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
                            AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
                            AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
                        }
                    },
                    onGoBackClick = { navigator.navigateTo(DesktopScreen.AdminIncidents) }
                )
            }
        }
    }
}
