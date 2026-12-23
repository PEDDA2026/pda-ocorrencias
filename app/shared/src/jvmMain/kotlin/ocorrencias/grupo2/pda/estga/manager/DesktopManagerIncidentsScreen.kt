package ocorrencias.grupo2.pda.estga.manager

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.AssignedTechnicianDto
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.RemoteImageComponent
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopManagerIncidentsScreen(
    viewModel: DesktopManagerIncidentsViewModel,
    photosApi: PhotosApi = PhotosApi(),
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {},
    onViewOnMapClick: (incidentId: Int, lat: Double, lon: Double) -> Unit = { _, _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.OCORRENCIAS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA DE OCORRÊNCIAS DA ENTIDADE
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusCard(
                        title = "Por tratar",
                        count = uiState.countPorTratar.toString(),
                        countColor = Color(0xFFE65100),
                        modifier = Modifier.weight(1f),
                    )
                    StatusCard(
                        title = "Em análise",
                        count = uiState.countEmAnalise.toString(),
                        countColor = Color(0xFF1565C0),
                        modifier = Modifier.weight(1f),
                    )
                    StatusCard(
                        title = "Resolvidas",
                        count = uiState.countResolvidas.toString(),
                        countColor = cor_primaria,
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Filtrar ocorrências") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )

                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFFD0F0C0),
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CategoryFilterDropdown(
                        categories = uiState.categories,
                        selectedCategoryId = uiState.selectedCategoryId,
                        onSelectCategory = viewModel::onCategorySelected,
                    )
                    FilterChip(
                        selected = uiState.withoutTechnicianOnly,
                        onClick = { viewModel.onToggleWithoutTechnician() },
                        label = { Text("Sem técnico") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = uiState.includeClosed,
                        onClick = { viewModel.onToggleIncludeClosed() },
                        label = { Text("Incluir fechadas") },
                        colors = chipColors,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = uiState.selectedStateId == null,
                        onClick = { viewModel.onStateSelected(null) },
                        label = { Text("Todas (${uiState.countTotal})") },
                        colors = chipColors,
                    )
                    uiState.states.forEach { stateDto ->
                        FilterChip(
                            selected = uiState.selectedStateId == stateDto.id,
                            onClick = { viewModel.onStateSelected(stateDto.id) },
                            label = { Text(stateDto.state) },
                            colors = chipColors,
                        )
                    }
                }

                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }
                uiState.actionMessage?.let {
                    MessageBanner(type = MessageType.SUCCESS, text = it)
                }

                when {
                    uiState.isLoading && uiState.incidents.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cor_primaria)
                        }
                    }

                    uiState.errorMessage != null && uiState.incidents.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Button(onClick = { viewModel.loadData() }) {
                                Text("Tentar novamente")
                            }
                        }
                    }

                    uiState.incidents.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Sem ocorrências para apresentar.", fontSize = 14.sp, color = Color.DarkGray)
                        }
                    }

                    else -> {
                        // The list keeps the first visible key in place, which would leave an incident that
                        // arrives on top out of sight.
                        val listState = rememberLazyListState()
                        val isAtTop = Snapshot.withoutReadObservation {
                            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                        }
                        if (isAtTop) {
                            SideEffect { listState.requestScrollToItem(0) }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.incidents, key = { it.id }) { incident ->
                                val isSelected = uiState.selectedIncident?.id == incident.id
                                IncidentCard(
                                    incident = incident,
                                    onClick = { viewModel.onIncidentSelected(incident) },
                                    border = if (isSelected) BorderStroke(1.dp, Color.Black) else null,
                                    isNew = incident.id in uiState.newIncidentIds,
                                )
                            }
                        }
                    }
                }
            }

            // Direita - DETALHES + AÇÕES DA ENTIDADE
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp),
            ) {
                val selected = uiState.selectedIncident
                if (selected == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Seleciona uma ocorrência para ver os detalhes.", fontSize = 14.sp, color = Color.DarkGray)
                    }
                } else {
                    ManagerIncidentDetailPanel(
                        incident = selected,
                        detail = uiState.selectedDetail,
                        isLoadingDetail = uiState.isLoadingDetail,
                        isSubmitting = uiState.isSubmitting,
                        technicians = uiState.technicians,
                        selectedTechnicianId = uiState.selectedTechnicianIdToAssign,
                        responseText = uiState.responseText,
                        photosApi = photosApi,
                        onSelectTechnician = viewModel::onTechnicianToAssignSelected,
                        onAssignTechnicianClick = viewModel::onAssignTechnicianClick,
                        onUnassignTechnicianClick = viewModel::onUnassignTechnicianClick,
                        onCloseIncidentClick = viewModel::onCloseIncidentClick,
                        onResponseTextChanged = viewModel::onResponseTextChanged,
                        onSendResponseClick = viewModel::onSendResponseClick,
                        onViewOnMapClick = onViewOnMapClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, count: String, countColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(88.dp),
        shape = RoundedCornerShape(12.dp),
        color = cor_fundo_feed,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = title, fontSize = 11.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = count, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = countColor)
        }
    }
}

