package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.LabeledField
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.presentation.contas.ProfileViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onChangePasswordClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val scrollState = rememberScrollState()
    val canInteract = !state.isSavingProfile

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = { ProfileTopBar() },
            bottomBar = {
                AppBottomBar(
                    selectedTab = MainNavTab.PERFIL,
                    onTabSelected = { tab -> if (canInteract) onTabSelected(tab) },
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
                if (!state.isAuthenticated) {
                    Text(
                        text = "Inicia sessão para veres e editares os dados da tua conta.",
                        color = cor_preto,
                    )
                } else {
                    Text(
                        text = "Os teus dados",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = cor_preto,
                    )

                    state.profileError?.let { error ->
                        MessageBanner(type = MessageType.ERROR, text = error)
                    }

                    state.profileSuccess?.let { success ->
                        MessageBanner(type = MessageType.SUCCESS, text = success)
                    }

                    LabeledField(
                        label = "Nome",
                        value = state.name,
                        onValueChange = viewModel::onNameChanged,
                        placeholder = "Nome completo",
                        enabled = canInteract,
                    )

                    LabeledField(
                        label = "Email",
                        value = state.email,
                        onValueChange = viewModel::onEmailChanged,
                        placeholder = "email@exemplo.pt",
                        enabled = canInteract,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = viewModel::cancelProfileEdit,
                            enabled = canInteract && (
                                state.hasProfileChanges ||
                                    state.profileError != null ||
                                    state.profileSuccess != null
                                ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, cor_borda_input),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancelar", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        Button(
                            onClick = viewModel::saveProfile,
                            enabled = canInteract,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                        ) {
                            if (state.isSavingProfile) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("A guardar...", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guardar", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                            }
                        }
                    }

                    HorizontalDivider(color = cor_borda_input.copy(alpha = 0.5f))

                    OutlinedButton(
                        onClick = {
                            viewModel.resetPasswordForm()
                            onChangePasswordClick()
                        },
                        enabled = canInteract,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, cor_borda_input),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_preto),
                    ) {
                        Icon(Icons.Rounded.LockReset, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Trocar password", fontWeight = FontWeight.Medium, fontSize = 16.sp)
                    }
                }

                OutlinedButton(
                    onClick = onLogoutClick,
                    enabled = canInteract,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, cor_primaria),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_primaria),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (state.isAuthenticated) "Terminar sessão" else "Iniciar sessão",
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    )
                }

                if (state.isAuthenticated) {
                    Button(
                        onClick = {
                            viewModel.clearDeleteError()
                            onDeleteAccountClick()
                        },
                        enabled = canInteract,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    ) {
                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Apagar conta", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ProfileTopBar() {
    Surface(
        color = Color.White,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = "Perfil",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
        }
    }
}
