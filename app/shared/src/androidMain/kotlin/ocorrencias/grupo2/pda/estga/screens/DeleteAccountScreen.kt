package ocorrencias.grupo2.pda.estga.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.presentation.contas.ProfileViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun DeleteAccountScreen(
    viewModel: ProfileViewModel,
    onCancelClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val scrollState = rememberScrollState()
    val canInteract = !state.isDeletingAccount

    val handleCancel: () -> Unit = {
        if (canInteract) {
            viewModel.clearDeleteError()
            onCancelClick()
        }
    }

    BackHandler(onBack = handleCancel)

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = { DeleteAccountTopBar() },
            bottomBar = {
                AppBottomBar(
                    selectedTab = MainNavTab.PERFIL,
                    onTabSelected = { tab ->
                        if (canInteract) {
                            viewModel.clearDeleteError()
                            onTabSelected(tab)
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    text = "Tens a certeza de que queres apagar a tua conta?",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )

                Text(
                    text = "Ao apagares a tua conta, deixas de ter acesso ao teu perfil e aos dados associados.",
                    fontSize = 14.sp,
                    color = cor_texto_secundario,
                    lineHeight = 20.sp,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, cor_borda_input.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = state.savedName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_preto,
                        )
                        Text(
                            text = state.savedEmail,
                            fontSize = 13.sp,
                            color = cor_texto_secundario,
                        )
                    }
                }

                Text(
                    text = "Esta ação é irreversível.",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD32F2F),
                )

                Text(
                    text = "Os teus dados pessoais serão anonimizados nos termos do RGPD e não será possível recuperar a tua conta depois de a apagares.",
                    fontSize = 14.sp,
                    color = cor_texto_secundario,
                    lineHeight = 20.sp,
                )

                state.deleteError?.let { error ->
                    MessageBanner(type = MessageType.ERROR, text = error)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = handleCancel,
                        enabled = canInteract,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, cor_borda_input),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_preto),
                    ) {
                        Text("Cancelar e manter conta", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }

                    Button(
                        onClick = viewModel::deleteAccount,
                        enabled = canInteract,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    ) {
                        if (state.isDeletingAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("A apagar...", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        } else {
                            Text("Apagar a minha conta", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DeleteAccountTopBar() {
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
                text = "Confirmar eliminação",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
        }
    }
}
