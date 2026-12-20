package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianDetailDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.TechnicianAvailabilityFilter
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopManagerTechniciansScreen(
    viewModel: DesktopManagerTechniciansViewModel,
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.TECNICOS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA DE TÉCNICOS
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusCard(
                        title = "Total Técnicos",
                        count = uiState.countTotal.toString(),
                        countColor = Color(0xFFE65100),
                        modifier = Modifier.weight(1f),
                    )
                    StatusCard(
                        title = "Disponíveis",
                        count = uiState.countAvailable.toString(),
                        countColor = Color(0xFF1565C0),
                        modifier = Modifier.weight(1f),
                    )
                    StatusCard(
                        title = "No terreno",
                        count = uiState.countInField.toString(),
                        countColor = Color(0xFF7E57C2),
                        modifier = Modifier.weight(1f),
                    )
                }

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
                    ),
                )

                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFFD0F0C0),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = uiState.activeFilter == TechnicianAvailabilityFilter.ALL,
                        onClick = { viewModel.setFilter(TechnicianAvailabilityFilter.ALL) },
                        label = { Text("Todos (${uiState.countTotal})") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = uiState.activeFilter == TechnicianAvailabilityFilter.AVAILABLE,
                        onClick = { viewModel.setFilter(TechnicianAvailabilityFilter.AVAILABLE) },
                        label = { Text("Disponíveis (${uiState.countAvailable})") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = uiState.activeFilter == TechnicianAvailabilityFilter.IN_FIELD,
                        onClick = { viewModel.setFilter(TechnicianAvailabilityFilter.IN_FIELD) },
                        label = { Text("No terreno (${uiState.countInField})") },
                        colors = chipColors,
                    )
                }

                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }
                uiState.actionMessage?.let {
                    MessageBanner(type = MessageType.SUCCESS, text = it)
                }

                when {
                    uiState.isLoading && uiState.technicians.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.technicians.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sem técnicos encontrados.", fontSize = 14.sp, color = Color.DarkGray)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(uiState.technicians, key = { it.id }) { tech ->
                                val isSelected = when (val p = uiState.rightPanelState) {
                                    is RightPanelState.Details -> p.technician.id == tech.id
                                    is RightPanelState.Assign -> p.technician.id == tech.id
                                    RightPanelState.Create -> false
                                }
                                TechnicianListItem(
                                    technician = tech,
                                    isSelected = isSelected,
                                    onDetailsClick = { viewModel.onShowDetails(tech) },
                                    onAssignClick = { viewModel.onShowAssign(tech) },
                                )
                            }
                        }
                    }
                }
            }

            // Direita - PAINEL DE AÇÃO (Criar, Detalhes, Atribuir)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp),
            ) {
                when (val panelState = uiState.rightPanelState) {
                    is RightPanelState.Create -> RightPanelCreateMode(
                        formName = uiState.formName,
                        onFormNameChanged = viewModel::onFormNameChanged,
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = viewModel::onFormEmailChanged,
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = viewModel::onFormPasswordChanged,
                        formConfirmPassword = uiState.formConfirmPassword,
                        onFormConfirmPasswordChanged = viewModel::onFormConfirmPasswordChanged,
                        isSubmitting = uiState.isSubmitting,
                        onCreateClick = viewModel::submitCreateTechnician,
                    )

                    is RightPanelState.Details -> RightPanelDetailsMode(
                        detail = uiState.selectedDetail,
                        isLoadingDetail = uiState.isLoadingDetail,
                        formName = uiState.formName,
                        onFormNameChanged = viewModel::onFormNameChanged,
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = viewModel::onFormEmailChanged,
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = viewModel::onFormPasswordChanged,
                        formConfirmPassword = uiState.formConfirmPassword,
                        onFormConfirmPasswordChanged = viewModel::onFormConfirmPasswordChanged,
                        isSubmitting = uiState.isSubmitting,
                        onCancelClick = viewModel::resetToCreateMode,
                        onApplyClick = viewModel::submitUpdateTechnician,
                    )

                    is RightPanelState.Assign -> RightPanelAssignMode(
                        technician = panelState.technician,
                        openIncidents = uiState.openIncidentsToAssign,
                        isLoadingOpenIncidents = uiState.isLoadingOpenIncidents,
                        isSubmitting = uiState.isSubmitting,
                        onAssignIncidentClick = viewModel::assignIncidentToCurrentTechnician,
                        onCloseClick = viewModel::resetToCreateMode,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, count: String, countColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(88.dp),
        shape = RoundedCornerShape(12.dp),
        color = cor_fundo_feed,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = title, fontSize = 11.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = count, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = countColor)
        }
    }
}

