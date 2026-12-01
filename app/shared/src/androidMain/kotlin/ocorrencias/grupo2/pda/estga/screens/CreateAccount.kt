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
fun CreateAccountScreen(viewModel: CreateAccountViewModel = viewModel{ CreateAccountViewModel() }, onNavigateToLogin: () -> Unit = {}){
    val nome by viewModel.nome.collectAsState()
    val email by viewModel.email.collectAsState()
    val password by viewModel.password.collectAsState()
    val confirmaPassword by viewModel.confirmaPassword.collectAsState()

    AppTheme{
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background){
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(Res.drawable.logo_ocorrencias),
                    contentDescription = "Ocorrências PT",
                    modifier = Modifier.width(220.dp).padding(bottom = 32.dp)
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Cria a tua conta.\n" +
                            "Faz a diferença.", fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Junta-te e reporta ocorrências.", fontSize = 14.sp, color = Color.Gray)
                }

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = nome,
                    onValueChange = { viewModel.onNomeChanged(it) },
                    label = { Text("Nome") },
                    placeholder = {Text("Insira o seu nome")},
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { viewModel.onEmailChanged(it) },
                    label = { Text("Email") },
                    placeholder = {Text("Insira o seu email")},
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true
                )

                //Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { viewModel.onPasswordChanged(it) },
                    label = { Text("Password") },
                    placeholder = {Text("Crie uma password")},
                    modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true
                )

                OutlinedTextField(
                    value = confirmaPassword,
                    onValueChange = { viewModel.onConfirmaPasswordChanged(it) },
                    label = { Text("Confirmar password") },
                    placeholder = {Text("Repita a password")},
                    modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(onClick = { /**/ }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("Criar Conta", fontSize = 16.sp)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Já tem conta? ", fontSize = 14.sp)
                    TextButton(onClick = onNavigateToLogin, contentPadding = PaddingValues(0.dp)) {
                        Text("Entrar", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    }
                }

                TextButton(onClick = { /* falta criar logica no LoginView Model :) */ }) {
                    Text("Continuar como visitante", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
            }
        }
    }
}