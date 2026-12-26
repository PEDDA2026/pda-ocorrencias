package ocorrencias.grupo2.pda.estga.technician

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.components.FeedFilterBar
import ocorrencias.grupo2.pda.estga.components.FeedLocationAction
import ocorrencias.grupo2.pda.estga.components.FeedSearchField
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.rememberLocationPermissionRequester
import ocorrencias.grupo2.pda.estga.incidents.IncidentFilter
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.technicianSections
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun TechTasksScreen(
    viewModel: FeedViewModel,
    techName: String,
    onLogoutClick: () -> Unit = {},
    onIncidentClick: (Int) -> Unit = {},
    onMapTabClick: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val locationRequester = rememberLocationPermissionRequester(
        saveAction = FeedLocationAction::encode,
        restoreAction = FeedLocationAction::decode,
        onActionGranted = { action ->
            when (action) {
                FeedLocationAction.ToggleNearMe -> viewModel.toggleNearMe()
                is FeedLocationAction.SelectRadius -> viewModel.selectRadiusMeters(action.meters)
                FeedLocationAction.CenterMap -> Unit
            }
        },
        onDeniedMessage = { message ->
            scope.launch { snackbar.showSnackbar(message) }
        },
    )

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
                    selectedTab = 0,
                    onTabSelected = { index -> if (index == 1) onMapTabClick() },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                FeedSearchField(
                    query = uiState.searchQuery,
                    onQueryChange = viewModel::search,
                )

                Spacer(modifier = Modifier.height(12.dp))

                FeedFilterBar(
                    state = uiState,
                    onToggleNearMe = {
                        if (uiState.filter.nearMe) {
                            viewModel.toggleNearMe()
                        } else {
                            locationRequester.run(
                                action = FeedLocationAction.ToggleNearMe,
                                requirePrecise = false,
                                rationaleMessage = "Permite a localização para ordenar e filtrar ocorrências perto de ti.",
                                deniedMessage = "Sem permissão de localização, não é possível filtrar por proximidade.",
                            )
                        }
                    },
                    onSelectCategory = viewModel::selectCategory,
                    onSelectRadiusMeters = { meters ->
                        if (meters == null || (uiState.filter.lat != null && uiState.filter.lon != null)) {
                            viewModel.selectRadiusMeters(meters)
                        } else {
                            locationRequester.run(
                                action = FeedLocationAction.SelectRadius(meters),
                                requirePrecise = false,
                                rationaleMessage = "Permite a localização para ordenar e filtrar ocorrências perto de ti.",
                                deniedMessage = "Sem permissão de localização, não é possível filtrar por proximidade.",
                            )
                        }
                    },
                    onToggleIncludeClosed = viewModel::toggleIncludeClosed,
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (uiState.pendingCount > 0) {
                    val pendingLabel = if (uiState.pendingCount == 1) {
                        "1 envio pendente por sincronizar."
                    } else {
                        "${uiState.pendingCount} envios pendentes por sincronizar."
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEF3C7),
                    ) {
                        Text(
                            text = pendingLabel,
                            color = Color(0xFF92400E),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (uiState.errorMessage != null) {
                    MessageBanner(
                        type = MessageType.ERROR,
                        text = uiState.errorMessage!!,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                when {
                    uiState.isLoading && uiState.incidents.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.errorMessage != null && uiState.incidents.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Button(onClick = { viewModel.reload() }) {
                                Text("Tentar novamente")
                            }
                        }
                    }

                    uiState.incidents.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (uiState.filter != IncidentFilter()) {
                                    "Nenhuma tarefa corresponde aos filtros."
                                } else {
                                    "Não tens tarefas atribuídas."
                                },
                                color = cor_texto_secundario,
                                fontSize = 14.sp,
                            )
                        }
                    }

                    else -> {
                        val sections = uiState.technicianSections()
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            item(key = "open_header") { SectionTitle(sections.openTitle) }
                            items(items = sections.open, key = { it.id }) { incident ->
                                IncidentCard(
                                    incident = incident,
                                    onClick = { onIncidentClick(incident.id) },
                                )
                            }

                            sections.closedTitle?.let { title ->
                                item(key = "closed_header") { SectionTitle(title) }
                            }
                            items(items = sections.closed, key = { it.id }) { incident ->
                                IncidentCard(
                                    incident = incident,
                                    onClick = { onIncidentClick(incident.id) },
                                )
                            }

                            if (uiState.hasMore) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (uiState.isLoadingMore) {
                                            CircularProgressIndicator(color = cor_primaria)
                                        } else {
                                            Button(onClick = { viewModel.loadMore() }) {
                                                Text("Carregar mais")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = cor_preto,
    )
}
