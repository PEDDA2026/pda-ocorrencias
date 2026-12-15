package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopManagerTechniciansScreen(
    viewModel: DesktopManagerTechniciansViewModel = viewModel { DesktopManagerTechniciansViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.TECNICOS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA DE TÉCNICOS
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cartões de Totais
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StatusCard(title = "Total Técnicos", count = uiState.countTotal.toString(), countColor = Color(0xFFE65100), modifier = Modifier.weight(1f))
                    StatusCard(title = "Disponíveis", count = uiState.countAvailable.toString(), countColor = Color(0xFF1565C0), modifier = Modifier.weight(1f))
                    StatusCard(title = "No terreno", count = uiState.countInField.toString(), countColor = Color(0xFF7E57C2), modifier = Modifier.weight(1f))
                }

                // Pesquisa
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Pesquisar nome ou email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    )
                )

                // Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filterTodas = "Todas"
                    val filterDisponiveis = "Disponíveis"
                    val filterNoTerreno = "No terreno"

                    FilterChip(
                        selected = uiState.activeFilter == filterTodas,
                        onClick = { viewModel.setFilter(filterTodas) },
                        label = { Text("Todas (${uiState.countTotal})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFD0F0C0))
                    )
                    FilterChip(
                        selected = uiState.activeFilter == filterDisponiveis,
                        onClick = { viewModel.setFilter(filterDisponiveis) },
                        label = { Text("Disponíveis (${uiState.countAvailable})") }
                    )
                    FilterChip(
                        selected = uiState.activeFilter == filterNoTerreno,
                        onClick = { viewModel.setFilter(filterNoTerreno) },
                        label = { Text("No terreno (${uiState.countInField})") }
                    )
                }

                // Lista de Técnicos
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Filtragem visual básica baseada na tab
                    val visibleTechnicians = if (uiState.activeFilter == "Todas") {
                        uiState.technicians
                    } else {
                        uiState.technicians.filter { it.status == uiState.activeFilter }
                    }

                    items(visibleTechnicians, key = { it.id }) { tech ->
                        TechnicianListItem(
                            technician = tech,
                            onDetailsClick = { viewModel.onShowDetails(tech) },
                            onAssignClick = { viewModel.onShowAssign(tech) }
                        )
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Criar, Detalhes, Atribuir)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                when (val panelState = uiState.rightPanelState) {
                    is RightPanelState.Create -> RightPanelCreateMode(
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                        formConfirmPassword = uiState.formConfirmPassword,
                        onFormConfirmPasswordChanged = { viewModel.onFormConfirmPasswordChanged(it) },
                        onCreateClick = { /* Criar conta logica aqui dps */ }
                    )
                    is RightPanelState.Details -> RightPanelDetailsMode(
                        technician = panelState.technician,
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                        assignedIncidents = uiState.assignedIncidents,
                        historicalResponses = uiState.historicalResponses,
                        onCancelClick = { viewModel.resetToCreateMode() },
                        onApplyClick = { viewModel.resetToCreateMode() }
                    )
                    is RightPanelState.Assign -> RightPanelAssignMode(
                        technician = panelState.technician,
                        openIncidents = uiState.openIncidentsToAssign
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, count: String, countColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(12.dp),
        color = cor_fundo_feed
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = title, fontSize = 11.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = count, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = countColor)
        }
    }
}

@Composable
private fun TechnicianListItem(
    technician: TechnicianFeedItem,
    onDetailsClick: () -> Unit,
    onAssignClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = technician.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = technician.email, fontSize = 12.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "${technician.assignedIncidentsCount} ocorrências atribuídas desde há 1 dias", fontSize = 11.sp, color = Color.Gray)
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detalhes",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1976D2), // Azul
                    modifier = Modifier.clickable { onDetailsClick() }
                )

                OutlinedButton(
                    onClick = onAssignClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_primaria),
                    border = androidx.compose.foundation.BorderStroke(1.dp, cor_primaria),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Atribuir a Ocorrência", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun RightPanelCreateMode(
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    formPassword: String,
    onFormPasswordChanged: (String) -> Unit,
    formConfirmPassword: String,
    onFormConfirmPasswordChanged: (String) -> Unit,
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Criar conta técnico", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        
        OutlinedTextField(
            value = formName, onValueChange = onFormNameChanged,
            placeholder = { Text("Nome") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formEmail, onValueChange = onFormEmailChanged,
            placeholder = { Text("Email") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formPassword, onValueChange = onFormPasswordChanged,
            placeholder = { Text("Password inicial") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formConfirmPassword, onValueChange = onFormConfirmPasswordChanged,
            placeholder = { Text("Confirmar Password") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDCDCDC), contentColor = Color.Gray),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Criar conta", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Criar conta")
            }
        }
    }
}

@Composable
private fun RightPanelDetailsMode(
    technician: TechnicianFeedItem,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    formPassword: String,
    onFormPasswordChanged: (String) -> Unit,
    assignedIncidents: List<IncidentFeedItem>,
    historicalResponses: List<TechnicianResponseItem>,
    onCancelClick: () -> Unit,
    onApplyClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Técnico", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                
                OutlinedTextField(
                    value = formName, onValueChange = onFormNameChanged,
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
                OutlinedTextField(
                    value = formEmail, onValueChange = onFormEmailChanged,
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
                OutlinedTextField(
                    value = formPassword, onValueChange = onFormPasswordChanged,
                    placeholder = { Text("********") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onCancelClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancelar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancelar")
                    }
                    Button(
                        onClick = onApplyClick,
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "Aplicar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Aplicar")
                    }
                }
            }
        }
        
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Ocorrências atribuídas · ${assignedIncidents.size} em aberto", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                
                if (assignedIncidents.isEmpty()) {
                    Text("O técnico tem 0 ocorrências atribuídas neste momento.", fontSize = 13.sp, color = Color.DarkGray)
                } else {
                    assignedIncidents.forEach { incident ->
                        IncidentCard(incident = incident, onClick = {})
                    }
                }
            }
        }
        
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Respostas a Ocorrências", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                
                if (historicalResponses.isEmpty()) {
                    Text("Ainda sem respostas registadas.", fontSize = 13.sp, color = Color.DarkGray)
                } else {
                    historicalResponses.forEach { response ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(response.incidentTitle, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                                        Text("${response.responderName} · Respondida há ${response.timeAgo}", fontSize = 11.sp, color = Color.Gray)
                                    }
                                    Text("Ocorrência #${response.incidentId}", fontSize = 12.sp, color = Color(0xFF1976D2), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Resposta", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray),
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color.Transparent
                                ) {
                                    Text(response.responseText, fontSize = 13.sp, color = Color.DarkGray, modifier = Modifier.padding(12.dp))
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
private fun RightPanelAssignMode(
    technician: TechnicianFeedItem,
    openIncidents: List<IncidentFeedItem>
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Técnico", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            
            OutlinedTextField(
                value = technician.name, onValueChange = {},
                modifier = Modifier.fillMaxWidth(), singleLine = true, readOnly = true,
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
            )
            OutlinedTextField(
                value = technician.email, onValueChange = {},
                modifier = Modifier.fillMaxWidth(), singleLine = true, readOnly = true,
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
            )
        }
        
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Ocorrências por atribuir Técnico", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            
            // Mock de botão de seleção
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray),
                color = Color.White
            ) {
                Text("Buraco na estrada", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 12.sp, color = Color.DarkGray)
            }
            
            // Mock de visualização de um incident card
            if (openIncidents.isNotEmpty()) {
                IncidentCard(incident = openIncidents.first(), onClick = {})
            }
        }
    }
}