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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun ConfiguredAreasScreen(
    viewModel: AlertsViewModel,
    onBackClick: () -> Unit = {},
    onAddAreaClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
    notificationAction: @Composable () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Área adicionadas:",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )

                uiState.configuredAreas.forEach { area ->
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
                            AreaDropdownField("Distrito", area.distrito)
                            AreaDropdownField("Concelho", area.concelho)
                            AreaDropdownField("Freguesia", area.freguesia)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Text(
                                    text = "- Remover area",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = cor_light_red,
                                    modifier = Modifier.clickable {
                                        viewModel.removeArea(area.id)
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                AlertSettingsButton("Adicionar nova área", Icons.Rounded.Add, onAddAreaClick)
                notificationAction()

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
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
                text = "Configurar área de aletras",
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
