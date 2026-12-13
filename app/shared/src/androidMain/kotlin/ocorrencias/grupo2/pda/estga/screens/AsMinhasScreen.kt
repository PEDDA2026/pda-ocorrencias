package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.ReportIncidentFab
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun AsMinhasScreen(
    viewModel: AsMinhasViewModel = viewModel { AsMinhasViewModel() },
    onIncidentClick: (IncidentFeedItem) -> Unit = {},
    onReportClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                AsMinhasTopBar()
            },
            bottomBar = {
                AppBottomBar(
                    selectedTab = MainNavTab.AS_MINHAS,
                    onTabSelected = onTabSelected,
                )
            },
            floatingActionButton = {
                ReportIncidentFab(onClick = onReportClick)
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (uiState.isLoading && uiState.incidents.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = cor_primaria)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 88.dp),
                    ) {
                        items(
                            items = uiState.incidents,
                            key = { it.id },
                        ) { incident ->
                            IncidentCard(
                                incident = incident,
                                onClick = { onIncidentClick(incident) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AsMinhasTopBar() {
    Surface(
        color = Color.White,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = "As minhas ocorrências",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
        }
    }
}
