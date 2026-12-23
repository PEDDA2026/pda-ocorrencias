package ocorrencias.grupo2.pda.estga.technician

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapContent
import ocorrencias.grupo2.pda.estga.screens.IncidentsMapViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed

@Composable
fun TechMapScreen(
    feedViewModel: FeedViewModel,
    mapViewModel: IncidentsMapViewModel,
    techName: String,
    onLogoutClick: () -> Unit = {},
    onTasksTabClick: () -> Unit = {},
    onIncidentClick: (Int) -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TechTopBar(
                    techName = techName,
                    onLogoutClick = onLogoutClick,
                )
            },
            bottomBar = {
                TechBottomBar(
                    selectedTab = 1,
                    onTabSelected = { index -> if (index == 0) onTasksTabClick() },
                )
            },
        ) { innerPadding ->
            IncidentsMapContent(
                feedViewModel = feedViewModel,
                mapViewModel = mapViewModel,
                snackbar = snackbar,
                onIncidentClick = onIncidentClick,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
