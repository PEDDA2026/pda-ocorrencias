package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource

import ocorrencias.grupo2.pda.estga.presentation.contas.LoginViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.ui.contas.LoginForm
import pdaocorrencias.app.shared.generated.resources.Res
import pdaocorrencias.app.shared.generated.resources.logo_ocorrencias
// ----------------------------------------

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onNavigateToCreateAccount: () -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
) {
    AppTheme{
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background){
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(Res.drawable.logo_ocorrencias),
                    contentDescription = "Ocorrências PT",
                    modifier = Modifier.width(220.dp).padding(bottom = 32.dp)
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Reporta ocorrências\nna via publica.", fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Quem está perto confirma.", fontSize = 14.sp, color = Color.Gray)
                }

                LoginForm(
                    vm = viewModel,
                    onContinueAsGuest = onContinueAsGuest,
                    onCreateAccount = onNavigateToCreateAccount,
                    externalError = externalError,
                    onClearExternalError = onClearExternalError,
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
                }
            }
        }
    }
}
