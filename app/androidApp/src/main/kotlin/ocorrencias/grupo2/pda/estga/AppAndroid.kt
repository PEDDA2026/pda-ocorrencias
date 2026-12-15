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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ocorrencias.grupo2.pda.estga.incidents.ApiStateRepository
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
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
import ocorrencias.grupo2.pda.estga.screens.CreateAccountViewModel
import ocorrencias.grupo2.pda.estga.screens.DeleteAccountScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentDetailScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentDetailViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentResponseScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentResponseViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapViewModel
import ocorrencias.grupo2.pda.estga.screens.LoginScreen
import ocorrencias.grupo2.pda.estga.screens.LoginViewModel
import ocorrencias.grupo2.pda.estga.screens.PerfilScreen
import ocorrencias.grupo2.pda.estga.screens.PerfilViewModel
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentScreen
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentViewModel
import ocorrencias.grupo2.pda.estga.technician.TechIncidentDetailScreen
import ocorrencias.grupo2.pda.estga.technician.TechMapScreen
import ocorrencias.grupo2.pda.estga.technician.TechResponseScreen
import ocorrencias.grupo2.pda.estga.technician.TechTasksScreen
import ocorrencias.grupo2.pda.estga.technician.TechnicianViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme

@Composable
internal fun AppAndroid(vm: AppViewModel, modelos: ModelosDeEcra) {
    val destino by vm.destino.collectAsStateWithLifecycle()
    modelos.selecionarDestino(destino)
    val scope = rememberCoroutineScope()
    var erroAoSair by remember { mutableStateOf(false) }
    val sair: () -> Unit = {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { vm.terminarSessao() }
            } catch (_: IllegalStateException) {
                erroAoSair = true
            }
        }
    }

    AppTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // A pilha pertence a esta instância da raiz e ao destino atual.
            key(vm, destino) {
                when (destino) {
                    DestinoApp.Login -> NavegacaoLogin(vm, modelos)
                    DestinoApp.Publico -> NavegacaoPublica(vm, modelos, sair)
                    DestinoApp.Tecnico -> NavegacaoTecnico(vm, modelos, sair)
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
                    onDismissRequest = { erroAoSair = false },
                    text = { Text("Não foi possível apagar a sessão do dispositivo.") },
                    confirmButton = {
                        TextButton(onClick = { erroAoSair = false }) { Text("OK") }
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
                viewModel = modeloDeEcra(modelos, entrada) { LoginViewModel(vm.apis.auth, vm.apis.client.sessionStore) },
                onNavigateToCreateAccount = { navController.navigate("createAccount") },
                onContinueAsGuest = vm::continuarComoVisitante,
            )
        }
        composable("createAccount") { entrada ->
            CreateAccountScreen(
                viewModel = modeloDeEcra(modelos, entrada) { CreateAccountViewModel(vm.apis.auth) },
                onNavigateToLogin = { navController.popBackStack() },
                onAccountCreated = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun NavegacaoPublica(vm: AppViewModel, modelos: ModelosDeEcra, sair: () -> Unit) {
    val estados = remember(vm) { ApiStateRepository(vm.apis.states) }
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
            MainNavTab.PERFIL -> navController.navigate("perfil") {
                popUpTo("perfil") { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(navController, startDestination = "incidentsFeed") {
        composable("incidentsFeed") { entrada ->
            IncidentsFeedScreen(
                viewModel = modeloDeEcra(modelos, entrada) { IncidentsFeedViewModel(stateRepository = estados) },
                onMapClick = { navController.navigate("incidentsMap") },
                onIncidentClick = { navController.navigate("incidentDetail") },
                onReportClick = { navController.navigate("reportIncident") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("incidentsMap") { entrada ->
            IncidentsMapScreen(
                viewModel = modeloDeEcra(modelos, entrada) { IncidentsMapViewModel(stateRepository = estados, tilesApi = vm.apis.tiles) },
                onListClick = { navController.popBackStack() },
                onReportClick = { navController.navigate("reportIncident") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("reportIncident") { entrada ->
            ReportIncidentScreen(
                viewModel = modeloDeEcra(modelos, entrada) { ReportIncidentViewModel(estados) },
                onBackClick = { navController.popBackStack() },
                onReportSubmitted = { navController.popBackStack() },
            )
        }
        composable("alerts") { entrada ->
            AlertsScreen(
                viewModel = modeloDeEcra(modelos, entrada) { AlertsViewModel() },
                onSettingsClick = { navController.navigate("configuredAreas") },
                onAlertClick = { navController.navigate("incidentDetail") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("configuredAreas") { entrada ->
            ConfiguredAreasScreen(
                viewModel = modeloDeEcra(modelos, entrada) { AlertsViewModel() },
                onBackClick = { navController.popBackStack() },
                onAddAreaClick = { navController.navigate("addArea") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("addArea") { entrada ->
            AddAreaScreen(
                viewModel = modeloDeEcra(modelos, entrada) { AlertsViewModel() },
                onBackClick = { navController.popBackStack() },
                onAreaSaved = { navController.popBackStack() },
                onTabSelected = handleTabSelected,
            )
        }
        composable("asMinhas") { entrada ->
            AsMinhasScreen(
                viewModel = modeloDeEcra(modelos, entrada) { AsMinhasViewModel(stateRepository = estados) },
                onIncidentClick = { navController.navigate("incidentDetail") },
                onReportClick = { navController.navigate("reportIncident") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("incidentDetail") { entrada ->
            IncidentDetailScreen(
                viewModel = modeloDeEcra(modelos, entrada) { IncidentDetailViewModel() },
                photosApi = vm.apis.photos,
                onBackClick = { navController.popBackStack() },
                onViewOnMapClick = { navController.navigate("incidentsMap") },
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
        composable("perfil") {
            val sessao by vm.apis.client.sessionStore.session.collectAsStateWithLifecycle()
            PerfilScreen(
                utilizador = sessao?.user,
                onChangePasswordClick = { navController.navigate("changePassword") },
                onLogoutClick = sair,
                onDeleteAccountClick = { navController.navigate("deleteAccount") },
                onTabSelected = handleTabSelected,
            )
        }
        composable("changePassword") { entrada ->
            ChangePasswordScreen(
                viewModel = modeloDeEcra(modelos, entrada) { PerfilViewModel() },
                onBackClick = { navController.popBackStack() },
                onPasswordChanged = { navController.popBackStack() },
                onTabSelected = handleTabSelected,
            )
        }
        composable("deleteAccount") {
            DeleteAccountScreen(
                onCancelClick = { navController.popBackStack() },
                onAccountDeleted = sair,
                onTabSelected = handleTabSelected,
            )
        }
    }
}

@Composable
private fun NavegacaoTecnico(vm: AppViewModel, modelos: ModelosDeEcra, sair: () -> Unit) {
    val estados = remember(vm) { ApiStateRepository(vm.apis.states) }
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
                viewModel = modeloDeEcra(modelos, entrada) { ReportIncidentViewModel(estados) },
                onBackClick = { navController.popBackStack() },
                onReportSubmitted = { navController.popBackStack() },
            )
        }
        composable("techDetail") {
            TechIncidentDetailScreen(
                photosApi = vm.apis.photos,
                onBackClick = { navController.popBackStack() },
                onReplyClick = { navController.navigate("techResponse") },
                onViewOnMapClick = { navController.navigate("techMap") },
            )
        }
        composable("techResponse") {
            TechResponseScreen(
                photosApi = vm.apis.photos,
                onBackClick = { navController.popBackStack() },
                onSubmitClick = { navController.popBackStack() },
            )
        }
    }
}
