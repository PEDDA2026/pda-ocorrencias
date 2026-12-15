package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.background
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
fun DesktopAdminPlatformManagersScreen(
    viewModel: DesktopAdminPlatformManagersViewModel = viewModel { DesktopAdminPlatformManagersViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.GESTORES_PLATAFORMA,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA (Simples)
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
                    items(uiState.managers, key = { it.id }) { manager ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(text = manager.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(text = manager.email, fontSize = 12.sp, color = Color.DarkGray)
                            }
                        }
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Apenas Criar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                AdminPlatformManagerCreatePanel(
                    formName = uiState.formName,
                    onFormNameChanged = { viewModel.onFormNameChanged(it) },
                    formEmail = uiState.formEmail,
                    onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                    formPassword = uiState.formPassword,
                    onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                    formConfirmPassword = uiState.formConfirmPassword,
                    onFormConfirmPasswordChanged = { viewModel.onFormConfirmPasswordChanged(it) },
                    onCreateClick = { /* logica criar conta */ }
                )
            }
        }
    }
}

@Composable
private fun AdminPlatformManagerCreatePanel(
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
        Text("Criar Conta", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)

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
