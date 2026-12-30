package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopAdminCategoriesScreen(
    viewModel: DesktopAdminCategoriesViewModel,
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.CATEGORIAS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA DE CATEGORIAS
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = { viewModel.resetToCreateMode() },
                    colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nova categoria", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Nova categoria", fontWeight = FontWeight.Bold)
                }

                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }
                uiState.actionMessage?.let {
                    MessageBanner(type = MessageType.SUCCESS, text = it)
                }

                when {
                    uiState.isLoading && uiState.categories.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.categories.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sem categorias registadas.", fontSize = 14.sp, color = Color.DarkGray)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.categories, key = { it.id }) { category ->
                                val isSelected = when (val state = uiState.rightPanelState) {
                                    is AdminCategoriesRightPanelState.Edit -> state.category.id == category.id
                                    AdminCategoriesRightPanelState.Create -> false
                                }

                                AdminCategoryListItem(
                                    category = category,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (isSelected) {
                                            viewModel.resetToCreateMode()
                                        } else {
                                            viewModel.onCategorySelected(category)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Direita - PAINEL DE AÇÃO (Criar/Editar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp),
            ) {
                val isEdit = uiState.rightPanelState is AdminCategoriesRightPanelState.Edit
                AdminCategoryFormPanel(
                    isEditMode = isEdit,
                    formName = uiState.formName,
                    onFormNameChanged = viewModel::onFormNameChanged,
                    formRadiusMeters = uiState.formRadiusMeters,
                    onFormRadiusMetersChanged = viewModel::onFormRadiusMetersChanged,
                    isSubmitting = uiState.isSubmitting,
                    onCancelClick = viewModel::resetToCreateMode,
                    onSaveClick = viewModel::saveCategory,
                )
            }
        }
    }
}

@Composable
private fun AdminCategoryListItem(
    category: CategoryDto,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
        border = if (isSelected) BorderStroke(1.dp, Color.Black) else BorderStroke(1.dp, Color(0xFFE5E7EB)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = category.category,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.Black,
                modifier = Modifier.weight(1f),
            )

            Text(
                text = "raio ${DesktopAdminCategoriesViewModel.formatRadius(category.radiusMeters)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1976D2),
                modifier = Modifier.padding(start = 16.dp),
            )
        }
    }
}

@Composable
private fun AdminCategoryFormPanel(
    isEditMode: Boolean,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formRadiusMeters: String,
    onFormRadiusMetersChanged: (String) -> Unit,
    isSubmitting: Boolean,
    onCancelClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = if (isEditMode) "Editar Categoria" else "Criar Categoria",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
        )

        OutlinedTextField(
            value = formName,
            onValueChange = onFormNameChanged,
            label = { Text("Nome da categoria") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )
        OutlinedTextField(
            value = formRadiusMeters,
            onValueChange = onFormRadiusMetersChanged,
            label = { Text("Raio de validação (metros)") },
            placeholder = { Text("Ex.: 1000") },
            supportingText = { Text("Entre 100 m e 100 000 m.") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            suffix = { Text("m", color = Color.Gray) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isEditMode) {
                Button(
                    onClick = onCancelClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(end = 12.dp),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancelar", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancelar")
                }
            }
            Button(
                onClick = onSaveClick,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                shape = RoundedCornerShape(20.dp),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Guardar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isSubmitting) "A guardar..." else "Guardar")
            }
        }
    }
}
