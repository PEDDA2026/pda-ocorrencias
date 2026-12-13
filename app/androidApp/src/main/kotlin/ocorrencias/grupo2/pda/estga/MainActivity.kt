package ocorrencias.grupo2.pda.estga

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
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
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        configureAndroidServerBaseUrl(BuildConfig.SERVIDOR_URL)

        setContent {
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
                                onReportSubmitted = { navController.popBackStack() },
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
                                onAreaSaved = { navController.popBackStack() },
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
                        composable("incidentDetail") {
                            IncidentDetailScreen(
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
                }
            }
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    IncidentsFeedScreen()
}
