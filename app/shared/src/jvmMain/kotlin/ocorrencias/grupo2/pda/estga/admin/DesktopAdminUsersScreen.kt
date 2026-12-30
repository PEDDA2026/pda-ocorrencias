package ocorrencias.grupo2.pda.estga.admin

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
import ocorrencias.grupo2.pda.estga.api.IncidentSummaryDto
import ocorrencias.grupo2.pda.estga.api.ManagedUserDto
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.users.UserRoles

@Composable
fun DesktopAdminUsersScreen(
    viewModel: DesktopAdminUsersViewModel,
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.UTILIZADORES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA DE UTILIZADORES
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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

                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }
                uiState.actionMessage?.let {
                    MessageBanner(type = MessageType.SUCCESS, text = it)
                }

                when {
                    uiState.isLoading && uiState.users.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.users.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sem utilizadores encontrados.", fontSize = 14.sp, color = Color.DarkGray)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.users, key = { it.id }) { user ->
                                val isSelected = when (val state = uiState.rightPanelState) {
                                    is AdminUsersRightPanelState.Edit -> state.user.id == user.id
                                    is AdminUsersRightPanelState.Incidents -> state.user.id == user.id
                                    AdminUsersRightPanelState.Create -> false
                                }

                                AdminUserListItem(
                                    user = user,
                                    isSelected = isSelected,
                                    isSubmitting = uiState.isSubmitting,
                                    onClick = {
                                        if (uiState.rightPanelState is AdminUsersRightPanelState.Edit && isSelected) {
                                            viewModel.resetToCreateMode()
                                        } else {
                                            viewModel.onUserSelected(user)
                                        }
                                    },
                                    onIncidentsClick = { viewModel.onShowUserIncidents(user) },
                                    onBlockClick = { viewModel.onToggleBlockUser(user) },
                                )
                            }
                        }
                    }
                }
            }

            // Direita - PAINEL DE AÇÃO (Criar / Editar / Ocorrências do utilizador)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp),
            ) {
                when (val panelState = uiState.rightPanelState) {
                    is AdminUsersRightPanelState.Create -> AdminUserCreateMode(
                        formName = uiState.formName,
                        onFormNameChanged = viewModel::onFormNameChanged,
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = viewModel::onFormEmailChanged,
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = viewModel::onFormPasswordChanged,
                        formConfirmPassword = uiState.formConfirmPassword,
                        onFormConfirmPasswordChanged = viewModel::onFormConfirmPasswordChanged,
                        isSubmitting = uiState.isSubmitting,
                        onCreateClick = viewModel::submitCreateCitizen,
                    )

                    is AdminUsersRightPanelState.Edit -> AdminUserEditMode(
                        user = panelState.user,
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
                        onApplyClick = viewModel::submitEditCitizen,
                    )

                    is AdminUsersRightPanelState.Incidents -> AdminUserIncidentsPanel(
                        user = panelState.user,
                        incidents = panelState.incidents,
                        isLoading = panelState.isLoading,
                        errorMessage = panelState.errorMessage,
                        onCloseClick = viewModel::resetToCreateMode,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminUserListItem(
    user: ManagedUserDto,
    isSelected: Boolean,
    isSubmitting: Boolean,
    onClick: () -> Unit,
    onIncidentsClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
    val canBlock = UserRoles.normalize(user.role) != UserRoles.PLATFORM_MANAGER
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
        border = if (isSelected) BorderStroke(1.dp, Color.Black) else BorderStroke(1.dp, Color(0xFFE5E7EB)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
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
                    Text(text = user.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                    if (user.isBlocked) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFFEBEE)) {
                            Text(
                                text = "Bloqueado",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC62828),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val roleAndEntity = buildString {
                    append(user.email)
                    append(" · ")
                    append(DesktopAdminUsersViewModel.roleLabel(user.role))
                    if (!user.entityName.isNullOrBlank()) {
                        append(" (${user.entityName})")
                    }
                }
                Text(text = roleAndEntity, fontSize = 12.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${user.incidentsCount} ocorrências · ${user.removedIncidentsCount} removidas",
                    fontSize = 11.sp,
                    color = Color.Gray,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ocorrências",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1976D2),
                    modifier = Modifier.clickable(onClick = onIncidentsClick),
                )

                if (canBlock) {
                    val accent = if (user.isBlocked) cor_primaria else Color(0xFFD32F2F)
                    OutlinedButton(
                        onClick = onBlockClick,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                        border = BorderStroke(1.dp, accent),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Text(if (user.isBlocked) "Desbloquear" else "Bloquear", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserCreateMode(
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
        Text("Criar conta de cidadão", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

        OutlinedTextField(
            value = formName,
            onValueChange = onFormNameChanged,
            placeholder = { Text("Nome") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formEmail,
            onValueChange = onFormEmailChanged,
            placeholder = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formPassword,
            onValueChange = onFormPasswordChanged,
            placeholder = { Text("Password inicial") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formConfirmPassword,
            onValueChange = onFormConfirmPasswordChanged,
            placeholder = { Text("Confirmar password") },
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
private fun AdminUserEditMode(
    user: ManagedUserDto,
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
    val isCitizen = UserRoles.normalize(user.role) == UserRoles.CITIZEN
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (isCitizen) "Editar conta de cidadão" else "Detalhes da conta",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
        )
        Text(
            text = DesktopAdminUsersViewModel.roleLabel(user.role) +
                (user.entityName?.let { " · $it" } ?: ""),
            fontSize = 12.sp,
            color = Color.DarkGray,
        )

        if (!isCitizen) {
            Text(
                text = "A edição de dados de gestores e técnicos de entidade é feita em Entidades → Equipa.",
                fontSize = 13.sp,
                color = Color.DarkGray,
            )
        }

        OutlinedTextField(
            value = formName,
            onValueChange = onFormNameChanged,
            enabled = isCitizen,
            label = { Text("Nome") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formEmail,
            onValueChange = onFormEmailChanged,
            enabled = isCitizen,
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        if (isCitizen) {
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
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onCancelClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(end = 12.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Fechar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isCitizen) "Cancelar" else "Voltar")
            }
            if (isCitizen) {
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
}

@Composable
private fun AdminUserIncidentsPanel(
    user: ManagedUserDto,
    incidents: List<IncidentSummaryDto>,
    isLoading: Boolean,
    errorMessage: String?,
    onCloseClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Ocorrências de ${user.name}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Text(user.email, fontSize = 12.sp, color = Color.DarkGray)
            }
            OutlinedButton(onClick = onCloseClick, shape = RoundedCornerShape(20.dp)) {
                Text("Fechar", fontSize = 12.sp)
            }
        }

        errorMessage?.let {
            MessageBanner(type = MessageType.ERROR, text = it)
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = cor_primaria)
                }
            }
            incidents.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Este utilizador ainda não reportou ocorrências.", fontSize = 14.sp, color = Color.DarkGray)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(incidents, key = { it.id }) { incident ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#${incident.id} · ${incident.title}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.Black,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (incident.isHidden) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFFEBEE)) {
                                            Text(
                                                text = "Removida",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFC62828),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${incident.category} · ${incident.state.state} · ${incident.freguesiaName}",
                                    fontSize = 12.sp,
                                    color = Color.DarkGray,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
