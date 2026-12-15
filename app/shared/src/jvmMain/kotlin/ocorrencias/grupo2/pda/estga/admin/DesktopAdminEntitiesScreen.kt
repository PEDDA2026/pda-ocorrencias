package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopAdminEntitiesScreen(
    viewModel: DesktopAdminEntitiesViewModel = viewModel { DesktopAdminEntitiesViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {},
    onTeamClick: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.ENTIDADES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA DE ENTIDADES
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    )
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.entities, key = { it.id }) { entity ->
                        val isSelected = when (val state = uiState.rightPanelState) {
                            is AdminEntitiesRightPanelState.Edit -> state.entity.id == entity.id
                            else -> false
                        }

                        AdminEntityListItem(
                            entity = entity,
                            isSelected = isSelected,
                            onTeamClick = onTeamClick,
                            onClick = {
                                if (isSelected) viewModel.resetToCreateMode()
                                else viewModel.onEntitySelected(entity)
                            }
                        )
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Criar/Editar Entidade)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                val isEditMode = uiState.rightPanelState is AdminEntitiesRightPanelState.Edit

                AdminEntityPanel(
                    isEditMode = isEditMode,
                    formName = uiState.formName,
                    onFormNameChanged = { viewModel.onFormNameChanged(it) },
                    formEmail = uiState.formEmail,
                    onFormEmailChanged = { viewModel.onFormEmailChanged(it) },
                    formPassword = uiState.formPassword,
                    onFormPasswordChanged = { viewModel.onFormPasswordChanged(it) },
                    availableCategories = uiState.availableCategories,
                    selectedCategories = uiState.formSelectedCategories,
                    onCategoryToggle = { viewModel.toggleCategory(it) },
                    actionAreas = uiState.formActionAreas,
                    onCancelClick = { viewModel.resetToCreateMode() },
                    onSaveClick = { viewModel.resetToCreateMode() }
                )
            }
        }
    }
}

@Composable
private fun AdminEntityListItem(
    entity: AdminEntityItem,
    isSelected: Boolean,
    onTeamClick: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = entity.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Equipa",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1976D2),
                    modifier = Modifier.clickable { onTeamClick() }
                )

                OutlinedButton(
                    onClick = { /* Bloquear entidade */ },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                    border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Bloquear", fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminEntityPanel(
    isEditMode: Boolean,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formEmail: String,
    onFormEmailChanged: (String) -> Unit,
    formPassword: String,
    onFormPasswordChanged: (String) -> Unit,
    availableCategories: List<String>,
    selectedCategories: Set<String>,
    onCategoryToggle: (String) -> Unit,
    actionAreas: List<String>,
    onCancelClick: () -> Unit,
    onSaveClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = if (isEditMode) "Editar conta Entidades" else "Criar conta Entidades",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }

        item {
            OutlinedTextField(
                value = formName, onValueChange = onFormNameChanged,
                placeholder = { Text("Nome") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
            )
        }
        item {
            OutlinedTextField(
                value = formEmail, onValueChange = onFormEmailChanged,
                placeholder = { Text("Email") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
            )
        }
        item {
            OutlinedTextField(
                value = if (isEditMode) "********" else formPassword,
                onValueChange = onFormPasswordChanged,
                placeholder = { Text("Password inicial") },
                modifier = Modifier.fillMaxWidth(), singleLine = true, readOnly = isEditMode,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
            )
        }

        // Categorias Seleccionáveis (FlowRow para envolver as tags tipo Chip)
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableCategories.forEach { cat ->
                    val isSelected = selectedCategories.contains(cat)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
                        border = if (isSelected) null else BorderStroke(1.dp, Color.LightGray),
                        modifier = Modifier.clickable { onCategoryToggle(cat) }
                    ) {
                        Text(
                            text = cat,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color(0xFF2E7D32) else Color.DarkGray, // Verde escuro para texto se ativo
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        item {
            Text("Áreas de atuação", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(4.dp))
            Text("A entidade só pode assumir ocorrências nas áreas associadas.", fontSize = 12.sp, color = Color.DarkGray)
        }

        // Mock de Tabela / Areas de atuação em Edição
        if (actionAreas.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Distrito", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Concelho", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Freguesia", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        actionAreas.forEach { area ->
                            val parts = area.split(" - ")
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(parts.getOrNull(0) ?: "", fontSize = 12.sp)
                                Text(parts.getOrNull(1) ?: "", fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(parts.getOrNull(2) ?: "", fontSize = 12.sp)
                                    Text("Remover", fontSize = 11.sp, color = Color.Blue, textDecoration = TextDecoration.Underline, modifier = Modifier.clickable { /* Remove */ })
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mock Seletores de Área
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Distrito", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Color.LightGray), color = Color.White, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) { Text("selecionar ▾", fontSize = 13.sp) }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Concelho", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Color.LightGray), color = Color.White, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) { Text("todos ▾", fontSize = 13.sp) }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Freguesia", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Color.LightGray), color = Color.White, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) { Text("todas ▾", fontSize = 13.sp) }
                    }
                }
            }
        }

        item {
            Text(
                text = "+ Adicionar área",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1976D2), // Azul
                modifier = Modifier.clickable { /* add */ }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (isEditMode) {
                    Button(
                        onClick = onCancelClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancelar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancelar")
                    }
                }

                Button(
                    onClick = onSaveClick,
                    colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Salvar", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isEditMode) "Salvar" else "Criar conta")
                }
            }
        }
    }
}
