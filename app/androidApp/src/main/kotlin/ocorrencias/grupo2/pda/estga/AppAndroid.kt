package ocorrencias.grupo2.pda.estga

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.notifications.NotificationPermissionButton
import ocorrencias.grupo2.pda.estga.presentation.alerts.AlertAreasViewModel
import ocorrencias.grupo2.pda.estga.presentation.alerts.AlertsViewModel
import ocorrencias.grupo2.pda.estga.presentation.contas.ProfileViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.AppViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.DestinoApp
import ocorrencias.grupo2.pda.estga.screens.AddAreaScreen
import ocorrencias.grupo2.pda.estga.screens.AlertsScreen
import ocorrencias.grupo2.pda.estga.screens.AsMinhasScreen
import ocorrencias.grupo2.pda.estga.screens.ChangePasswordScreen
import ocorrencias.grupo2.pda.estga.screens.ConfiguredAreasScreen
import ocorrencias.grupo2.pda.estga.screens.CreateAccountScreen
import ocorrencias.grupo2.pda.estga.screens.createCreateAccountViewModel
import ocorrencias.grupo2.pda.estga.screens.DeleteAccountScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentDetailScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentResponseScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapViewModel
import ocorrencias.grupo2.pda.estga.screens.LoginScreen
import ocorrencias.grupo2.pda.estga.screens.createLoginViewModel
import ocorrencias.grupo2.pda.estga.screens.ProfileScreen
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentScreen
import ocorrencias.grupo2.pda.estga.technician.TechIncidentDetailScreen
import ocorrencias.grupo2.pda.estga.technician.TechMapScreen
import ocorrencias.grupo2.pda.estga.technician.TechResponseScreen
import ocorrencias.grupo2.pda.estga.technician.TechTasksScreen
import ocorrencias.grupo2.pda.estga.theme.AppTheme

@Composable
internal fun AppAndroid(raiz: RaizViewModel) {
    val vm = raiz.app
    val modelos = raiz.modelosDeEcra
    val destino by vm.destino.collectAsStateWithLifecycle()
    val erroRaiz by vm.erro.collectAsStateWithLifecycle()
    val erroAoSair by raiz.erroAoSair.collectAsStateWithLifecycle()
    modelos.selecionarDestino(destino)
    val sair = raiz::terminarSessao

    AppTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // A pilha pertence a esta instância da raiz e ao destino atual.
            key(vm, destino) {
                when (destino) {
                    DestinoApp.Login -> NavegacaoLogin(vm, modelos, erroRaiz)
                    DestinoApp.Publico -> NavegacaoPublica(raiz, sair)
                    DestinoApp.Tecnico -> NavegacaoTecnico(raiz, sair)
                }
            }
            if (erroAoSair) {
                AlertDialog(
                    onDismissRequest = raiz::fecharErroAoSair,
                    text = { Text("Não foi possível apagar a sessão do dispositivo.") },
                    confirmButton = {
                        TextButton(onClick = raiz::fecharErroAoSair) { Text("OK") }
                    },
                )
            }
        }
    }
}

@Composable
private fun NavegacaoLogin(vm: AppViewModel, modelos: ModelosDeEcra, erroRaiz: String?) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = "login") {
        composable("login") { entrada ->
            LoginScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    createLoginViewModel(vm.apis.auth, vm.apis.client.sessionStore)
                },
                externalError = erroRaiz,
                onClearExternalError = vm::limparErro,
                onNavigateToCreateAccount = { navController.navigate("createAccount") },
                onContinueAsGuest = vm::continuarComoVisitante,
            )
        }
        composable("createAccount") { entrada ->
            CreateAccountScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    createCreateAccountViewModel(vm.apis.auth, vm.apis.client.sessionStore)
                },
                onNavigateToLogin = { navController.popBackStack() },
                onContinueAsGuest = vm::continuarComoVisitante,
            )
        }
    }
}

