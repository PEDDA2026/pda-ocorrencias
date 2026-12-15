package ocorrencias.grupo2.pda.estga.admin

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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopAdminUsersScreen(
    viewModel: DesktopAdminUsersViewModel = viewModel { DesktopAdminUsersViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.UTILIZADORES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA DE UTILIZADORES
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    )
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.users, key = { it.id }) { user ->
                        val isSelected = when (val state = uiState.rightPanelState) {
                            is AdminUsersRightPanelState.Edit -> state.user.id == user.id
                            else -> false
                        }

                        AdminUserListItem(
                            user = user,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelected) viewModel.resetToCreateMode()
                                else viewModel.onUserSelected(user)
                            },
                            onBlockClick = { viewModel.onBlockUserClick(user) }
                        )
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Criar/Editar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                when (val panelState = uiState.rightPanelState) {
                    is AdminUsersRightPanelState.Create -> AdminUserCreateMode(
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                        onCreateClick = { viewModel.resetToCreateMode() }
                    )
                    is AdminUsersRightPanelState.Edit -> AdminUserEditMode(
                        user = panelState.user,
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                        onCancelClick = { viewModel.resetToCreateMode() },
                        onApplyClick = { viewModel.resetToCreateMode() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminUserListItem(
    user: PlatformUserFeedItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onBlockClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = user.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "${user.email} · ${user.type}", fontSize = 12.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "${user.incidentCount} ocorrências · ${user.removedCount} removidas", fontSize = 11.sp, color = Color.Gray)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ocorrências",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1976D2),
                    modifier = Modifier.clickable { /* Mostrar ocorrencias do utilizador */ }
                )

                OutlinedButton(
                    onClick = onBlockClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD32F2F)),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Bloquear", fontSize = 12.sp)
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
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Criar conta", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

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
private fun AdminUserEditMode(
    user: PlatformUserFeedItem,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    onCancelClick: () -> Unit,
    onApplyClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Criar conta", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black) // Na mock estava Escrito Criar conta na edit view tambem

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
            value = "********", onValueChange = {},
            modifier = Modifier.fillMaxWidth(), singleLine = true, readOnly = true,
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
                Icon(Icons.Rounded.Check, contentDescription = "Salvar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Salvar")
            }
        }
    }
}
