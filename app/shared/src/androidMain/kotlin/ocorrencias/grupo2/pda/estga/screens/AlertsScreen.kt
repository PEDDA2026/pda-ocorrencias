package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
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
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun AlertsScreen(
    viewModel: AlertsViewModel = viewModel { AlertsViewModel() },
    onSettingsClick: () -> Unit = {},
    onAlertClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                AlertsTopBar(onSettingsClick = onSettingsClick)
            },
            bottomBar = {
                AppBottomBar(
                    selectedTab = MainNavTab.ALERTAS,
                    onTabSelected = onTabSelected,
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Alertas Ocorrências
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Altertas Ocorrências:",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_preto,
                        )
                        uiState.alertOccurrences.forEach { alert ->
                            AlertCard(
                                location = alert.location,
                                title = alert.title,
                                timeAgo = alert.timeAgo,
                                actionText = "Ver ocorrência >",
                                onClick = onAlertClick,
                            )
                        }
                    }
                }

                // Respostas às suas ocorrências
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Respostas às suas ocorrências:",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_preto,
                        )
                        uiState.occurrenceResponses.forEach { alert ->
                            AlertCard(
                                location = alert.location,
                                title = alert.title,
                                timeAgo = alert.timeAgo,
                                responseBy = alert.responseBy,
                                actionText = "Ver resposta >",
                                onClick = onAlertClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertsTopBar(
    onSettingsClick: () -> Unit,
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
                text = "Alertas",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onSettingsClick),
                shape = RoundedCornerShape(50),
                color = cor_light_green,
                border = BorderStroke(1.dp, cor_primaria.copy(alpha = 0.3f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Configurar Alertas",
                        tint = cor_preto,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertCard(
    location: String,
    title: String,
    timeAgo: String,
    responseBy: String? = null,
    actionText: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, cor_borda_input.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = location,
                    fontSize = 13.sp,
                    color = cor_texto_secundario,
                )
                Text(
                    text = actionText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_primaria,
                )
            }

            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )

            if (responseBy != null) {
                Text(
                    text = "De: $responseBy",
                    fontSize = 12.sp,
                    color = cor_texto_secundario,
                )
            }

            Text(
                text = timeAgo,
                fontSize = 12.sp,
                color = cor_texto_secundario,
            )
        }
    }
}
