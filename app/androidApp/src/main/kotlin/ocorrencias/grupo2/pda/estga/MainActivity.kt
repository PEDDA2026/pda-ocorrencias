package ocorrencias.grupo2.pda.estga

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.notifications.AndroidNotifier
import ocorrencias.grupo2.pda.estga.notifications.DeviceRegistration
import ocorrencias.grupo2.pda.estga.notifications.rememberNotificationPermissionRequest
import ocorrencias.grupo2.pda.estga.screens.AddAreaScreen
import ocorrencias.grupo2.pda.estga.screens.AlertsScreen
import ocorrencias.grupo2.pda.estga.screens.AsMinhasScreen
import ocorrencias.grupo2.pda.estga.screens.ChangePasswordScreen
import ocorrencias.grupo2.pda.estga.screens.ConfiguredAreasScreen
import ocorrencias.grupo2.pda.estga.screens.CreateAccountScreen
import ocorrencias.grupo2.pda.estga.screens.DeleteAccountScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentDetailScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentResponseScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapScreen
import ocorrencias.grupo2.pda.estga.screens.LoginScreen
import ocorrencias.grupo2.pda.estga.screens.PerfilScreen
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentScreen
import ocorrencias.grupo2.pda.estga.theme.AppTheme

class MainActivity : ComponentActivity() {
    /** Ocorrência da notificação em que o utilizador tocou, até o ecrã ser aberto. */
    private var incidentToOpen by mutableStateOf<Int?>(null)

    private val deviceRegistration = DeviceRegistration()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Só no arranque: ao rodar o ecrã o intent é o mesmo e voltava a abrir a ocorrência
        if (savedInstanceState == null) readNotificationIntent(intent)
        lifecycleScope.launch { deviceRegistration.observeSession() }

        setContent {
            val navController = rememberNavController()
            val requestNotificationPermission = rememberNotificationPermissionRequest()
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

            AppTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    NavHost(navController = navController, startDestination = "login") {
                        composable("login") {
                            LoginScreen(
                                onNavigateToCreateAccount = { navController.navigate("createAccount") },
                                onNavigateToFeed = {
                                    navController.navigate("incidentsFeed") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable("createAccount") {
                            CreateAccountScreen(
                                onNavigateToLogin = {
                                    navController.popBackStack()
                                },
                                onAccountCreated = {
                                    navController.navigate("login") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable("incidentsFeed") {
                            IncidentsFeedScreen(
                                onMapClick = { navController.navigate("incidentsMap") },
                                onIncidentClick = { navController.navigate("incidentDetail") },
                                onReportClick = { navController.navigate("reportIncident") },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("incidentsMap") {
                            IncidentsMapScreen(
                                onListClick = { navController.popBackStack() },
                                onReportClick = { navController.navigate("reportIncident") },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("reportIncident") {
                            ReportIncidentScreen(
                                onBackClick = { navController.popBackStack() },
                                onReportSubmitted = {
                                    navController.popBackStack()
                                    requestNotificationPermission()
                                },
                            )
                        }
                        composable("alerts") {
                            AlertsScreen(
                                onSettingsClick = { navController.navigate("configuredAreas") },
                                onAlertClick = { navController.navigate("incidentDetail") },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("configuredAreas") {
                            ConfiguredAreasScreen(
                                onBackClick = { navController.popBackStack() },
                                onAddAreaClick = { navController.navigate("addArea") },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("addArea") {
                            AddAreaScreen(
                                onBackClick = { navController.popBackStack() },
                                onAreaSaved = {
                                    navController.popBackStack()
                                    requestNotificationPermission()
                                },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("asMinhas") {
                            AsMinhasScreen(
                                onIncidentClick = { navController.navigate("incidentDetail") },
                                onReportClick = { navController.navigate("reportIncident") },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable(
                            route = "incidentDetail?incidentId={incidentId}",
                            arguments = listOf(
                                navArgument("incidentId") {
                                    type = NavType.IntType
                                    defaultValue = NO_INCIDENT
                                },
                            ),
                        ) { entry ->
                            IncidentDetailScreen(
                                incidentId = entry.arguments?.getInt("incidentId")?.takeIf { it != NO_INCIDENT },
                                onBackClick = { navController.popBackStack() },
                                onViewOnMapClick = { navController.navigate("incidentsMap") },
                                onResponsesClick = { navController.navigate("incidentResponse") },
                            )
                        }
                        composable("incidentResponse") {
                            IncidentResponseScreen(
                                onBackClick = { navController.popBackStack() },
                            )
                        }
                        composable("perfil") {
                            PerfilScreen(
                                onChangePasswordClick = { navController.navigate("changePassword") },
                                onLogoutClick = {
                                    lifecycleScope.launch { deviceRegistration.signOut() }
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                onDeleteAccountClick = { navController.navigate("deleteAccount") },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("changePassword") {
                            ChangePasswordScreen(
                                onBackClick = { navController.popBackStack() },
                                onPasswordChanged = { navController.popBackStack() },
                                onTabSelected = handleTabSelected,
                            )
                        }
                        composable("deleteAccount") {
                            DeleteAccountScreen(
                                onCancelClick = { navController.popBackStack() },
                                onAccountDeleted = {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                onTabSelected = handleTabSelected,
                            )
                        }
                    }

                    // Depois do NavHost, que é quem prepara a navegação
                    LaunchedEffect(incidentToOpen) {
                        incidentToOpen?.let { id ->
                            navController.navigate("incidentDetail?incidentId=$id")
                            incidentToOpen = null
                        }
                    }
                }
            }
        }
    }

    /** Tocar numa notificação com a app já aberta. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readNotificationIntent(intent)
    }

    private fun readNotificationIntent(intent: Intent) {
        // Reabrir a app pelos recentes repete o último intent, mas não é um toque na notificação
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return

        val incidentId = intent.getIntExtra(AndroidNotifier.EXTRA_INCIDENT_ID, NO_INCIDENT)
        if (incidentId == NO_INCIDENT) return

        Log.d("MainActivity", "Abrir a ocorrência $incidentId a partir da notificação")
        incidentToOpen = incidentId
    }

    private companion object {
        const val NO_INCIDENT = -1
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    IncidentsFeedScreen()
}
