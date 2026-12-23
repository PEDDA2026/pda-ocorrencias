package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.ReportIncidentFab
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedMode
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun IncidentsMapScreen(
    feedViewModel: FeedViewModel,
    mapViewModel: IncidentsMapViewModel,
    isAuthenticated: Boolean = true,
    onLoginClick: () -> Unit = {},
    onListClick: () -> Unit = {},
    onIncidentClick: (Int) -> Unit = {},
    onReportClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                MapTopBar(
                    isAuthenticated = isAuthenticated,
                    onListClick = {
                        feedViewModel.setMode(FeedMode.LIST)
                        onListClick()
                    },
                    onLoginClick = onLoginClick,
                )
            },
            bottomBar = {
                if (isAuthenticated) {
                    AppBottomBar(
                        selectedTab = MainNavTab.OCORRENCIAS,
                        onTabSelected = onTabSelected,
                    )
                }
            },
            floatingActionButton = {
                if (isAuthenticated) {
                    ReportIncidentFab(onClick = onReportClick)
                }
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

@Composable
private fun MapTopBar(
    isAuthenticated: Boolean,
    onListClick: () -> Unit,
    onLoginClick: () -> Unit,
) {
    Surface(
        color = Color.White,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Ocorrências",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lista",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_primaria,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onListClick),
                )
                if (!isAuthenticated) {
                    Text(
                        text = "Entrar",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_primaria,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable(onClick = onLoginClick),
                    )
                }
            }
        }
    }
}