@Composable
private fun CategoryFilterDropdown(
    categories: List<CategoryDto>,
    selectedCategoryId: Int?,
    onSelectCategory: (Int?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = categories.firstOrNull { it.id == selectedCategoryId }?.category ?: "Todas"

    Box {
        FilterChip(
            selected = selectedCategoryId != null,
            onClick = { expanded = true },
            label = { Text("Categoria: $selectedName ▾") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFD0F0C0)),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Todas") },
                onClick = {
                    expanded = false
                    onSelectCategory(null)
                },
            )
            categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.category) },
                    onClick = {
                        expanded = false
                        onSelectCategory(category.id)
                    },
                )
            }
        }
    }
}

/** What the server accepts from an entity manager on an incident. */
internal data class ManagerIncidentActions(
    val canAssign: Boolean,
    val hasOwnTechnician: Boolean,
    val canRespond: Boolean,
    val canClose: Boolean,
    val removableTechnicianIds: Set<Int>,
)

internal fun managerIncidentActions(
    stateCode: String,
    assignedTechnicians: List<AssignedTechnicianDto>,
): ManagerIncidentActions {
    val isOpen = stateCode != IncidentStates.CLOSED
    val ownIds = assignedTechnicians.filter { it.isOwnEntity }.map { it.technicianId }.toSet()
    val hasOwn = ownIds.isNotEmpty()
    return ManagerIncidentActions(
        canAssign = isOpen,
        hasOwnTechnician = hasOwn,
        canRespond = isOpen && hasOwn,
        canClose = isOpen && (hasOwn || assignedTechnicians.isEmpty()),
        removableTechnicianIds = if (isOpen) ownIds else emptySet(),
    )
}

