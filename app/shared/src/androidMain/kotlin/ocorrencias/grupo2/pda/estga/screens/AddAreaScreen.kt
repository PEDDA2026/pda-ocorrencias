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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun AddAreaScreen(
    viewModel: AlertsViewModel,
    onBackClick: () -> Unit = {},
    onAreaSaved: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    var distritoExpanded by remember { mutableStateOf(false) }
    var concelhoExpanded by remember { mutableStateOf(false) }
    var freguesiaExpanded by remember { mutableStateOf(false) }

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                AddAreaTopBar(onBackClick = onBackClick)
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
                    text = "Adicionar nova área:",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )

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
                        // Dropdown Distrito
                        AreaSelectDropdown(
                            label = "Distrito",
                            selectedText = uiState.selectedDistrito,
                            expanded = distritoExpanded,
                            onExpandedChange = { distritoExpanded = it },
                            items = uiState.availableDistritos,
                            itemLabel = { it.name },
                            onItemSelect = {
                                viewModel.onDistritoSelected(it)
                                distritoExpanded = false
                            }
                        )

                        // Dropdown Concelho
                        AreaSelectDropdown(
                            label = "Concelho",
                            selectedText = uiState.selectedConcelho,
                            expanded = concelhoExpanded,
                            onExpandedChange = { concelhoExpanded = it },
                            items = uiState.availableConcelhos,
                            itemLabel = { it.name },
                            onItemSelect = {
                                viewModel.onConcelhoSelected(it)
                                concelhoExpanded = false
                            }
                        )

                        // Dropdown Freguesia
                        AreaSelectDropdown(
                            label = "Freguesia",
                            selectedText = uiState.selectedFreguesia,
                            expanded = freguesiaExpanded,
                            onExpandedChange = { freguesiaExpanded = it },
                            items = uiState.availableFreguesias,
                            itemLabel = { it.name },
                            onItemSelect = {
                                viewModel.onFreguesiaSelected(it)
                                freguesiaExpanded = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Botões inferiores: Cancelar e Guardar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OutlinedButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, cor_borda_input),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancelar", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Button(
                        onClick = {
                            if (uiState.selectedDistrito != "Distrito" && uiState.selectedDistrito != "selecionar") {
                                viewModel.addArea(
                                    uiState.selectedDistrito,
                                    uiState.selectedConcelho,
                                    uiState.selectedFreguesia
                                )
                            }
                            onAreaSaved()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    ) {
                        Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun <T> AreaSelectDropdown(
    label: String,
    selectedText: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<T>,
    itemLabel: (T) -> String,
    onItemSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = cor_texto_secundario,
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandedChange(!expanded) },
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
                        text = selectedText,
                        fontSize = 15.sp,
                        color = cor_preto,
                    )
                    Text(
                        text = if (expanded) "▲" else "▼",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                modifier = Modifier.fillMaxWidth(0.85f).background(Color.White),
            ) {
                if (items.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("Sem opções disponíveis", fontSize = 14.sp, color = Color.Gray) },
                        onClick = { onExpandedChange(false) },
                    )
                } else {
                    items.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(itemLabel(item), fontSize = 15.sp, color = cor_preto) },
                            onClick = { onItemSelect(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddAreaTopBar(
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
                text = "Adicionar área alerta",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
        }
    }
}
