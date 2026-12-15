package ocorrencias.grupo2.pda.estga

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.components.TopBar
import ocorrencias.grupo2.pda.estga.components.TopBarComponent
import ocorrencias.grupo2.pda.estga.presentation.raiz.DesktopViewModel
import ocorrencias.grupo2.pda.estga.presentation.raiz.DestinoDesktop
import ocorrencias.grupo2.pda.estga.screens.DesktopLoginScreen
import ocorrencias.grupo2.pda.estga.screens.DesktopLoginViewModel
import ocorrencias.grupo2.pda.estga.services.DesktopServices
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun DesktopApp(
    vm: DesktopViewModel,
    services: DesktopServices = remember { DesktopServices() },
) {
    val destino by vm.destino.collectAsState()
    val rootError by vm.erro.collectAsState()
    val session by vm.apis.client.sessionStore.session.collectAsState()
    var showProfileDialog by remember(destino) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = cor_fundo_feed,
    ) {
        key(vm, destino) {
            when (destino) {
                DestinoDesktop.Login -> {
                    val loginViewModel = remember(vm) {
                        DesktopLoginViewModel(
                            auth = vm.apis.auth,
                            sessionStore = vm.apis.client.sessionStore,
                        )
                    }
                    DisposableEffect(loginViewModel) {
                        onDispose { loginViewModel.limpar() }
                    }
                    DesktopLoginScreen(
                        viewModel = loginViewModel,
                        externalError = rootError,
                        onClearExternalError = vm::limparErro,
                    )
                }

                DestinoDesktop.Entidade -> EntityPanel(
                    user = session?.user,
                    serverUrl = services.serverUrl,
                    onProfileClick = { showProfileDialog = true },
                    onLogoutClick = vm::terminarSessao,
                )

                DestinoDesktop.Gestor -> PlatformManagerPanel(
                    user = session?.user,
                    serverUrl = services.serverUrl,
                    onProfileClick = { showProfileDialog = true },
                    onLogoutClick = vm::terminarSessao,
                )
            }
        }

        val currentUser = session?.user
        if (showProfileDialog && currentUser != null) {
            ProfileDialog(
                user = currentUser,
                onDismiss = { showProfileDialog = false },
            )
        }
    }
}

@Composable
fun EntityPanel(
    user: AuthUserResponse?,
    serverUrl: String,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    RoleWorkspaceShell(
        user = user,
        title = "Painel de Gestor de Entidade",
        subtitle = "Área de gestão de ocorrências, equipas técnicas e respostas da entidade.",
        serverUrl = serverUrl,
        onProfileClick = onProfileClick,
        onLogoutClick = onLogoutClick,
    )
}

@Composable
fun PlatformManagerPanel(
    user: AuthUserResponse?,
    serverUrl: String,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    RoleWorkspaceShell(
        user = user,
        title = "Painel de Gestor da Plataforma",
        subtitle = "Área de administração global de entidades, categorias, utilizadores e ocorrências.",
        serverUrl = serverUrl,
        onProfileClick = onProfileClick,
        onLogoutClick = onLogoutClick,
    )
}

@Composable
private fun RoleWorkspaceShell(
    user: AuthUserResponse?,
    title: String,
    subtitle: String,
    serverUrl: String,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopBar(
            user = user,
            onProfileClick = onProfileClick,
            onLogoutClick = onLogoutClick,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = cor_preto,
                    )
                    Text(
                        text = subtitle,
                        fontSize = 14.sp,
                        color = cor_texto_secundario,
                    )
                    if (user != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Sessão ativa: ${user.name} (${user.email})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "Servidor: $serverUrl",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileDialog(
    user: AuthUserResponse,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("A minha conta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nome: ${user.name}", fontSize = 14.sp)
                Text("Email: ${user.email}", fontSize = 14.sp)
                Text(
                    "Papel: ${TopBarComponent.formatRoleLabel(user.role)}",
                    fontSize = 14.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
    )
}