@Composable
internal fun ManagerIncidentDetailPanel(
    incident: IncidentFeedItem,
    detail: IncidentDetailDto?,
    isLoadingDetail: Boolean,
    isSubmitting: Boolean,
    technicians: List<EntityTechnicianSummaryDto>,
    selectedTechnicianId: Int?,
    responseText: String,
    photosApi: PhotosApi,
    onSelectTechnician: (Int?) -> Unit,
    onAssignTechnicianClick: () -> Unit,
    onUnassignTechnicianClick: (Int) -> Unit,
    onCloseIncidentClick: () -> Unit,
    onResponseTextChanged: (String) -> Unit,
    onSendResponseClick: () -> Unit,
    onViewOnMapClick: ((incidentId: Int, lat: Double, lon: Double) -> Unit)? = null,
) {
    val stateCode = IncidentStates.normalize(detail?.state?.state ?: incident.state.dbCode)
    val assignedTechnicians = detail?.assignedTechnicians.orEmpty()
    val assignedIds = assignedTechnicians.map { it.technicianId }.toSet()
    val availableToAssign = technicians.filter { it.id !in assignedIds }
    val actions = managerIncidentActions(stateCode, assignedTechnicians)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Detalhes da ocorrência", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = incident.state.backgroundColor,
                ) {
                    Text(
                        text = detail?.state?.state ?: incident.state.label,
                        color = incident.state.textColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                // Without the detail it is unknown whether another entity has technicians here.
                if (detail != null && actions.canClose) {
                    Button(
                        onClick = onCloseIncidentClick,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(30.dp),
                    ) {
                        Text(
                            text = if (isSubmitting) "A fechar..." else "Fechar Ocorrência",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Text(text = detail?.title ?: incident.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("ID da ocorrência", fontSize = 11.sp, color = Color.Gray)
                Text("#${incident.id}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
            }
            Column {
                Text("Categoria", fontSize = 11.sp, color = Color.Gray)
                val catText = detail?.categories?.joinToString(" · ") { it.category }?.ifBlank { incident.category }
                    ?: incident.category
                Text(catText, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
            }
            Column {
                Text("Validações", fontSize = 11.sp, color = Color.Gray)
                val validations = detail?.validationsCount ?: incident.validationsCount
                Text("$validations", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
            }
        }

        val photoRef = detail?.photos?.firstOrNull().orEmpty()
        if (photoRef.isNotBlank()) {
            val imageComponent = RemoteImageComponent(
                ref = photoRef,
                api = photosApi,
                contentDescription = "Foto da ocorrência",
            )
            imageComponent.Render(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        }

        if (isLoadingDetail && detail == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cor_primaria)
                Text("A carregar detalhes...", fontSize = 12.sp, color = Color.DarkGray)
            }
        } else if (detail != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Descrição", fontSize = 11.sp, color = Color.Gray)
                Text(detail.description, fontSize = 13.sp, color = Color.Black)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Reportada por", fontSize = 11.sp, color = Color.Gray)
                Text(detail.reporterName, fontSize = 13.sp, color = Color.DarkGray)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val incidentLat = detail?.y ?: incident.y
            val incidentLon = detail?.x ?: incident.x
            val canJumpToMap = onViewOnMapClick != null && (incidentLat != 0.0 || incidentLon != 0.0)
            Text("Localização", fontSize = 11.sp, color = Color.Gray)
            val locationText = detail?.freguesia?.let {
                listOf(it.name, it.concelhoName, it.distritoName).filter { p -> p.isNotBlank() }.joinToString(" · ")
            } ?: listOf(incident.freguesiaName, incident.concelhoName)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            Text(
                text = locationText.ifBlank { "Sem localização registada" },
                fontSize = 13.sp,
                color = if (canJumpToMap) cor_primaria else Color.DarkGray,
                fontWeight = if (canJumpToMap) FontWeight.Medium else FontWeight.Normal,
                textDecoration = if (canJumpToMap) TextDecoration.Underline else TextDecoration.None,
                modifier = if (canJumpToMap) {
                    Modifier.clickable { onViewOnMapClick.invoke(incident.id, incidentLat, incidentLon) }
                } else {
                    Modifier
                },
            )
        }

        // Técnicos atribuídos (múltiplos + remoção individual que reverte para REPORTADA se ficar sem técnicos)
        HorizontalDivider()
        Text("Técnicos atribuídos", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        if (assignedTechnicians.isEmpty()) {
            Text("Nenhum técnico atribuído a esta ocorrência.", fontSize = 12.sp, color = Color.DarkGray)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                assignedTechnicians.forEach { assigned ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = assigned.technicianName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.Black,
                                )
                                assigned.entityName?.let {
                                    Text(text = it, fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                            if (assigned.technicianId in actions.removableTechnicianIds) {
                                TextButton(
                                    onClick = { onUnassignTechnicianClick(assigned.technicianId) },
                                    enabled = !isSubmitting,
                                ) {
                                    Text("Remover", color = Color(0xFFC62828), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (actions.canAssign) {
            if (technicians.isEmpty()) {
                Text(
                    "Sem técnicos disponíveis na entidade. Cria um técnico no separador Técnicos.",
                    fontSize = 12.sp,
                    color = Color.DarkGray,
                )
            } else if (availableToAssign.isEmpty()) {
                Text(
                    "Todos os técnicos da entidade já estão atribuídos a esta ocorrência.",
                    fontSize = 12.sp,
                    color = Color.DarkGray,
                )
            } else {
                var techExpanded by remember(incident.id) { mutableStateOf(false) }
                val selectedTech = availableToAssign.firstOrNull { it.id == selectedTechnicianId }
                    ?: availableToAssign.firstOrNull()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color.LightGray),
                            modifier = Modifier.fillMaxWidth().clickable { techExpanded = true },
                        ) {
                            Text(
                                text = selectedTech?.let { "${it.name} (${it.email})" } ?: "Selecionar técnico ▾",
                                fontSize = 13.sp,
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                        DropdownMenu(expanded = techExpanded, onDismissRequest = { techExpanded = false }) {
                            availableToAssign.forEach { tech ->
                                DropdownMenuItem(
                                    text = { Text("${tech.name} — ${if (tech.inField) "No terreno" else "Disponível"}") },
                                    onClick = {
                                        techExpanded = false
                                        onSelectTechnician(tech.id)
                                    },
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (selectedTech != null && selectedTech.id != selectedTechnicianId) {
                                onSelectTechnician(selectedTech.id)
                            }
                            onAssignTechnicianClick()
                        },
                        enabled = !isSubmitting && selectedTech != null,
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        val label = if (actions.hasOwnTechnician) "Adicionar" else "Atribuir"
                        Text(if (isSubmitting) "A atribuir..." else label)
                    }
                }
            }
        }

        // Responder à ocorrência (apenas quando assumida pela entidade e ainda aberta)
        if (actions.canRespond) {
            HorizontalDivider()
            Text("Responder à ocorrência", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            OutlinedTextField(
                value = responseText,
                onValueChange = onResponseTextChanged,
                placeholder = { Text("Escreve uma resposta para o cidadão...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                ),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onSendResponseClick,
                    enabled = !isSubmitting && responseText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(if (isSubmitting) "A enviar..." else "Enviar resposta")
                }
            }
        }

        // Histórico de respostas reais
        val responses = detail?.responses.orEmpty()
        if (responses.isNotEmpty()) {
            HorizontalDivider()
            Text("Respostas (${responses.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            responses.forEach { resp ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${resp.userName} · ${resp.dateIso8601.take(10)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Gray,
                        )
                        Text(text = resp.description, fontSize = 13.sp, color = Color.Black)
                    }
                }
            }
        }
    }
}
