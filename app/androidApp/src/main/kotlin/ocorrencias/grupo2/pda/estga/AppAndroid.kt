package ocorrencias.grupo2.pda.estga

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import ocorrencias.grupo2.pda.estga.incidents.ApiIncidentRepository
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.notifications.NotificationPermissionButton
import ocorrencias.grupo2.pda.estga.presentation.contas.ProfileViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.AppViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.DestinoApp
import ocorrencias.grupo2.pda.estga.screens.AddAreaScreen
import ocorrencias.grupo2.pda.estga.screens.AlertsScreen
import ocorrencias.grupo2.pda.estga.screens.AlertsViewModel
import ocorrencias.grupo2.pda.estga.screens.AsMinhasScreen
import ocorrencias.grupo2.pda.estga.screens.AsMinhasViewModel
import ocorrencias.grupo2.pda.estga.screens.ChangePasswordScreen
import ocorrencias.grupo2.pda.estga.screens.ConfiguredAreasScreen
import ocorrencias.grupo2.pda.estga.screens.CreateAccountScreen
import ocorrencias.grupo2.pda.estga.screens.createCreateAccountViewModel
import ocorrencias.grupo2.pda.estga.screens.DeleteAccountScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentDetailScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentResponseScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentResponseViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapViewModel
import ocorrencias.grupo2.pda.estga.screens.LoginScreen
import ocorrencias.grupo2.pda.estga.screens.createLoginViewModel
import ocorrencias.grupo2.pda.estga.screens.ProfileScreen
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentScreen
import ocorrencias.grupo2.pda.estga.technician.TechIncidentDetailScreen
import ocorrencias.grupo2.pda.estga.technician.TechMapScreen
import ocorrencias.grupo2.pda.estga.technician.TechResponseScreen
import ocorrencias.grupo2.pda.estga.technician.TechResponseViewModel
import ocorrencias.grupo2.pda.estga.technician.TechTasksScreen
import ocorrencias.grupo2.pda.estga.technician.TechnicianViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme

