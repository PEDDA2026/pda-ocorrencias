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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.users.UserRoles

@Composable
fun DesktopAdminTeamScreen(
    viewModel: DesktopAdminTeamViewModel,
    onBackToEntitiesClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.ENTIDADES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Equipa — ${uiState.entityName}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                    )
                    Text(
                        text = "Entidade #${uiState.entityId}",
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                    )
                }
                OutlinedButton(onClick = onBackToEntitiesClick, shape = RoundedCornerShape(20.dp)) {
                    Text("← Voltar às entidades", fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Esquerda - TABS + LISTA
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        val isGestorSelected = uiState.selectedTab == 0
                        Surface(
                            shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp),
                            color = if (isGestorSelected) cor_primaria else Color(0xFFE0E0E0),
                            modifier = Modifier.weight(1f).fillMaxHeight().clickable { viewModel.onTabSelected(0) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Gestores da Entidade",
                                    color = if (isGestorSelected) Color.White else Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp),
                            color = if (!isGestorSelected) cor_primaria else Color(0xFFE0E0E0),
                            modifier = Modifier.weight(1f).fillMaxHeight().clickable { viewModel.onTabSelected(1) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Técnicos da Entidade",
                                    color = if (!isGestorSelected) Color.White else Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            }
                        }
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

                    uiState.errorMessage?.let {
                        MessageBanner(type = MessageType.ERROR, text = it)
                    }
                    uiState.actionMessage?.let {
                        MessageBanner(type = MessageType.SUCCESS, text = it)
                    }

                    when {
                        uiState.isLoading && uiState.members.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = cor_primaria)
                            }
                        }

                        uiState.members.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Sem membros nesta equipa.", fontSize = 14.sp, color = Color.DarkGray)
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(uiState.members, key = { it.id }) { member ->
                                    val isSelected = (uiState.rightPanelState as? AdminTeamRightPanelState.Edit)?.member?.id == member.id
                                    AdminTeamMemberListItem(
                                        member = member,
                                        isSelected = isSelected,
                                        isSubmitting = uiState.isSubmitting,
                                        onClick = {
                                            if (isSelected) {
                                                viewModel.resetToCreateMode()
                                            } else {
                                                viewModel.onMemberSelected(member)
                                            }
                                        },
                                        onBlockClick = { viewModel.onToggleBlockMember(member) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Direita - PAINEL DE AÇÃO (Criar ou Editar membro)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cor_fundo_feed)
                        .padding(24.dp),
                ) {
                    val isEdit = uiState.rightPanelState is AdminTeamRightPanelState.Edit
                    AdminTeamFormPanel(
                        isEditMode = isEdit,
                        formName = uiState.formName,
                        onFormNameChanged = viewModel::onFormNameChanged,
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = viewModel::onFormEmailChanged,
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = viewModel::onFormPasswordChanged,
                        formConfirmPassword = uiState.formConfirmPassword,
                        onFormConfirmPasswordChanged = viewModel::onFormConfirmPasswordChanged,
                        formRole = uiState.formRole,
                        onFormRoleChanged = viewModel::onFormRoleChanged,
                        isSubmitting = uiState.isSubmitting,
                        onCancelClick = viewModel::resetToCreateMode,
                        onSaveClick = viewModel::saveMember,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminTeamMemberListItem(
    member: EntityTeamMemberDto,
    isSelected: Boolean,
    isSubmitting: Boolean,
    onClick: () -> Unit,
    onBlockClick: () -> Unit,
) {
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
                    Text(text = member.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                    if (member.isBlocked) {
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
                Text(text = member.email, fontSize = 12.sp, color = Color.DarkGray)
            }

            val accent = if (member.isBlocked) cor_primaria else Color(0xFFD32F2F)
            OutlinedButton(
                onClick = onBlockClick,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                border = BorderStroke(1.dp, accent),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Text(if (member.isBlocked) "Desbloquear" else "Bloquear", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AdminTeamFormPanel(
    isEditMode: Boolean,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    formPassword: String,
    onFormPasswordChanged: (String) -> Unit,
    formConfirmPassword: String,
    onFormConfirmPasswordChanged: (String) -> Unit,
    formRole: String,
    onFormRoleChanged: (String) -> Unit,
    isSubmitting: Boolean,
    onCancelClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (isEditMode) "Editar membro" else "Criar conta",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
        )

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
            label = { Text(if (isEditMode) "Nova password (opcional)" else "Password inicial") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        if (!isEditMode || formPassword.isNotBlank()) {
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
        }

        if (!isEditMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Cargo:", fontSize = 14.sp, fontWeight = FontWeight.Medium)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = formRole == UserRoles.ENTITY_MANAGER,
                        onClick = { onFormRoleChanged(UserRoles.ENTITY_MANAGER) },
                        colors = RadioButtonDefaults.colors(selectedColor = cor_primaria),
                    )
                    Text("Gestor", fontSize = 14.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = formRole == UserRoles.TECHNICIAN,
                        onClick = { onFormRoleChanged(UserRoles.TECHNICIAN) },
                        colors = RadioButtonDefaults.colors(selectedColor = cor_primaria),
                    )
                    Text("Técnico", fontSize = 14.sp)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (isEditMode) {
                Button(
                    onClick = onCancelClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(end = 12.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancelar", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancelar")
                }
            }
            Button(
                onClick = onSaveClick,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                shape = RoundedCornerShape(20.dp),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Guardar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    when {
                        isSubmitting -> "A guardar..."
                        isEditMode -> "Guardar"
                        else -> "Criar conta"
                    },
                )
            }
        }
    }
}
