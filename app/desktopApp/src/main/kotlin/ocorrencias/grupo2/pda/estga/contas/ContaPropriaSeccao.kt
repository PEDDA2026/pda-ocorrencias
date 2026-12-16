package ocorrencias.grupo2.pda.estga.contas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import ocorrencias.grupo2.pda.estga.presentation.contas.ContaPropriaCampo
import ocorrencias.grupo2.pda.estga.presentation.contas.ContaPropriaViewModel
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun ContaPropriaSeccao(
    vm: ContaPropriaViewModel,
    aoFechar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val estado by vm.estado.collectAsState()
    var showCurrentPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmation by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopStart,
    ) {
        Surface(
            modifier = Modifier.width(520.dp),
            shape = RoundedCornerShape(12.dp),
            color = cor_fundo_feed,
            tonalElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Editar Conta",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )

                estado.erro?.let { mensagemErro ->
                    MessageBanner(
                        type = MessageType.ERROR,
                        text = mensagemErro,
                    )
                }

                if (estado.sucesso) {
                    MessageBanner(
                        type = MessageType.SUCCESS,
                        text = "Alterações guardadas com sucesso.",
                    )
                }

                LabeledField(
                    label = "Nome",
                    value = estado.nome,
                    onValueChange = { vm.alterar(ContaPropriaCampo.NOME, it) },
                    placeholder = "Nome completo",
                    enabled = !estado.aGuardar,
                )

                LabeledField(
                    label = "Email",
                    value = estado.email,
                    onValueChange = { vm.alterar(ContaPropriaCampo.EMAIL, it) },
                    placeholder = "email@exemplo.pt",
                    enabled = !estado.aGuardar,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )

                HorizontalDivider(color = Color(0xFFE0E0E0))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Alterar password (opcional)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cor_preto,
                    )
                    Text(
                        text = "Deixe estes campos vazios se não pretender alterar a password.",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }

                PasswordInputField(
                    label = "Password atual",
                    value = estado.passwordAtual,
                    onValueChange = { vm.alterar(ContaPropriaCampo.PASSWORD_ATUAL, it) },
                    visible = showCurrentPassword,
                    onToggleVisibility = { showCurrentPassword = !showCurrentPassword },
                    enabled = !estado.aGuardar,
                )

                PasswordInputField(
                    label = "Nova password",
                    value = estado.novaPassword,
                    onValueChange = { vm.alterar(ContaPropriaCampo.NOVA_PASSWORD, it) },
                    visible = showNewPassword,
                    onToggleVisibility = { showNewPassword = !showNewPassword },
                    enabled = !estado.aGuardar,
                    placeholder = "Mínimo 8 caracteres",
                )

                PasswordInputField(
                    label = "Confirmar nova password",
                    value = estado.confirmacao,
                    onValueChange = { vm.alterar(ContaPropriaCampo.CONFIRMACAO, it) },
                    visible = showConfirmation,
                    onToggleVisibility = { showConfirmation = !showConfirmation },
                    enabled = !estado.aGuardar,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            vm.cancelar()
                            aoFechar()
                        },
                        enabled = !estado.aGuardar,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancelar")
                    }

                    Button(
                        onClick = vm::aplicar,
                        enabled = !estado.aGuardar,
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        if (estado.aGuardar) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("A guardar...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Aplicar",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Aplicar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    enabled: Boolean,
    placeholder: String = "********",
) {
    LabeledField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        enabled = enabled,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(
                onClick = onToggleVisibility,
                enabled = enabled,
            ) {
                Icon(
                    imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visible) "Ocultar password" else "Mostrar password",
                )
            }
        },
    )
}
