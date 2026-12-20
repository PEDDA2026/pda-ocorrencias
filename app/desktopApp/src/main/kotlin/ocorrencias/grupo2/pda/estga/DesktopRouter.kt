package ocorrencias.grupo2.pda.estga

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import ocorrencias.grupo2.pda.estga.navigation.DesktopNavigator
import ocorrencias.grupo2.pda.estga.navigation.DesktopScreen
import ocorrencias.grupo2.pda.estga.navigation.LocalDesktopNavigator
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
    val managerHeaderTitle = user.name.ifBlank { "Gestor de Entidade" }

    CompositionLocalProvider(LocalDesktopNavigator provides navigator) {
        Crossfade(targetState = currentScreen) { screen ->
            when (screen) {
                is DesktopScreen.ManagerMap -> {
                    val managerMapVm = remember(
                        apis,
                        managerHeaderTitle,
                        screen.focusIncidentId,
                        screen.focusLat,
                        screen.focusLon,
                    ) {
                        DesktopManagerMapViewModel(
                            incidentsApi = apis.incidents,
                            entityApi = apis.entity,
                            tilesApi = apis.tiles,
                            entityName = managerHeaderTitle,
                            focusedIncidentId = screen.focusIncidentId,
                            initialLat = screen.focusLat,
                            initialLon = screen.focusLon,
                        )
                    }
                DisposableEffect(managerMapVm) {
                    onDispose { managerMapVm.limpar() }
                }
                DesktopManagerMapScreen(
                    viewModel = managerMapVm,
                    photosApi = apis.photos,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab -> navigateToManagerTab(navigator, tab) },
                )
            }
            is DesktopScreen.ManagerIncidents -> {
                val managerIncidentsVm = remember(apis, managerHeaderTitle) {
                    DesktopManagerIncidentsViewModel(
                        incidentsApi = apis.incidents,
                        entityApi = apis.entity,
                        statesApi = apis.states,
                        entityName = managerHeaderTitle,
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
                    onTabSelected = { tab -> navigateToManagerTab(navigator, tab) },
                    onViewOnMapClick = { incidentId, lat, lon ->
                        navigator.navigateTo(
                            DesktopScreen.ManagerMap(
                                focusIncidentId = incidentId,
                                focusLat = lat,
                                focusLon = lon,
                            ),
                        )
                    },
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
                    entityName = managerHeaderTitle,
                    selectedTab = null,
                    onTabSelected = { tab -> navigateToManagerTab(navigator, tab) },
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
                val managerTechniciansVm = remember(apis, managerHeaderTitle) {
                    DesktopManagerTechniciansViewModel(
                        entityApi = apis.entity,
                        incidentsApi = apis.incidents,
                        entityName = managerHeaderTitle,
                    )
                }
                DisposableEffect(managerTechniciansVm) {
                    onDispose { managerTechniciansVm.limpar() }
                }
                DesktopManagerTechniciansScreen(
                    viewModel = managerTechniciansVm,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab -> navigateToManagerTab(navigator, tab) },
                )
            }
            is DesktopScreen.ManagerGestores -> {
                val managerGestoresVm = remember(apis, managerHeaderTitle) {
                    DesktopManagerGestoresViewModel(
                        entityApi = apis.entity,
                        entityName = managerHeaderTitle,
                    )
                }
                DisposableEffect(managerGestoresVm) {
                    onDispose { managerGestoresVm.limpar() }
                }
                DesktopManagerGestoresScreen(
                    viewModel = managerGestoresVm,
                    onLogoutClick = onLogoutClick,
                    onProfileClick = { navigator.navigateTo(DesktopScreen.ManagerProfile) },
                    onTabSelected = { tab -> navigateToManagerTab(navigator, tab) },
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

private fun navigateToManagerTab(navigator: DesktopNavigator, tab: ManagerNavTab) {
    when (tab) {
        ManagerNavTab.OCORRENCIAS -> navigator.navigateTo(DesktopScreen.ManagerIncidents)
        ManagerNavTab.MAPA -> navigator.navigateTo(DesktopScreen.ManagerMap())
        ManagerNavTab.TECNICOS -> navigator.navigateTo(DesktopScreen.ManagerTechnicians)
        ManagerNavTab.GESTORES -> navigator.navigateTo(DesktopScreen.ManagerGestores)
    }
}