@Composable
private fun TechnicianListItem(
    technician: EntityTechnicianSummaryDto,
    isSelected: Boolean,
    onDetailsClick: () -> Unit,
    onAssignClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = if (isSelected) BorderStroke(1.dp, Color.Black) else BorderStroke(1.dp, Color(0xFFE5E7EB)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable { onDetailsClick() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(text = technician.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (technician.inField) Color(0xFFEDE7F6) else Color(0xFFE8F5E9),
                    ) {
                        Text(
                            text = if (technician.inField) "No terreno" else "Disponível",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (technician.inField) Color(0xFF5E35B1) else Color(0xFF2E7D32),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = technician.email, fontSize = 12.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${technician.openCount} em aberto · ${technician.assignedCount} atribuídas no total",
                    fontSize = 11.sp,
                    color = Color.Gray,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Detalhes",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1976D2),
                    modifier = Modifier.clickable { onDetailsClick() },
                )

                OutlinedButton(
                    onClick = onAssignClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_primaria),
                    border = BorderStroke(1.dp, cor_primaria),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text("Atribuir", fontSize = 12.sp)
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
    isSubmitting: Boolean,
    onCreateClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Criar conta de técnico", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

        OutlinedTextField(
            value = formName,
            onValueChange = onFormNameChanged,
            label = { Text("Nome") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formEmail,
            onValueChange = onFormEmailChanged,
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formPassword,
            onValueChange = onFormPasswordChanged,
            label = { Text("Password inicial") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formConfirmPassword,
            onValueChange = onFormConfirmPasswordChanged,
            label = { Text("Confirmar password") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = onCreateClick,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                shape = RoundedCornerShape(20.dp),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Criar conta", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isSubmitting) "A criar..." else "Criar conta")
            }
        }
    }
}

@Composable
private fun RightPanelDetailsMode(
    detail: EntityTechnicianDetailDto?,
    isLoadingDetail: Boolean,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    formPassword: String,
    onFormPasswordChanged: (String) -> Unit,
    formConfirmPassword: String,
    onFormConfirmPasswordChanged: (String) -> Unit,
    isSubmitting: Boolean,
    onCancelClick: () -> Unit,
    onApplyClick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Editar técnico", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

                OutlinedTextField(
                    value = formName,
                    onValueChange = onFormNameChanged,
                    label = { Text("Nome") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                )
                OutlinedTextField(
                    value = formEmail,
                    onValueChange = onFormEmailChanged,
                    label = { Text("Email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                )
                OutlinedTextField(
                    value = formPassword,
                    onValueChange = onFormPasswordChanged,
                    label = { Text("Nova password (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                )
                if (formPassword.isNotBlank()) {
                    OutlinedTextField(
                        value = formConfirmPassword,
                        onValueChange = onFormConfirmPasswordChanged,
                        label = { Text("Confirmar nova password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onCancelClick,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Voltar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Voltar")
                    }
                    Button(
                        onClick = onApplyClick,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "Guardar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isSubmitting) "A guardar..." else "Guardar")
                    }
                }
            }
        }

        if (isLoadingDetail && detail == null) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cor_primaria)
                    Text("A carregar histórico do técnico...", fontSize = 12.sp, color = Color.DarkGray)
                }
            }
        } else if (detail != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Ocorrências atribuídas (${detail.assignedIncidents.size} · ${detail.openCount} em aberto)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                    )
                    if (detail.assignedIncidents.isEmpty()) {
                        Text("Sem ocorrências atribuídas neste momento.", fontSize = 13.sp, color = Color.DarkGray)
                    } else {
                        detail.assignedIncidents.forEach { assigned ->
                            val stateUi = IncidentStateUi.fromDto(assigned.state)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("#${assigned.id} · ${assigned.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.Black)
                                        Text(
                                            text = listOf(assigned.freguesiaName, assigned.concelhoName)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · "),
                                            fontSize = 11.sp,
                                            color = Color.Gray,
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(10.dp), color = stateUi.backgroundColor) {
                                        Text(
                                            text = stateUi.label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = stateUi.textColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Respostas a Ocorrências (${detail.responses.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                    )
                    if (detail.responses.isEmpty()) {
                        Text("Ainda sem respostas registadas.", fontSize = 13.sp, color = Color.DarkGray)
                    } else {
                        detail.responses.forEach { response ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            text = response.incidentTitle,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color.Black,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "#${response.incidentId} · ${response.dateIso8601.take(10)}",
                                            fontSize = 11.sp,
                                            color = Color.Gray,
                                        )
                                    }
                                    Text(response.description, fontSize = 13.sp, color = Color.DarkGray)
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
    technician: EntityTechnicianSummaryDto,
    openIncidents: List<IncidentFeedItem>,
    isLoadingOpenIncidents: Boolean,
    isSubmitting: Boolean,
    onAssignIncidentClick: (Int) -> Unit,
    onCloseClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Atribuir ocorrência a ${technician.name}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Text(technician.email, fontSize = 12.sp, color = Color.DarkGray)
            }
            OutlinedButton(
                onClick = onCloseClick,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp),
            ) {
                Text("Fechar", fontSize = 12.sp)
            }
        }

        Text("Ocorrências por atribuir técnico", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)

        when {
            isLoadingOpenIncidents -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = cor_primaria)
                }
            }

            openIncidents.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Não há ocorrências por atribuir nesta entidade.", fontSize = 13.sp, color = Color.DarkGray)
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(openIncidents, key = { it.id }) { incident ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(bottom = 8.dp),
                        ) {
                            IncidentCard(incident = incident, onClick = {})
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Button(
                                    onClick = { onAssignIncidentClick(incident.id) },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                ) {
                                    Text(if (isSubmitting) "A atribuir..." else "Atribuir a ${technician.name}", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
