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
fun LoginForm(
    vm: LoginViewModel,
    onContinueAsGuest: (() -> Unit)? = null,
    onCreateAccount: (() -> Unit)? = null,
    desktop: Boolean = false,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    val state by vm.state.collectAsState()
    val error = state.error ?: externalError
    val canEdit = !state.isSubmitting
    var showPassword by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (desktop && !error.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            MessageBanner(type = MessageType.ERROR, text = error)
        }
        Spacer(Modifier.height(24.dp))

        LabeledField(
            label = "Email",
            value = state.email,
            onValueChange = {
                onClearExternalError()
                vm.onEmailChanged(it)
            },
            enabled = canEdit,
            placeholder = if (desktop) "gestor@entidade.pt" else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            inlineLabel = !desktop,
        )

        Spacer(Modifier.height(16.dp))

        LabeledField(
            label = if (desktop) "Palavra-passe" else "Password",
            value = state.password,
            onValueChange = {
                onClearExternalError()
                vm.onPasswordChanged(it)
            },
            enabled = canEdit,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (showPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = { showPassword = !showPassword },
                    enabled = canEdit,
                ) {
                    Icon(
                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "Ocultar palavra-passe" else "Mostrar palavra-passe",
                    )
                }
            },
            inlineLabel = !desktop,
        )

        Spacer(Modifier.height(if (desktop) 28.dp else 24.dp))
        if (!desktop && !error.isNullOrBlank()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = {
                showPassword = false
                onClearExternalError()
                vm.submitLogin()
            },
            enabled = state.canSubmit,
            modifier = Modifier.fillMaxWidth().height(if (desktop) 48.dp else 50.dp),
            shape = if (desktop) RoundedCornerShape(8.dp) else ButtonDefaults.shape,
        ) {
            if (desktop && state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(10.dp))
            }

            val label = when {
                !state.isSubmitting -> "Entrar"
                desktop -> "A iniciar sessão..."
                else -> "A iniciar sessão…"
            }
            Text(
                text = label,
                fontSize = if (desktop) 15.sp else 16.sp,
                fontWeight = if (desktop) FontWeight.Bold else null,
                color = if (desktop && state.isSubmitting) MaterialTheme.colorScheme.onPrimary else Color.Unspecified,
            )
        }

        onCreateAccount?.let { createAccount ->
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ainda não tem conta? ", fontSize = 14.sp)
                TextButton(onClick = createAccount, enabled = canEdit, contentPadding = PaddingValues(0.dp)) {
                    Text("Criar conta", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        onContinueAsGuest?.let { continueAsGuest ->
            TextButton(onClick = continueAsGuest, enabled = canEdit) {
                Text("Continuar como visitante", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
            }
        }

        footer()
    }
}
