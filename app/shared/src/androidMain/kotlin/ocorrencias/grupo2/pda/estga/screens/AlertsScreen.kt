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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import ocorrencias.grupo2.pda.estga.api.NotificationDto
import ocorrencias.grupo2.pda.estga.common.relativeTime
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.presentation.alerts.AlertsViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario
import kotlin.time.Clock
import kotlin.time.Instant

@Composable
fun AlertsScreen(
    viewModel: AlertsViewModel,
    onSettingsClick: () -> Unit = {},
    onOpenIncident: (Int) -> Unit = {},
    canOpen: () -> Boolean = { true },
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }

    // Só com o ecrã à vista, e atualiza logo ao voltar.
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.keepRefreshing()
        }
    }
    // O tempo relativo avança com o ecrã à vista e acerta-se ao voltar a ele.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                nowMillis = Clock.System.now().toEpochMilliseconds()
                delay(60_000)
            }
        }
    }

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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!state.isAuthenticated) {
                    item {
                        Text(
                            text = "Inicia sessão para veres os teus alertas.",
                            color = cor_preto,
                        )
                    }
                    return@LazyColumn
                }

                state.errorMessage?.let { message ->
                    item(key = "error") {
                        Column {
                            MessageBanner(type = MessageType.ERROR, text = message)
                            TextButton(onClick = viewModel::refresh, enabled = !state.isLoading) { Text("Tentar novamente") }
                        }
                    }
                }
                if (state.isLoading && !state.hasLoaded) {
                    item(key = "loading") {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }
                }

                item(key = "alerts-title") { SectionTitle("Alertas de ocorrências:") }
                if (state.hasLoaded && state.areaAlerts.isEmpty()) {
                    item(key = "alerts-empty") { EmptyText("Ainda não há ocorrências novas nas tuas áreas.") }
                }
                items(state.areaAlerts, key = { "alert-${it.id}" }) { alert ->
                    AlertCard(
                        notification = alert,
                        nowMillis = nowMillis,
                        actionText = "Ver ocorrência >",
                        onClick = { if (canOpen()) viewModel.openAlert(alert, onOpenIncident) },
                    )
                }

                item(key = "responses-title") { SectionTitle("Respostas às suas ocorrências:") }
                if (state.hasLoaded && state.responses.isEmpty()) {
                    item(key = "responses-empty") { EmptyText("Ainda não tens respostas.") }
                }
                items(state.responses, key = { "response-${it.id}" }) { response ->
                    AlertCard(
                        notification = response,
                        nowMillis = nowMillis,
                        actionText = "Ver resposta >",
                        onClick = { if (canOpen()) viewModel.openAlert(response, onOpenIncident) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = cor_preto,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun EmptyText(text: String) {
    Text(text = text, fontSize = 14.sp, color = cor_texto_secundario)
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
    notification: NotificationDto,
    nowMillis: Long,
    actionText: String,
    onClick: () -> Unit,
) {
    val location = listOfNotNull(notification.freguesiaName, notification.concelhoName).joinToString(", ")
    val timeAgo = remember(notification.createdAt, nowMillis) { notification.createdAt.toTimeAgo(nowMillis) }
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
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = actionText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_primaria,
                )
            }

            Text(
                text = notification.incidentTitle ?: notification.message,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!notification.isRead) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(cor_primaria, CircleShape),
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
}

private fun String.toTimeAgo(nowMillis: Long): String = runCatching {
    relativeTime(Instant.parse(this).toEpochMilliseconds(), nowMillis)
}.getOrDefault("")
