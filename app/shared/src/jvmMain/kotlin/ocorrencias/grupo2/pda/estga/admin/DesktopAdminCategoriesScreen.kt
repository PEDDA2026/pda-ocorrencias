package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopAdminCategoriesScreen(
    viewModel: DesktopAdminCategoriesViewModel = viewModel { DesktopAdminCategoriesViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.CATEGORIAS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA DE CATEGORIAS
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Botão "Nova Categoria"
                Button(
                    onClick = { viewModel.resetToCreateMode() },
                    colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Nova Categoria", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Nova categoria", fontWeight = FontWeight.Bold)
                }

                // Lista de Categorias
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.categories, key = { it.id }) { category ->
                        val isSelected = when (val state = uiState.rightPanelState) {
                            is AdminCategoriesRightPanelState.Edit -> state.category.id == category.id
                            else -> false
                        }

                        AdminCategoryListItem(
                            category = category,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelected) viewModel.resetToCreateMode()
                                else viewModel.onCategorySelected(category)
                            }
                        )
                    }
                }
            }

            // Direita - PAINEL DE ACÃO (Criar/Editar)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                when (val panelState = uiState.rightPanelState) {
                    is AdminCategoriesRightPanelState.Create -> AdminCategoryCreateMode(
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formDescription = uiState.formDescription,
                        onFormDescriptionChanged = { viewModel.onFormDescriptionChanged(it) },
                        formRadiusKm = uiState.formRadiusKm,
                        onFormRadiusChanged = { viewModel.onFormRadiusChanged(it) },
                        onCreateClick = { viewModel.resetToCreateMode() }
                    )
                    is AdminCategoriesRightPanelState.Edit -> AdminCategoryEditMode(
                        category = panelState.category,
                        formName = uiState.formName,
                        onFormNameChanged = { viewModel.onFormNameChanged(it) },
                        formDescription = uiState.formDescription,
                        onFormDescriptionChanged = { viewModel.onFormDescriptionChanged(it) },
                        formRadiusKm = uiState.formRadiusKm,
                        onFormRadiusChanged = { viewModel.onFormRadiusChanged(it) },
                        onCancelClick = { viewModel.resetToCreateMode() },
                        onApplyClick = { viewModel.resetToCreateMode() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminCategoryListItem(
    category: AdminCategoryItem,
    isSelected: Boolean,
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
            Column(modifier = Modifier.weight(1f)) {
                Text(text = category.nameWithIcon, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = category.description, fontSize = 12.sp, color = Color.DarkGray)
            }

            Text(
                text = "raio ${category.radiusKm} km",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1976D2), // Azul
                modifier = Modifier.padding(start = 16.dp)
            )
        }
    }
}

@Composable
private fun AdminCategoryCreateMode(
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formDescription: String,
    onFormDescriptionChanged: (String) -> Unit,
    formRadiusKm: String,
    onFormRadiusChanged: (String) -> Unit,
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Criar Categoria", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        
        OutlinedTextField(
            value = formName, onValueChange = onFormNameChanged,
            placeholder = { Text("Nome da categoria") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formDescription, onValueChange = onFormDescriptionChanged,
            placeholder = { Text("Descrição") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formRadiusKm, onValueChange = onFormRadiusChanged,
            placeholder = { Text("Raio em km") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            suffix = { Text("(km)", color = Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(androidx.compose.material.icons.Icons.Rounded.Check, contentDescription = "Salvar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Salvar")
            }
        }
    }
}

@Composable
private fun AdminCategoryEditMode(
    category: AdminCategoryItem,
    formName: String,
    onFormNameChanged: (String) -> Unit,
    formDescription: String,
    onFormDescriptionChanged: (String) -> Unit,
    formRadiusKm: String,
    onFormRadiusChanged: (String) -> Unit,
    onCancelClick: () -> Unit,
    onApplyClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Editar Categoria", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        
        OutlinedTextField(
            value = formName, onValueChange = onFormNameChanged,
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formDescription, onValueChange = onFormDescriptionChanged,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        OutlinedTextField(
            value = formRadiusKm, onValueChange = onFormRadiusChanged,
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            suffix = { Text("(km)", color = Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onCancelClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(end = 12.dp)
            ) {
                Icon(androidx.compose.material.icons.Icons.Rounded.Close, contentDescription = "Cancelar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Cancelar")
            }
            Button(
                onClick = onApplyClick,
                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(androidx.compose.material.icons.Icons.Rounded.Check, contentDescription = "Salvar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Salvar")
            }
        }
    }
}
