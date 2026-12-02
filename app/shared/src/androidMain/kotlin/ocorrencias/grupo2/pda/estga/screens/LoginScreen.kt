package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.jetbrains.compose.resources.painterResource

import ocorrencias.grupo2.pda.estga.theme.AppTheme
import pdaocorrencias.app.shared.generated.resources.Res
import pdaocorrencias.app.shared.generated.resources.logo_ocorrencias
// ----------------------------------------

@Composable
fun LoginScreen(
    viewModel: LoginViewModel = viewModel { LoginViewModel() },
    onNavigateToCreateAccount: () -> Unit = {},
    onNavigateToFeed: () -> Unit = {},
) {
    val email by viewModel.email.collectAsState()
    val password by viewModel.password.collectAsState()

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

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { viewModel.onEmailChanged(it) },
                    label = { Text("Email") },
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { viewModel.onPasswordChanged(it) },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        viewModel.onLoginClicked()
                        onNavigateToFeed()
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text("Entrar", fontSize = 16.sp)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ainda não tem conta? ", fontSize = 14.sp)
                    TextButton(onClick = onNavigateToCreateAccount , contentPadding = PaddingValues(0.dp)) {
                        Text("Criar conta", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    }
                }

                TextButton(onClick = onNavigateToFeed) {
                    Text("Continuar como visitante", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
            }
        }
    }
}