package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
fun DesktopAdminTeamScreen(
    viewModel: DesktopAdminTeamViewModel = viewModel { DesktopAdminTeamViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.ENTIDADES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - TABS + LISTA
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Segmented Button Customizado (Gestores vs Técnicos)
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    val isGestorSelected = uiState.selectedTab == 0
                    Surface(
                        shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp),
                        color = if (isGestorSelected) cor_primaria else Color(0xFFE0E0E0),
                        modifier = Modifier.weight(1f).fillMaxHeight().clickable { viewModel.onTabSelected(0) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Gestores da Entidade", color = if (isGestorSelected) Color.White else Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp),
                        color = if (!isGestorSelected) cor_primaria else Color(0xFFE0E0E0),
                        modifier = Modifier.weight(1f).fillMaxHeight().clickable { viewModel.onTabSelected(1) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Técnicos da Entidade", color = if (!isGestorSelected) Color.White else Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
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

                // Lista Filtrada por Tipo de Equipa
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val filterType = if (uiState.selectedTab == 0) "Gestor" else "Técnico"
                    val filteredList = uiState.members.filter { it.type == filterType }

                    items(filteredList, key = { it.id }) { member ->
                        AdminTeamMemberListItem(member)
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Criar Conta - Uniforme para ambos no mockup inicial)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                AdminTeamCreatePanel(
                    formName = uiState.formName,
                    onFormNameChanged = { viewModel.onFormNameChanged(it) },
                    formEmail = uiState.formEmail,
                    onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                    formPassword = uiState.formPassword,
                    onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                    formConfirmPassword = uiState.formConfirmPassword,
                    onFormConfirmPasswordChanged = { viewModel.onFormConfirmPasswordChanged(it) },
                    formRole = uiState.formRole,
                    onFormRoleChanged = { viewModel.onFormRoleChanged(it) },
                    onCreateClick = { /* create! */ }
                )
            }
        }
    }
}

@Composable
private fun AdminTeamMemberListItem(member: AdminTeamMemberItem) {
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
                Text(text = member.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = member.email, fontSize = 12.sp, color = Color.DarkGray)
            }

            OutlinedButton(
                onClick = { /* Bloquear */ },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text("Bloquear", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AdminTeamCreatePanel(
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
        OutlinedTextField(
            value = formConfirmPassword, onValueChange = onFormConfirmPasswordChanged,
            placeholder = { Text("Confirmar Password") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )

        // Seleção de Cargo
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Cargo:", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = formRole == "Gestor",
                    onClick = { onFormRoleChanged("Gestor") },
                    colors = RadioButtonDefaults.colors(selectedColor = cor_primaria)
                )
                Text("Gestor", fontSize = 14.sp)
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = formRole == "Técnico",
                    onClick = { onFormRoleChanged("Técnico") },
                    colors = RadioButtonDefaults.colors(selectedColor = cor_primaria)
                )
                Text("Técnico", fontSize = 14.sp)
            }
        }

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
