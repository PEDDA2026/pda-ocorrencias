package ocorrencias.grupo2.pda.estga.technician

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_secondaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun TechTasksScreen(
    viewModel: TechnicianViewModel = viewModel { TechnicianViewModel() },
    onLogoutClick: () -> Unit = {},
    onIncidentClick: (IncidentFeedItem) -> Unit = {},
    onMapTabClick: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                TechTopBar(
                    techName = uiState.techName,
                    entityName = uiState.entityName,
                    onLogoutClick = onLogoutClick,
                )
            },
            bottomBar = {
                TechBottomBar(
                    selectedTab = 0,
                    onTabSelected = { index ->
                        viewModel.onTabSelected(index)
                        if (index == 1) onMapTabClick()
                    },
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                // Por resolver
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Por resolver (${uiState.unresolvedIncidents.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_preto,
                        )
                        uiState.unresolvedIncidents.forEach { incident ->
                            IncidentCard(
                                incident = incident,
                                onClick = { onIncidentClick(incident) },
                            )
                        }
                    }
                }

                // Concluídas
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Concluídas (${uiState.completedIncidents.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_preto,
                        )
                        uiState.completedIncidents.forEach { incident ->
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
private fun TechTopBar(
    techName: String,
    entityName: String,
    onLogoutClick: () -> Unit,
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "As minhas tarefas",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )
                Text(
                    text = "$techName · $entityName",
                    fontSize = 12.sp,
                    color = cor_texto_secundario,
                )
            }
            Text(
                text = "Sair",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = cor_primaria,
                modifier = Modifier.clickable(onClick = onLogoutClick),
            )
        }
    }
}

@Composable
private fun TechBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
) {
    NavigationBar(
        containerColor = Color.White,
        tonalElevation = 0.dp,
    ) {
        val tabs = listOf("Ocorrências" to Icons.Outlined.LocationOn, "Mapa" to Icons.Outlined.Map)
        tabs.forEachIndexed { index, (label, icon) ->
            val isSelected = index == selectedTab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(index) },
                icon = { Icon(imageVector = icon, contentDescription = label) },
                label = {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = cor_preto,
                    selectedTextColor = cor_secondaria,
                    indicatorColor = cor_light_green,
                    unselectedIconColor = cor_preto,
                    unselectedTextColor = cor_preto,
                ),
            )
        }
    }
}
