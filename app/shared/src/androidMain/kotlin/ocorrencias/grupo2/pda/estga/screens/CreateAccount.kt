package ocorrencias.grupo2.pda.estga.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import ocorrencias.grupo2.pda.estga.presentation.contas.CreateAccountField
import ocorrencias.grupo2.pda.estga.presentation.contas.CreateAccountViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import pdaocorrencias.app.shared.generated.resources.Res
import pdaocorrencias.app.shared.generated.resources.logo_ocorrencias

@Composable
fun CreateAccountScreen(
    viewModel: CreateAccountViewModel,
    onNavigateToLogin: () -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val canEdit = !state.isSubmitting
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    AppTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(Res.drawable.logo_ocorrencias),
                    contentDescription = "Ocorrências PT",
                    modifier = Modifier
                        .width(220.dp)
                        .padding(bottom = 32.dp),
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Cria a tua conta.\nFaz a diferença.",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 30.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Junta-te e reporta ocorrências.",
                        fontSize = 14.sp,
                        color = Color.Gray,
                    )
                }

                if (!state.generalError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    MessageBanner(
                        type = MessageType.ERROR,
                        text = state.generalError.orEmpty(),
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                LabeledField(
                    label = "Nome",
                    value = state.name,
                    onValueChange = { viewModel.updateField(CreateAccountField.NAME, it) },
                    error = state.fieldErrors[CreateAccountField.NAME],
                    placeholder = "Insira o seu nome",
                    enabled = canEdit,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    inlineLabel = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                LabeledField(
                    label = "Email",
                    value = state.email,
                    onValueChange = { viewModel.updateField(CreateAccountField.EMAIL, it) },
                    error = state.fieldErrors[CreateAccountField.EMAIL],
                    placeholder = "Insira o seu email",
                    enabled = canEdit,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    inlineLabel = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                LabeledField(
                    label = "Password",
                    value = state.password,
                    onValueChange = { viewModel.updateField(CreateAccountField.PASSWORD, it) },
                    error = state.fieldErrors[CreateAccountField.PASSWORD],
                    placeholder = "Crie uma password (mín. 8 caracteres)",
                    enabled = canEdit,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            enabled = canEdit,
                        ) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = if (showPassword) {
                                    "Ocultar password"
                                } else {
                                    "Mostrar password"
                                },
                            )
                        }
                    },
                    inlineLabel = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                LabeledField(
                    label = "Confirmar password",
                    value = state.confirmPassword,
                    onValueChange = { viewModel.updateField(CreateAccountField.CONFIRM_PASSWORD, it) },
                    error = state.fieldErrors[CreateAccountField.CONFIRM_PASSWORD],
                    placeholder = "Repita a password",
                    enabled = canEdit,
                    visualTransformation = if (showConfirmPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = { showConfirmPassword = !showConfirmPassword },
                            enabled = canEdit,
                        ) {
                            Icon(
                                imageVector = if (showConfirmPassword) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = if (showConfirmPassword) {
                                    "Ocultar confirmação de password"
                                } else {
                                    "Mostrar confirmação de password"
                                },
                            )
                        }
                    },
                    inlineLabel = true,
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        showPassword = false
                        showConfirmPassword = false
                        viewModel.createAccount()
                    },
                    enabled = canEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("A criar conta…", fontSize = 16.sp)
                    } else {
                        Text("Criar conta", fontSize = 16.sp)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Já tem conta? ", fontSize = 14.sp)
                    TextButton(
                        onClick = onNavigateToLogin,
                        enabled = canEdit,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text(
                            text = "Entrar",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }

                TextButton(
                    onClick = onContinueAsGuest,
                    enabled = canEdit,
                ) {
                    Text(
                        text = "Continuar como visitante",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
            }
        }
    }
}
