package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.GeoItemDto
import ocorrencias.grupo2.pda.estga.api.ManagedEntitySummaryDto
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopAdminEntitiesScreen(
    viewModel: DesktopAdminEntitiesViewModel,
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {},
    onTeamClick: (entityId: Int, entityName: String) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.ENTIDADES,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA DE ENTIDADES
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Pesquisar entidade") },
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
                    uiState.isLoading && uiState.entities.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.entities.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sem entidades encontradas.", fontSize = 14.sp, color = Color.DarkGray)
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.entities, key = { it.id }) { entity ->
                                val isSelected = when (val state = uiState.rightPanelState) {
                                    is AdminEntitiesRightPanelState.Edit -> state.entity.id == entity.id
                                    AdminEntitiesRightPanelState.Create -> false
                                }

                                AdminEntityListItem(
                                    entity = entity,
                                    isSelected = isSelected,
                                    isSubmitting = uiState.isSubmitting,
                                    onTeamClick = { onTeamClick(entity.id, entity.name) },
                                    onBlockClick = { viewModel.onToggleBlockEntity(entity) },
                                    onClick = {
                                        if (isSelected) {
                                            viewModel.resetToCreateMode()
                                        } else {
                                            viewModel.onEntitySelected(entity)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Direita - PAINEL DE AÇÃO (Criar/Editar Entidade)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp),
            ) {
                if (uiState.isLoadingEntity) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = cor_primaria)
                    }
                } else {
                    val isEditMode = uiState.rightPanelState is AdminEntitiesRightPanelState.Edit
                    AdminEntityPanel(
                        isEditMode = isEditMode,
                        formName = uiState.formName,
                        onFormNameChanged = viewModel::onFormNameChanged,
                        availableCategories = uiState.availableCategories,
                        selectedCategoryIds = uiState.formSelectedCategoryIds,
                        onCategoryToggle = viewModel::toggleCategory,
                        actionAreas = uiState.formAreas,
                        onRemoveArea = viewModel::removeArea,
                        distritos = uiState.distritos,
                        concelhos = uiState.concelhos,
                        freguesias = uiState.freguesias,
                        selectedDistrito = uiState.selectedDistrito,
                        selectedConcelho = uiState.selectedConcelho,
                        selectedFreguesia = uiState.selectedFreguesia,
                        onSelectDistrito = viewModel::selectDistrito,
                        onSelectConcelho = viewModel::selectConcelho,
                        onSelectFreguesia = viewModel::selectFreguesia,
                        onAddAreaClick = viewModel::addSelectedArea,
                        isSubmitting = uiState.isSubmitting,
                        onCancelClick = viewModel::resetToCreateMode,
                        onSaveClick = viewModel::saveEntity,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminEntityListItem(
    entity: ManagedEntitySummaryDto,
    isSelected: Boolean,
    isSubmitting: Boolean,
    onTeamClick: () -> Unit,
    onBlockClick: () -> Unit,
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
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = entity.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                if (entity.isBlocked) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFFEBEE)) {
                        Text(
                            text = "Bloqueada",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Equipa",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1976D2),
                    modifier = Modifier.clickable { onTeamClick() },
                )

                val accent = if (entity.isBlocked) cor_primaria else Color(0xFFD32F2F)
                OutlinedButton(
                    onClick = onBlockClick,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    border = BorderStroke(1.dp, accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text(if (entity.isBlocked) "Desbloquear" else "Bloquear", fontSize = 12.sp)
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
    availableCategories: List<CategoryDto>,
    selectedCategoryIds: Set<Int>,
    onCategoryToggle: (Int) -> Unit,
    actionAreas: List<SelectedEntityArea>,
    onRemoveArea: (SelectedEntityArea) -> Unit,
    distritos: List<GeoItemDto>,
    concelhos: List<GeoItemDto>,
    freguesias: List<GeoItemDto>,
    selectedDistrito: GeoItemDto?,
    selectedConcelho: GeoItemDto?,
    selectedFreguesia: GeoItemDto?,
    onSelectDistrito: (GeoItemDto?) -> Unit,
    onSelectConcelho: (GeoItemDto?) -> Unit,
    onSelectFreguesia: (GeoItemDto?) -> Unit,
    onAddAreaClick: () -> Unit,
    isSubmitting: Boolean,
    onCancelClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = if (isEditMode) "Editar Entidade" else "Criar Entidade",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "As contas de gestores e técnicos da entidade são criadas em Equipa.",
                fontSize = 12.sp,
                color = Color.DarkGray,
            )
        }

        item {
            OutlinedTextField(
                value = formName,
                onValueChange = onFormNameChanged,
                label = { Text("Nome da entidade") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
            )
        }

        item {
            Text("Áreas de competência (categorias)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableCategories.forEach { cat ->
                    val isSelected = cat.id in selectedCategoryIds
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) Color(0xFFD0F0C0) else Color.White,
                        border = if (isSelected) null else BorderStroke(1.dp, Color.LightGray),
                        modifier = Modifier.clickable { onCategoryToggle(cat.id) },
                    ) {
                        Text(
                            text = cat.category,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color(0xFF2E7D32) else Color.DarkGray,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        item {
            Text("Áreas de atuação", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Spacer(modifier = Modifier.height(4.dp))
            Text("A entidade só pode assumir ocorrências nas áreas associadas.", fontSize = 12.sp, color = Color.DarkGray)
        }

        if (actionAreas.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color.LightGray),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Distrito", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("Concelho", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("Freguesia", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                        }
                        HorizontalDivider()
                        actionAreas.forEach { area ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(area.distritoName, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text(area.concelhoName, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Row(
                                    modifier = Modifier.weight(1.3f),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(area.freguesiaName, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(
                                        text = "Remover",
                                        fontSize = 11.sp,
                                        color = Color(0xFFD32F2F),
                                        textDecoration = TextDecoration.Underline,
                                        modifier = Modifier.clickable { onRemoveArea(area) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GeoDropdownSelector(
                    label = "Distrito",
                    placeholder = "selecionar ▾",
                    selected = selectedDistrito,
                    options = distritos,
                    allowAllOption = false,
                    onSelect = onSelectDistrito,
                    modifier = Modifier.weight(1f),
                )
                GeoDropdownSelector(
                    label = "Concelho",
                    placeholder = "todos ▾",
                    selected = selectedConcelho,
                    options = concelhos,
                    allowAllOption = true,
                    allLabel = "Todos",
                    enabled = selectedDistrito != null,
                    onSelect = onSelectConcelho,
                    modifier = Modifier.weight(1f),
                )
                GeoDropdownSelector(
                    label = "Freguesia",
                    placeholder = "todas ▾",
                    selected = selectedFreguesia,
                    options = freguesias,
                    allowAllOption = true,
                    allLabel = "Todas",
                    enabled = selectedConcelho != null,
                    onSelect = onSelectFreguesia,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Text(
                text = "+ Adicionar área",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1976D2),
                modifier = Modifier.clickable(onClick = onAddAreaClick),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
                    Text(
                        when {
                            isSubmitting -> "A guardar..."
                            isEditMode -> "Guardar"
                            else -> "Criar entidade"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun GeoDropdownSelector(
    label: String,
    placeholder: String,
    selected: GeoItemDto?,
    options: List<GeoItemDto>,
    allowAllOption: Boolean,
    allLabel: String = "Todos",
    enabled: Boolean = true,
    onSelect: (GeoItemDto?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Box {
            Surface(
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color.LightGray),
                color = if (enabled) Color.White else Color(0xFFF3F3F3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable(enabled = enabled) { expanded = true },
            ) {
                Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text(
                        text = selected?.name ?: placeholder,
                        fontSize = 12.sp,
                        color = if (enabled) Color.Black else Color.Gray,
                        maxLines = 1,
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                if (allowAllOption) {
                    DropdownMenuItem(
                        text = { Text(allLabel) },
                        onClick = {
                            expanded = false
                            onSelect(null)
                        },
                    )
                }
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.name) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}
