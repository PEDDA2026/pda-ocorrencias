package ocorrencias.grupo2.pda.estga.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.FeedFilterBar
import ocorrencias.grupo2.pda.estga.components.FeedLocationAction
import ocorrencias.grupo2.pda.estga.components.FeedSearchField
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.ReportIncidentFab
import ocorrencias.grupo2.pda.estga.components.rememberLocationPermissionRequester
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedMode
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun IncidentsFeedScreen(
    viewModel: FeedViewModel,
    isAuthenticated: Boolean = true,
    onLoginClick: () -> Unit = {},
    onMapClick: () -> Unit = {},
    onIncidentClick: (IncidentFeedItem) -> Unit = {},
    onReportClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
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

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(shouldLoadMore, uiState.hasMore, uiState.isLoadingMore) {
        if (shouldLoadMore && uiState.hasMore && !uiState.isLoadingMore) {
            viewModel.loadMore()
        }
    }

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                IncidentsTopBar(
                    isAuthenticated = isAuthenticated,
                    onMapClick = {
                        viewModel.setMode(FeedMode.MAP)
                        onMapClick()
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

                if (isAuthenticated && uiState.pendingCount > 0) {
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
                                text = "Ainda não existem ocorrências registadas.",
                                color = cor_texto_secundario,
                                fontSize = 14.sp,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = if (isAuthenticated) 88.dp else 24.dp),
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

                            if (uiState.isLoadingMore) {
                                item(key = "loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(color = cor_primaria)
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
private fun IncidentsTopBar(
    isAuthenticated: Boolean,
    onMapClick: () -> Unit,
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
                    text = "Mapa",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_primaria,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onMapClick),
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