@Composable
private fun NavegacaoPublica(raiz: RaizViewModel, sair: () -> Unit) {
    val vm = raiz.app
    val modelos = raiz.modelosDeEcra
    val sessao by vm.apis.client.sessionStore.session.collectAsStateWithLifecycle()
    val isAuthenticated = sessao != null
    val navController = rememberNavController()
    val handleReportClick: () -> Unit = {
        if (isAuthenticated) {
            navController.navigate("reportIncident")
        } else {
            sair()
        }
    }
    val handleTabSelected: (MainNavTab) -> Unit = { tab ->
        if (!isAuthenticated && tab != MainNavTab.OCORRENCIAS) {
            sair()
        } else {
            when (tab) {
                MainNavTab.OCORRENCIAS -> navController.navigate("incidentsFeed") {
                    popUpTo("incidentsFeed") { inclusive = false }
                    launchSingleTop = true
                }
                MainNavTab.AS_MINHAS -> navController.navigate("asMinhas") {
                    popUpTo("asMinhas") { inclusive = true }
                    launchSingleTop = true
                }
                MainNavTab.ALERTAS -> navController.navigate("alerts") {
                    popUpTo("alerts") { inclusive = true }
                    launchSingleTop = true
                }
                MainNavTab.PERFIL -> navController.navigate("profileGraph") {
                    popUpTo("profileGraph") { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }
    val createProfileViewModel: () -> ProfileViewModel = {
        ProfileViewModel(
            api = vm.apis.auth,
            sessionStore = vm.apis.client.sessionStore,
            onAccountDeleted = {
                withContext(Dispatchers.IO) { vm.terminarSessao() }
            },
        )
    }

    val createAlertAreasViewModel: () -> AlertAreasViewModel = {
        AlertAreasViewModel(vm.apis.alerts, vm.apis.geo, vm.apis.client.sessionStore)
    }

    NavHost(navController, startDestination = "feedGraph") {
        navigation(startDestination = "incidentsFeed", route = "feedGraph") {
            composable("incidentsFeed") { entrada ->
                val feedEntry = remember(entrada) { navController.getBackStackEntry("feedGraph") }
                IncidentsFeedScreen(
                    viewModel = modeloDeEcra(modelos, feedEntry) { raiz.criarFeedViewModel() },
                    isAuthenticated = isAuthenticated,
                    onLoginClick = sair,
                    onMapClick = { navController.navigate("incidentsMap") },
                    onIncidentClick = { incident ->
                        navController.navigate("incidentDetail?$ARG_OCORRENCIA=${incident.id}")
                    },
                    onReportClick = handleReportClick,
                    onTabSelected = handleTabSelected,
                )
            }
            composable(
                route = "incidentsMap?$ARG_OCORRENCIA={$ARG_OCORRENCIA}&$ARG_LAT={$ARG_LAT}&$ARG_LON={$ARG_LON}",
                arguments = argumentosMapa,
            ) { entrada ->
                val feedEntry = remember(entrada) { navController.getBackStackEntry("feedGraph") }
                val focusedId = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
                val focusedLat = entrada.arguments?.getString(ARG_LAT)?.toDoubleOrNull()
                val focusedLon = entrada.arguments?.getString(ARG_LON)?.toDoubleOrNull()
                val hasFocus = focusedLat != null && focusedLon != null
                IncidentsMapScreen(
                    feedViewModel = modeloDeEcra(modelos, feedEntry) { raiz.criarFeedViewModel() },
                    mapViewModel = modeloDeEcra(modelos, entrada) {
                        IncidentsMapViewModel(
                            tilesApi = vm.apis.tiles,
                            initialLat = focusedLat ?: IncidentsMapViewModel.DEFAULT_LAT,
                            initialLon = focusedLon ?: IncidentsMapViewModel.DEFAULT_LON,
                            initialZoom = if (hasFocus) IncidentsMapViewModel.FOCUSED_ZOOM else IncidentsMapViewModel.DEFAULT_ZOOM,
                            focusedIncidentId = focusedId,
                            focusedLat = focusedLat,
                            focusedLon = focusedLon,
                        )
                    },
                    isAuthenticated = isAuthenticated,
                    onLoginClick = sair,
                    onListClick = {
                        navController.navigate("incidentsFeed") {
                            popUpTo("incidentsFeed") { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onIncidentClick = { incidentId -> navController.navigate("incidentDetail?$ARG_OCORRENCIA=$incidentId") },
                    onReportClick = handleReportClick,
                    onTabSelected = handleTabSelected,
                )
            }
        }
        composable("reportIncident") { entrada ->
            ReportIncidentScreen(
                viewModel = modeloDeEcra(modelos, entrada) { raiz.criarReportIncidentViewModel() },
                onBackClick = { navController.popBackStack() },
                onReportSubmitted = { navController.popBackStack() },
            )
        }
        composable("alerts") { entrada ->
            AlertsScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    AlertsViewModel(vm.apis.alerts, vm.apis.client.sessionStore)
                },
                onSettingsClick = { navController.navigate("alertAreasGraph") { launchSingleTop = true } },
                // Um segundo toque, já em transição, não marca nem abre outra ocorrência.
                canOpen = { entrada.lifecycle.currentState == Lifecycle.State.RESUMED },
                onOpenIncident = { id ->
                    navController.navigate("incidentDetail?$ARG_OCORRENCIA=$id") { launchSingleTop = true }
                },
                onTabSelected = handleTabSelected,
            )
        }
        navigation(startDestination = "configuredAreas", route = "alertAreasGraph") {
            composable("configuredAreas") { entrada ->
                val areasEntry = remember(entrada) { navController.getBackStackEntry("alertAreasGraph") }
                val areasViewModel = modeloDeEcra(modelos, areasEntry, createAlertAreasViewModel)
                ConfiguredAreasScreen(
                    viewModel = areasViewModel,
                    onBackClick = { navController.popBackStack() },
                    onAddAreaClick = {
                        // Antes de navegar: num LaunchedEffect, rodar o ecrã apagava a seleção.
                        areasViewModel.startNewArea()
                        navController.navigate("addArea") { launchSingleTop = true }
                    },
                    onTabSelected = handleTabSelected,
                    notificationAction = { if (sessao != null) NotificationPermissionButton() },
                )
            }
            composable("addArea") { entrada ->
                val areasEntry = remember(entrada) { navController.getBackStackEntry("alertAreasGraph") }
                AddAreaScreen(
                    viewModel = modeloDeEcra(modelos, areasEntry, createAlertAreasViewModel),
                    onBackClick = { navController.popBackStack() },
                    onAreaSaved = { navController.popBackStack() },
                    onTabSelected = handleTabSelected,
                )
            }
        }
        composable("asMinhas") { entrada ->
            AsMinhasScreen(
                viewModel = modeloDeEcra(modelos, entrada) { raiz.criarMyIncidentsViewModel() },
                onIncidentClick = { incident ->
                    navController.navigate("incidentDetail?$ARG_OCORRENCIA=${incident.id}")
                },
                onReportClick = handleReportClick,
                onTabSelected = handleTabSelected,
            )
        }
        composable("incidentDetail?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", arguments = argumentoOcorrencia) { entrada ->
            val id = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
            IncidentDetailScreen(
                viewModel = modeloDeEcra(modelos, entrada) { raiz.criarIncidentDetailViewModel(id) },
                photosApi = vm.apis.photos,
                onBackClick = { navController.popBackStack() },
                onViewOnMapClick = { incidentId, lat, lon ->
                    navController.navigate("incidentsMap?$ARG_OCORRENCIA=$incidentId&$ARG_LAT=$lat&$ARG_LON=$lon")
                },
                onResponsesClick = {
                    navController.navigate("incidentResponse?$ARG_OCORRENCIA=$id") { launchSingleTop = true }
                },
                onEditClick = {
                    navController.navigate("editIncident?$ARG_OCORRENCIA=$it") { launchSingleTop = true }
                },
            )
        }
        composable("editIncident?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", arguments = argumentoOcorrencia) { entrada ->
            val id = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
            if (id == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            val detalheEntry = remember(entrada) {
                navController.getBackStackEntry("incidentDetail?$ARG_OCORRENCIA=$id")
            }
            val detalhe = modeloDeEcra(modelos, detalheEntry) { raiz.criarIncidentDetailViewModel(id) }
            val feedEntry = remember(entrada) { navController.getBackStackEntry("feedGraph") }
            val feed = modeloDeEcra(modelos, feedEntry) { raiz.criarFeedViewModel() }
            // Só está na pilha quando se veio de "As minhas".
            val minhasEntry = remember(entrada) { runCatching { navController.getBackStackEntry("asMinhas") }.getOrNull() }
            val minhas = minhasEntry?.let { modeloDeEcra(modelos, it) { raiz.criarMyIncidentsViewModel() } }
            ReportIncidentScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    raiz.criarEditIncidentViewModel(id) {
                        detalhe.reload()
                        feed.refresh()
                        minhas?.reload()
                    }
                },
                onBackClick = { navController.popBackStack() },
                // Só a rota do formulário: se a resposta chegar depois de já se ter saído, o detalhe fica.
                onReportSubmitted = {
                    navController.popBackStack("editIncident?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", inclusive = true)
                },
            )
        }
        composable("incidentResponse?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", arguments = argumentoOcorrencia) { entrada ->
            val id = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
            if (id == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            // Pela rota preenchida: é o mesmo ViewModel do detalhe, sem novo pedido.
            val detalheEntry = remember(entrada) {
                navController.getBackStackEntry("incidentDetail?$ARG_OCORRENCIA=$id")
            }
            IncidentResponseScreen(
                viewModel = modeloDeEcra(modelos, detalheEntry) { raiz.criarIncidentDetailViewModel(id) },
                photosApi = vm.apis.photos,
                onBackClick = { navController.popBackStack() },
            )
        }
        navigation(startDestination = "perfil", route = "profileGraph") {
            composable("perfil") { entrada ->
                val profileEntry = remember(entrada) { navController.getBackStackEntry("profileGraph") }
                ProfileScreen(
                    viewModel = modeloDeEcra(modelos, profileEntry, createProfileViewModel),
                    onChangePasswordClick = { navController.navigate("changePassword") },
                    onLogoutClick = sair,
                    onDeleteAccountClick = { navController.navigate("deleteAccount") },
                    onTabSelected = handleTabSelected,
                )
            }
            composable("changePassword") { entrada ->
                val profileEntry = remember(entrada) { navController.getBackStackEntry("profileGraph") }
                ChangePasswordScreen(
                    viewModel = modeloDeEcra(modelos, profileEntry, createProfileViewModel),
                    onBackClick = { navController.popBackStack() },
                    onPasswordChanged = { navController.popBackStack() },
                    onTabSelected = handleTabSelected,
                )
            }
            composable("deleteAccount") { entrada ->
                val profileEntry = remember(entrada) { navController.getBackStackEntry("profileGraph") }
                DeleteAccountScreen(
                    viewModel = modeloDeEcra(modelos, profileEntry, createProfileViewModel),
                    onCancelClick = { navController.popBackStack() },
                    onTabSelected = handleTabSelected,
                )
            }
        }
    }
    AbrirOcorrenciaPendente(raiz, navController, "incidentDetail")
}

@Composable
private fun NavegacaoTecnico(raiz: RaizViewModel, sair: () -> Unit) {
    val vm = raiz.app
    val modelos = raiz.modelosDeEcra
    val sessao by vm.apis.client.sessionStore.session.collectAsStateWithLifecycle()
    val techName = sessao?.user?.name.orEmpty()
    val navController = rememberNavController()
    NavHost(navController, startDestination = "techGraph") {
        navigation(startDestination = "techTasks", route = "techGraph") {
            composable("techTasks") { entrada ->
                val techEntry = remember(entrada) { navController.getBackStackEntry("techGraph") }
                TechTasksScreen(
                    viewModel = modeloDeEcra(modelos, techEntry) { raiz.criarTechnicianTasksViewModel() },
                    techName = techName,
                    onLogoutClick = sair,
                    onIncidentClick = { navController.navigate("techDetail?$ARG_OCORRENCIA=$it") },
                    onMapTabClick = { navController.navigate("techMap") { launchSingleTop = true } },
                )
            }
            composable(
                route = "techMap?$ARG_OCORRENCIA={$ARG_OCORRENCIA}&$ARG_LAT={$ARG_LAT}&$ARG_LON={$ARG_LON}",
                arguments = argumentosMapa,
            ) { entrada ->
                val techEntry = remember(entrada) { navController.getBackStackEntry("techGraph") }
                val focusedId = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
                val focusedLat = entrada.arguments?.getString(ARG_LAT)?.toDoubleOrNull()
                val focusedLon = entrada.arguments?.getString(ARG_LON)?.toDoubleOrNull()
                val hasFocus = focusedLat != null && focusedLon != null
                TechMapScreen(
                    feedViewModel = modeloDeEcra(modelos, techEntry) { raiz.criarTechnicianTasksViewModel() },
                    mapViewModel = modeloDeEcra(modelos, entrada) {
                        IncidentsMapViewModel(
                            tilesApi = vm.apis.tiles,
                            initialLat = focusedLat ?: IncidentsMapViewModel.DEFAULT_LAT,
                            initialLon = focusedLon ?: IncidentsMapViewModel.DEFAULT_LON,
                            initialZoom = if (hasFocus) IncidentsMapViewModel.FOCUSED_ZOOM else IncidentsMapViewModel.DEFAULT_ZOOM,
                            focusedIncidentId = focusedId,
                            focusedLat = focusedLat,
                            focusedLon = focusedLon,
                        )
                    },
                    techName = techName,
                    onLogoutClick = sair,
                    onTasksTabClick = { navController.popBackStack("techTasks", inclusive = false) },
                    onIncidentClick = { navController.navigate("techDetail?$ARG_OCORRENCIA=$it") },
                )
            }
            composable("techDetail?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", arguments = argumentoOcorrencia) { entrada ->
                val techEntry = remember(entrada) { navController.getBackStackEntry("techGraph") }
                val tarefas = modeloDeEcra(modelos, techEntry) { raiz.criarTechnicianTasksViewModel() }
                val id = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
                TechIncidentDetailScreen(
                    viewModel = modeloDeEcra(modelos, entrada) {
                        raiz.criarTechnicianIncidentViewModel(id, tarefas::refresh)
                    },
                    photosApi = vm.apis.photos,
                    onBackClick = { navController.popBackStack() },
                    onReplyClick = {
                        navController.navigate("techResponse?$ARG_OCORRENCIA=$id") { launchSingleTop = true }
                    },
                    onViewOnMapClick = { incidentId, lat, lon ->
                        navController.navigate("techMap?$ARG_OCORRENCIA=$incidentId&$ARG_LAT=$lat&$ARG_LON=$lon")
                    },
                )
            }
            composable("techResponse?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", arguments = argumentoOcorrencia) { entrada ->
                val id = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
                if (id == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                    return@composable
                }
                val techEntry = remember(entrada) { navController.getBackStackEntry("techGraph") }
                val tarefas = modeloDeEcra(modelos, techEntry) { raiz.criarTechnicianTasksViewModel() }
                // Pela rota preenchida: pode haver o detalhe de outra ocorrência no topo da pilha.
                val detalheEntry = remember(entrada) {
                    navController.getBackStackEntry("techDetail?$ARG_OCORRENCIA=$id")
                }
                val detalhe = modeloDeEcra(modelos, detalheEntry) {
                    raiz.criarTechnicianIncidentViewModel(id, tarefas::refresh)
                }
                TechResponseScreen(
                    viewModel = modeloDeEcra(modelos, entrada) { raiz.criarTechResponseViewModel(id) },
                    techName = techName,
                    onBackClick = { navController.popBackStack() },
                    onSubmitted = { guardada ->
                        if (guardada) detalhe.onResponseSaved() else detalhe.onResponseSent()
                        navController.popBackStack()
                    },
                )
            }
        }
    }
    AbrirOcorrenciaPendente(raiz, navController, "techDetail")
}

private const val ARG_OCORRENCIA = "ocorrenciaId"
private const val ARG_LAT = "lat"
private const val ARG_LON = "lon"

private val argumentoOcorrencia = listOf(navArgument(ARG_OCORRENCIA) {
    type = NavType.IntType
    defaultValue = 0
})

private val argumentosMapa = listOf(
    navArgument(ARG_OCORRENCIA) {
        type = NavType.IntType
        defaultValue = 0
    },
    navArgument(ARG_LAT) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
    navArgument(ARG_LON) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
)

@Composable
private fun AbrirOcorrenciaPendente(raiz: RaizViewModel, navController: NavHostController, rota: String) {
    val pendente by raiz.ocorrenciaPendente.collectAsStateWithLifecycle()
    LaunchedEffect(pendente) {
        val id = pendente ?: return@LaunchedEffect
        val atual = navController.currentBackStackEntry
        if (atual?.destination?.route != "$rota?$ARG_OCORRENCIA={$ARG_OCORRENCIA}" ||
            atual.arguments?.getInt(ARG_OCORRENCIA) != id
        ) {
            navController.navigate("$rota?$ARG_OCORRENCIA=$id")
        }
        raiz.consumirOcorrencia(id)
    }
}
