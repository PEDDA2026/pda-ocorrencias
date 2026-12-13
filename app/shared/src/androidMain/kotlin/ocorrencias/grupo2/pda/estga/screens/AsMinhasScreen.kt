package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto

@Composable
fun AsMinhasScreen(
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                Surface(color = Color.White, shadowElevation = 1.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "As minhas ocorrências",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_preto,
                        )
                    }
                }
            },
            bottomBar = {
                AppBottomBar(
                    selectedTab = MainNavTab.AS_MINHAS,
                    onTabSelected = onTabSelected,
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "As minhas ocorrências (Em breve)",
                    fontSize = 16.sp,
                    color = Color.Gray,
                )
            }
        }
    }
}
