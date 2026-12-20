package ocorrencias.grupo2.pda.estga

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import ocorrencias.grupo2.pda.estga.manager.*
import ocorrencias.grupo2.pda.estga.admin.*
import ocorrencias.grupo2.pda.estga.api.Apis
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.api.SessionStore
import ocorrencias.grupo2.pda.estga.contas.ContaPropriaSeccao
import ocorrencias.grupo2.pda.estga.incidents.ApiIncidentRepository
import ocorrencias.grupo2.pda.estga.navigation.DesktopNavigator
import ocorrencias.grupo2.pda.estga.navigation.DesktopScreen
import ocorrencias.grupo2.pda.estga.presentation.contas.ContaPropriaViewModel

@Composable
internal fun DesktopRouter(
    initialScreen: DesktopScreen,
    user: AuthUserResponse,
    apis: Apis,
    sessionStore: SessionStore,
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
                val managerIncidentsVm = remember(apis) {
                    DesktopManagerIncidentsViewModel(
                        incidentRepository = ApiIncidentRepository(apis.incidents),
                    )
                }
                DisposableEffect(managerIncidentsVm) {
                    onDispose { managerIncidentsVm.limpar() }
                }
                DesktopManagerIncidentsScreen(
                    viewModel = managerIncidentsVm,
                    photosApi = apis.photos,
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
                val contaPropriaVm = remember(user.id) {
                    ContaPropriaViewModel(
                        api = apis.auth,
                        sessionStore = sessionStore,
                        initialName = user.name,
                        initialEmail = user.email,
                    )
                }
                DisposableEffect(contaPropriaVm) {
                    onDispose { contaPropriaVm.limpar() }
                }
                DesktopManagerLayout(
                    entityName = "Gestor de Entidade",
                    selectedTab = null,
                    onTabSelected = { tab ->
                        when (tab) {
                            ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap)
                            ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
                            ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
                            ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
                        }
                    },
                    onLogoutClick = onLogoutClick,
                    onProfileClick = {},
                ) {
                    ContaPropriaSeccao(
                        vm = contaPropriaVm,
                        aoFechar = { navigator.goBack() },
                    )
                }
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
                val adminIncidentsVm = remember(apis) {
                    DesktopAdminIncidentsViewModel(
                        adminApi = apis.admin,
                        incidentsApi = apis.incidents,
                    )
                }
                DisposableEffect(adminIncidentsVm) {
                    onDispose { adminIncidentsVm.limpar() }
                }
                DesktopAdminIncidentsScreen(
                    viewModel = adminIncidentsVm,
                    photosApi = apis.photos,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                )
            }
            is DesktopScreen.AdminUsers -> {
                val adminUsersVm = remember(apis) {
                    DesktopAdminUsersViewModel(adminApi = apis.admin)
                }
                DisposableEffect(adminUsersVm) {
                    onDispose { adminUsersVm.limpar() }
                }
                DesktopAdminUsersScreen(
                    viewModel = adminUsersVm,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                )
            }
            is DesktopScreen.AdminCategories -> {
                val adminCategoriesVm = remember(apis) {
                    DesktopAdminCategoriesViewModel(adminApi = apis.admin)
                }
                DisposableEffect(adminCategoriesVm) {
                    onDispose { adminCategoriesVm.limpar() }
                }
                DesktopAdminCategoriesScreen(
                    viewModel = adminCategoriesVm,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                )
            }
            is DesktopScreen.AdminEntities -> {
                val adminEntitiesVm = remember(apis) {
                    DesktopAdminEntitiesViewModel(
                        adminApi = apis.admin,
                        geoApi = apis.geo,
                    )
                }
                DisposableEffect(adminEntitiesVm) {
                    onDispose { adminEntitiesVm.limpar() }
                }
                DesktopAdminEntitiesScreen(
                    viewModel = adminEntitiesVm,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                    onTeamClick = { entityId, entityName ->
                        navigator.navigateTo(DesktopScreen.AdminTeam(entityId, entityName))
                    },
                )
            }
            is DesktopScreen.AdminTeam -> {
                val adminTeamVm = remember(apis, screen.entityId) {
                    DesktopAdminTeamViewModel(
                        entityId = screen.entityId,
                        entityName = screen.entityName,
                        adminApi = apis.admin,
                    )
                }
                DisposableEffect(adminTeamVm) {
                    onDispose { adminTeamVm.limpar() }
                }
                DesktopAdminTeamScreen(
                    viewModel = adminTeamVm,
                    onBackToEntitiesClick = { navigator.navigateTo(DesktopScreen.AdminEntities) },
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                )
            }
            is DesktopScreen.AdminPlatformManagers -> {
                val adminPlatformManagersVm = remember(apis) {
                    DesktopAdminPlatformManagersViewModel(adminApi = apis.admin)
                }
                DisposableEffect(adminPlatformManagersVm) {
                    onDispose { adminPlatformManagersVm.limpar() }
                }
                DesktopAdminPlatformManagersScreen(
                    viewModel = adminPlatformManagersVm,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.AdminProfile) },
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                )
            }
            is DesktopScreen.AdminProfile -> {
                val contaPropriaVm = remember(user.id) {
                    ContaPropriaViewModel(
                        api = apis.auth,
                        sessionStore = sessionStore,
                        initialName = user.name,
                        initialEmail = user.email,
                    )
                }
                DisposableEffect(contaPropriaVm) {
                    onDispose { contaPropriaVm.limpar() }
                }
                DesktopAdminLayout(
                    selectedTab = null,
                    onTabSelected = { tab -> navigateToAdminTab(navigator, tab) },
                    onLogoutClick = onLogoutClick,
                    onProfileClick = {},
                ) {
                    ContaPropriaSeccao(
                        vm = contaPropriaVm,
                        aoFechar = { navigator.goBack() },
                    )
                }
            }
        }
    }
}

private fun navigateToAdminTab(navigator: DesktopNavigator, tab: AdminNavTab) {
    when (tab) {
        AdminNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.AdminIncidents)
        AdminNavTab.UTILIZADORES -> navigator.navigateTo(DesktopScreen.AdminUsers)
        AdminNavTab.CATEGORIAS -> navigator.navigateTo(DesktopScreen.AdminCategories)
        AdminNavTab.ENTIDADES -> navigator.navigateTo(DesktopScreen.AdminEntities)
        AdminNavTab.GESTORES_PLATAFORMA -> navigator.navigateTo(DesktopScreen.AdminPlatformManagers)
    }
}