@Composable
internal fun AppAndroid(raiz: RaizViewModel) {
    val vm = raiz.app
    val modelos = raiz.modelosDeEcra
    val destino by vm.destino.collectAsStateWithLifecycle()
    val erroAoSair by raiz.erroAoSair.collectAsStateWithLifecycle()
    modelos.selecionarDestino(destino)
    val sair = raiz::terminarSessao

    AppTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // A pilha pertence a esta instância da raiz e ao destino atual.
            key(vm, destino) {
                when (destino) {
                    DestinoApp.Login -> NavegacaoLogin(vm, modelos)
                    DestinoApp.Publico -> NavegacaoPublica(raiz, sair)
                    DestinoApp.Tecnico -> NavegacaoTecnico(raiz, sair)
                    DestinoApp.SoDesktop -> Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Esta conta usa a aplicação desktop.")
                        Button(onClick = sair) { Text("Terminar sessão") }
                    }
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
private fun NavegacaoLogin(vm: AppViewModel, modelos: ModelosDeEcra) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = "login") {
        composable("login") { entrada ->
            LoginScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    createLoginViewModel(vm.apis.auth, vm.apis.client.sessionStore)
                },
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
    val estados = remember(vm) { ApiStateRepository(vm.apis.states) }
    val ocorrencias = remember(vm) { ApiIncidentRepository(vm.apis.incidents) }
    val navController = rememberNavController()
    val handleTabSelected: (MainNavTab) -> Unit = { tab ->
        when (tab) {
            MainNavTab.OCORRENCIAS -> navController.navigate("incidentsFeed") {
                popUpTo("incidentsFeed") { inclusive = true }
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
    val createProfileViewModel: () -> ProfileViewModel = {
        ProfileViewModel(
            api = vm.apis.auth,
            sessionStore = vm.apis.client.sessionStore,
            onAccountDeleted = {
                withContext(Dispatchers.IO) { vm.terminarSessao() }
            },
        )
    }

    NavHost(navController, startDestination = "incidentsFeed") {
        composable("incidentsFeed") { entrada ->
            IncidentsFeedScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    IncidentsFeedViewModel(
                        stateRepository = estados,
                        incidentRepository = ocorrencias,
                    )
                },
                onMapClick = { navController.navigate("incidentsMap") },
                onIncidentClick = { incident ->
                    navController.navigate("incidentDetail?$ARG_OCORRENCIA=${incident.id}")
                },
                onReportClick = { navController.navigate("reportIncident") },
                onTabSelected = handleTabSelected,
            )
        }
        composable(
            route = "incidentsMap?$ARG_OCORRENCIA={$ARG_OCORRENCIA}&$ARG_LAT={$ARG_LAT}&$ARG_LON={$ARG_LON}",
            arguments = argumentosMapa,
        ) { entrada ->
            val focusedId = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 }
            val focusedLat = entrada.arguments?.getString(ARG_LAT)?.toDoubleOrNull()
            val focusedLon = entrada.arguments?.getString(ARG_LON)?.toDoubleOrNull()
            val hasFocus = focusedLat != null && focusedLon != null
            IncidentsMapScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    IncidentsMapViewModel(
                        stateRepository = estados,
                        incidentRepository = ocorrencias,
                        tilesApi = vm.apis.tiles,
                        initialLat = focusedLat ?: IncidentsMapViewModel.DEFAULT_LAT,
                        initialLon = focusedLon ?: IncidentsMapViewModel.DEFAULT_LON,
                        initialZoom = if (hasFocus) IncidentsMapViewModel.FOCUSED_ZOOM else IncidentsMapViewModel.DEFAULT_ZOOM,
                        focusedIncidentId = focusedId,
                    )
                },
                onListClick = { navController.popBackStack() },
                onIncidentClick = { incidentId -> navController.navigate("incidentDetail?$ARG_OCORRENCIA=$incidentId") },
                onReportClick = { navController.navigate("reportIncident") },
                onTabSelected = handleTabSelected,
            )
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
                viewModel = modeloDeEcra(modelos, entrada) { AlertsViewModel(geoApi = vm.apis.geo) },
                onSettingsClick = { navController.navigate("configuredAreas") },
                onAlertClick = { navController.navigate("incidentDetail") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("configuredAreas") { entrada ->
            val sessao by vm.apis.client.sessionStore.session.collectAsStateWithLifecycle()
            ConfiguredAreasScreen(
                viewModel = modeloDeEcra(modelos, entrada) { AlertsViewModel(geoApi = vm.apis.geo) },
                onBackClick = { navController.popBackStack() },
                onAddAreaClick = { navController.navigate("addArea") },
                onTabSelected = handleTabSelected,
                notificationAction = { if (sessao != null) NotificationPermissionButton() },
            )
        }
        composable("addArea") { entrada ->
            AddAreaScreen(
                viewModel = modeloDeEcra(modelos, entrada) { AlertsViewModel(geoApi = vm.apis.geo) },
                onBackClick = { navController.popBackStack() },
                onAreaSaved = { navController.popBackStack() },
                onTabSelected = handleTabSelected,
            )
        }
        composable("asMinhas") { entrada ->
            AsMinhasScreen(
                viewModel = modeloDeEcra(modelos, entrada) {
                    AsMinhasViewModel(
                        stateRepository = estados,
                        incidentRepository = ocorrencias,
                    )
                },
                onIncidentClick = { incident ->
                    navController.navigate("incidentDetail?$ARG_OCORRENCIA=${incident.id}")
                },
                onReportClick = { navController.navigate("reportIncident") },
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
                onResponsesClick = { navController.navigate("incidentResponse") },
            )
        }
        composable("incidentResponse") { entrada ->
            IncidentResponseScreen(
                viewModel = modeloDeEcra(modelos, entrada) { IncidentResponseViewModel() },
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
    val navController = rememberNavController()
    NavHost(navController, startDestination = "techTasks") {
        composable("techTasks") { entrada ->
            TechTasksScreen(
                viewModel = modeloDeEcra(modelos, entrada) { TechnicianViewModel() },
                onLogoutClick = sair,
                onIncidentClick = { navController.navigate("techDetail") },
                onMapTabClick = { navController.navigate("techMap") },
            )
        }
        composable("techMap") { entrada ->
            TechMapScreen(
                viewModel = modeloDeEcra(modelos, entrada) { TechnicianViewModel() },
                onLogoutClick = sair,
                onTasksTabClick = { navController.popBackStack("techTasks", inclusive = false) },
                onReportClick = { navController.navigate("techReport") },
            )
        }
        composable("techReport") { entrada ->
            ReportIncidentScreen(
                viewModel = modeloDeEcra(modelos, entrada) { raiz.criarReportIncidentViewModel() },
                onBackClick = { navController.popBackStack() },
                onReportSubmitted = { navController.popBackStack() },
            )
        }
        composable("techDetail?$ARG_OCORRENCIA={$ARG_OCORRENCIA}", arguments = argumentoOcorrencia) { entrada ->
            TechIncidentDetailScreen(
                incidentId = entrada.arguments?.getInt(ARG_OCORRENCIA)?.takeIf { it > 0 },
                photosApi = vm.apis.photos,
                onBackClick = { navController.popBackStack() },
                onReplyClick = { navController.navigate("techResponse") },
                onViewOnMapClick = { navController.navigate("techMap") },
            )
        }
        composable("techResponse") { entrada ->
            TechResponseScreen(
                viewModel = modeloDeEcra(modelos, entrada) { TechResponseViewModel() },
                onBackClick = { navController.popBackStack() },
                onSubmitClick = { navController.popBackStack() },
            )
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
