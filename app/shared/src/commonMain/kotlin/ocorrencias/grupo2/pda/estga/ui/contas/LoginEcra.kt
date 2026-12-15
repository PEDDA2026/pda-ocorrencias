package ocorrencias.grupo2.pda.estga.ui.contas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.LabeledField
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.presentation.contas.LoginViewModel

@Composable
fun LoginEcra(
    vm: LoginViewModel,
    aoVisitante: (() -> Unit)? = null,
    aoCriarConta: (() -> Unit)? = null,
    desktop: Boolean = false,
    erroExterno: String? = null,
    limparErroExterno: () -> Unit = {},
    rodape: @Composable () -> Unit = {},
) {
    val estado by vm.estado.collectAsState()
    val erro = estado.erro ?: erroExterno
    val podeEditar = !estado.aEnviar
    var mostrarPassword by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (desktop && !erro.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            MessageBanner(type = MessageType.ERROR, text = erro)
        }
        Spacer(Modifier.height(24.dp))

        LabeledField(
            label = "Email",
            value = estado.email,
            onValueChange = {
                limparErroExterno()
                vm.alterarEmail(it)
            },
            enabled = podeEditar,
            placeholder = if (desktop) "gestor@entidade.pt" else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            rotuloInterno = !desktop,
        )

        Spacer(Modifier.height(16.dp))

        LabeledField(
            label = if (desktop) "Palavra-passe" else "Password",
            value = estado.password,
            onValueChange = {
                limparErroExterno()
                vm.alterarPassword(it)
            },
            enabled = podeEditar,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (mostrarPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = { mostrarPassword = !mostrarPassword },
                    enabled = podeEditar,
                ) {
                    Icon(
                        imageVector = if (mostrarPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (mostrarPassword) "Ocultar palavra-passe" else "Mostrar palavra-passe",
                    )
                }
            },
            rotuloInterno = !desktop,
        )

        Spacer(Modifier.height(if (desktop) 28.dp else 24.dp))
        if (!desktop && !erro.isNullOrBlank()) {
            Text(
                text = erro,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = {
                mostrarPassword = false
                limparErroExterno()
                vm.entrar()
            },
            enabled = estado.podeEntrar,
            modifier = Modifier.fillMaxWidth().height(if (desktop) 48.dp else 50.dp),
            shape = if (desktop) RoundedCornerShape(8.dp) else ButtonDefaults.shape,
        ) {
            if (desktop && estado.aEnviar) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(10.dp))
            }

            val texto = when {
                !estado.aEnviar -> "Entrar"
                desktop -> "A iniciar sessão..."
                else -> "A iniciar sessão…"
            }
            Text(
                text = texto,
                fontSize = if (desktop) 15.sp else 16.sp,
                fontWeight = if (desktop) FontWeight.Bold else null,
                color = if (desktop && estado.aEnviar) MaterialTheme.colorScheme.onPrimary else Color.Unspecified,
            )
        }

        aoCriarConta?.let { criarConta ->
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ainda não tem conta? ", fontSize = 14.sp)
                TextButton(onClick = criarConta, enabled = podeEditar, contentPadding = PaddingValues(0.dp)) {
                    Text("Criar conta", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        aoVisitante?.let { visitante ->
            TextButton(onClick = visitante, enabled = podeEditar) {
                Text("Continuar como visitante", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            }
        }

        rodape()
    }
}
