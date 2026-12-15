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
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopManagerGestoresScreen(
    viewModel: DesktopManagerGestoresViewModel = viewModel { DesktopManagerGestoresViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.GESTORES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA DE GESTORES
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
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

                // Lista de Gestores
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.gestores, key = { it.id }) { gestor ->
                        val isSelected = when (val state = uiState.rightPanelState) {
                            is GestoresRightPanelState.Edit -> state.gestor.id == gestor.id
                            else -> false
                        }

                        GestorListItem(
                            gestor = gestor,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelected) viewModel.resetToCreateMode()
                                else viewModel.onGestorSelected(gestor)
                            }
                        )
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Criar, Editar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                when (val panelState = uiState.rightPanelState) {
                    is GestoresRightPanelState.Create -> GestorRightPanelCreateMode(
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formEmail = uiState.formEmail,
                        onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                        formPassword = uiState.formPassword,
                        onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                        formConfirmPassword = uiState.formConfirmPassword,
                        onFormConfirmPasswordChanged = { viewModel.onFormConfirmPasswordChanged(it) },
                        onCancelClick = { viewModel.resetToCreateMode() },
                        onCreateClick = { /* logica criar conta mais tarde */ }
                    )
                    is GestoresRightPanelState.Edit -> GestorRightPanelEditMode(
                        gestor = panelState.gestor,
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
private fun GestorListItem(
    gestor: GestorFeedItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(text = gestor.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = gestor.email, fontSize = 12.sp, color = Color.DarkGray)
        }
    }
}

@Composable
private fun GestorRightPanelCreateMode(
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    formPassword: String,
    onFormPasswordChanged: (String) -> Unit,
    formConfirmPassword: String,
    onFormConfirmPasswordChanged: (String) -> Unit,
    onCancelClick: () -> Unit,
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Gestor", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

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
            placeholder = { Text("Password Inicial") },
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
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Criar Conta", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Criar Conta")
            }
        }
    }
}

@Composable
private fun GestorRightPanelEditMode(
    gestor: GestorFeedItem,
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
        Text("Gestor", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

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
