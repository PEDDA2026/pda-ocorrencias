package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.navigation.LocalDesktopNavigator
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopAdminLayout(
    selectedTab: AdminNavTab?,
    onTabSelected: (AdminNavTab) -> Unit,
    onLogoutClick: () -> Unit,
    onProfileClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val navigator = LocalDesktopNavigator.current
    val canGoBack = navigator?.canGoBack?.collectAsState()?.value ?: false
    val canGoForward = navigator?.canGoForward?.collectAsState()?.value ?: false

    AppTheme {
        Scaffold(
            containerColor = Color.White,
            topBar = {
                AdminTopBar(
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    onBackClick = { navigator?.goBack() },
                    onForwardClick = { navigator?.goForward() },
                    onLogoutClick = onLogoutClick,
                    onProfileClick = onProfileClick
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Sidebar
                AdminSideBar(
                    selectedTab = selectedTab,
                    onTabSelected = onTabSelected,
                    modifier = Modifier.width(96.dp).fillMaxHeight()
                )

                // Divisória Subtil
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0xFFEEEEEE)))

                // Conteúdo principal
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(16.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun AdminTopBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(cor_primaria)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Voltar",
                tint = if (canGoBack) Color.White else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp).clickable(enabled = canGoBack) { onBackClick() }
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Avançar",
                tint = if (canGoForward) Color.White else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp).clickable(enabled = canGoForward) { onForwardClick() }
            )
            Text(
                text = "Gestão da Plataforma",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Botão Perfil
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { onProfileClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Perfil",
                    tint = cor_primaria,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Botão Sair
            OutlinedButton(
                onClick = onLogoutClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text("Sair", fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun AdminSideBar(
    selectedTab: AdminNavTab?,
    onTabSelected: (AdminNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color.White)
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AdminNavTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val icon = when (tab) {
                AdminNavTab.OCORRENCIAS -> Icons.Outlined.Assignment
                AdminNavTab.UTILIZADORES -> Icons.Outlined.Person
                AdminNavTab.CATEGORIAS -> Icons.Outlined.Category
                AdminNavTab.ENTIDADES -> Icons.Outlined.AccountBalance
                AdminNavTab.GESTORES_PLATAFORMA -> Icons.Outlined.SupervisorAccount
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) cor_fundo_feed else Color.Transparent)
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (isSelected) cor_primaria else Color.DarkGray,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = tab.label,
                    fontSize = 9.sp,
                    color = if (isSelected) cor_primaria else Color.DarkGray,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
