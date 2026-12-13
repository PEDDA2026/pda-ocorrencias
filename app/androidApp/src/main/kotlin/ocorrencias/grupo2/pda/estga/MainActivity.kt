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
import ocorrencias.grupo2.pda.estga.screens.CreateAccountScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsFeedScreen
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapScreen
import ocorrencias.grupo2.pda.estga.screens.LoginScreen
import ocorrencias.grupo2.pda.estga.screens.ReportIncidentScreen
import ocorrencias.grupo2.pda.estga.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val navController = rememberNavController()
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
                                onIncidentClick = { /* navegar para o Detalhe da Ocorrência */ },
                                onReportClick = { navController.navigate("reportIncident") },
                            )
                        }
                        composable("incidentsMap") {
                            IncidentsMapScreen(
                                onListClick = { navController.popBackStack() },
                                onReportClick = { navController.navigate("reportIncident") },
                            )
                        }
                        composable("reportIncident") {
                            ReportIncidentScreen(
                                onBackClick = { navController.popBackStack() },
                                onReportSubmitted = { navController.popBackStack() },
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
