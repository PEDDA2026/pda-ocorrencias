package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.EntityTeamMemberDto
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopManagerGestoresScreen(
    viewModel: DesktopManagerGestoresViewModel,
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.GESTORES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA DE GESTORES DA ENTIDADE
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Pesquisar nome ou email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )

                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }
                uiState.actionMessage?.let {
                    MessageBanner(type = MessageType.SUCCESS, text = it)
                }

                when {
                    uiState.isLoading && uiState.gestores.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.gestores.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sem gestores encontrados.", fontSize = 14.sp, color = Color.DarkGray)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(uiState.gestores, key = { it.id }) { gestor ->
                                GestorListItem(gestor = gestor)
                            }
                        }
                    }
                }
            }

            // Direita - CRIAR NOVO GESTOR DA ENTIDADE (sem edição de pares)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Criar gestor da entidade", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    Text(
                        text = "Podes criar novos gestores para a tua entidade. Para editar a tua própria conta usa o Perfil.",
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                    )

                    OutlinedTextField(
                        value = uiState.formName,
                        onValueChange = viewModel::onFormNameChanged,
                        label = { Text("Nome") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                    )
                    OutlinedTextField(
                        value = uiState.formEmail,
                        onValueChange = viewModel::onFormEmailChanged,
                        label = { Text("Email") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                    )
                    OutlinedTextField(
                        value = uiState.formPassword,
                        onValueChange = viewModel::onFormPasswordChanged,
                        label = { Text("Password inicial") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                    )
                    OutlinedTextField(
                        value = uiState.formConfirmPassword,
                        onValueChange = viewModel::onFormConfirmPasswordChanged,
                        label = { Text("Confirmar password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(
                            onClick = { viewModel.createGestor() },
                            enabled = !uiState.isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Criar gestor", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (uiState.isSubmitting) "A criar..." else "Criar conta")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GestorListItem(gestor: EntityTeamMemberDto) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = gestor.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                if (gestor.isBlocked) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFFEBEE)) {
                        Text(
                            text = "Bloqueado",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = gestor.email, fontSize = 12.sp, color = Color.DarkGray)
        }
    }
}
