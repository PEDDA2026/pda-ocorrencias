package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ocorrencias.grupo2.pda.estga.api.AlertAreaDto
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.presentation.alerts.AlertAreaGroup
import ocorrencias.grupo2.pda.estga.presentation.alerts.AlertAreasViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun ConfiguredAreasScreen(
    viewModel: AlertAreasViewModel,
    onBackClick: () -> Unit = {},
    onAddAreaClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
    notificationAction: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val removeBusy = state.removing.isNotEmpty()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                ConfiguredAreasTopBar(onBackClick = onBackClick)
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
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!state.isAuthenticated) {
                    item {
                        Text(
                            text = "Inicia sessão para gerires as tuas áreas de alerta.",
                            color = cor_preto,
                        )
                    }
                    return@LazyColumn
                }

                item(key = "title") {
                    Text(
                        text = "Áreas adicionadas:",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cor_preto,
                    )
                }

                state.listError?.let { message ->
                    item(key = "error") {
                        Column {
                            MessageBanner(type = MessageType.ERROR, text = message)
                            TextButton(onClick = viewModel::reloadAreas) { Text("Tentar novamente") }
                        }
                    }
                }

                if (state.isLoading && state.groups.isEmpty()) {
                    item(key = "loading") {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }
                } else if (state.groups.isEmpty() && state.listError == null) {
                    item(key = "empty") {
                        Text(
                            text = "Ainda não segues nenhuma área.",
                            fontSize = 14.sp,
                            color = cor_texto_secundario,
                        )
                    }
                }

                items(state.groups, key = { it.concelhoId }) { group ->
                    AreaGroupCard(
                        group = group,
                        removeBusy = removeBusy,
                        onRemoveGroup = { viewModel.removeGroup(group) },
                        onRemoveFreguesia = viewModel::removeFreguesia,
                    )
                }

                item(key = "actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        AlertSettingsButton("Adicionar nova área", Icons.Rounded.Add, onAddAreaClick)
                        notificationAction()
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AreaGroupCard(
    group: AlertAreaGroup,
    removeBusy: Boolean,
    onRemoveGroup: () -> Unit,
    onRemoveFreguesia: (AlertAreaDto) -> Unit,
) {
    var showFreguesias by rememberSaveable(group.concelhoId) { mutableStateOf(false) }
    val several = group.freguesias.size > 1

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, cor_borda_input.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AreaDropdownField("Distrito", group.distritoName)
            AreaDropdownField("Concelho", group.concelhoName)
            if (several) {
                AreaDropdownField("Freguesia", "${group.freguesias.size} freguesias")
                Text(
                    text = if (showFreguesias) "Esconder freguesias" else "Ver freguesias",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_primaria,
                    modifier = Modifier.clickable { showFreguesias = !showFreguesias },
                )
                if (showFreguesias) {
                    group.freguesias.forEach { area ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = area.freguesiaName,
                                fontSize = 15.sp,
                                color = cor_preto,
                                modifier = Modifier.weight(1f),
                            )
                            RemoveText(
                                text = "- Remover",
                                enabled = !removeBusy,
                                onClick = { onRemoveFreguesia(area) },
                            )
                        }
                    }
                }
            } else {
                AreaDropdownField("Freguesia", group.freguesias.first().freguesiaName)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                RemoveText(text = "- Remover área", enabled = !removeBusy, onClick = onRemoveGroup)
            }
        }
    }
}

@Composable
private fun RemoveText(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = if (enabled) cor_light_red else cor_texto_secundario,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

@Composable
fun NotificationSettingsButton(onClick: () -> Unit) {
    AlertSettingsButton("Permitir notificações", Icons.Rounded.Notifications, onClick)
}

@Composable
private fun AlertSettingsButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, cor_primaria),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_primaria),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun ConfiguredAreasTopBar(
    onBackClick: () -> Unit,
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onBackClick),
                shape = RoundedCornerShape(50),
                color = cor_primaria,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = "Configurar áreas de alerta",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
        }
    }
}

@Composable
private fun AreaDropdownField(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = cor_texto_secundario,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(1.dp, cor_borda_input),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    fontSize = 15.sp,
                    color = cor_preto,
                )
                Text(
                    text = "▼",
                    fontSize = 12.sp,
                    color = cor_texto_secundario,
                )
            }
        }
    }
}
