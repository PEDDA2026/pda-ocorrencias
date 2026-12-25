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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.AssignedTechnicianDto
import ocorrencias.grupo2.pda.estga.api.CategoryDto
import ocorrencias.grupo2.pda.estga.api.EntityTechnicianSummaryDto
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.DetailCategoryPills
import ocorrencias.grupo2.pda.estga.components.DetailConsensusBar
import ocorrencias.grupo2.pda.estga.components.DetailInfoIconBox
import ocorrencias.grupo2.pda.estga.components.DetailInfoRow
import ocorrencias.grupo2.pda.estga.components.DetailMetricTile
import ocorrencias.grupo2.pda.estga.components.DetailSectionCard
import ocorrencias.grupo2.pda.estga.components.DetailSectionLabel
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.IncidentPhotoGallery
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.StateBadge
import ocorrencias.grupo2.pda.estga.components.formatDetailRelativeTime
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.IncidentStates
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_tecnico_atribuido
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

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

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cor_fundo_feed)
                    .padding(20.dp),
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
    val resolvedState = detail?.state?.let(IncidentStateUi::fromDto) ?: incident.state
    val stateCode = IncidentStates.normalize(detail?.state?.state ?: incident.state.dbCode)
    val assignedTechnicians = detail?.assignedTechnicians.orEmpty()
    val assignedIds = assignedTechnicians.map { it.technicianId }.toSet()
    val availableToAssign = technicians.filter { it.id !in assignedIds }
    val actions = managerIncidentActions(stateCode, assignedTechnicians)
    val isClosed = stateCode == IncidentStates.CLOSED
    val canRespond = actions.canRespond
    val validations = detail?.validationsCount ?: incident.validationsCount
    val invalidations = detail?.invalidationsCount ?: 0
    val relevance = detail?.interactionsCount ?: incident.likesCount
    val relativeTimeText = formatDetailRelativeTime(detail?.dateIso8601, incident.formatRelativeTime())
    val categoryPills = detail?.categories?.map { it.category }?.filter { it.isNotBlank() }.orEmpty().ifEmpty {
        listOf(incident.category).filter { it.isNotBlank() }
    }
    val incidentLat = detail?.y ?: incident.y
    val incidentLon = detail?.x ?: incident.x
    val canJumpToMap = onViewOnMapClick != null && (incidentLat != 0.0 || incidentLon != 0.0)
    val locationText = detail?.freguesia?.let {
        listOf(it.name, it.concelhoName, it.distritoName).filter { p -> p.isNotBlank() }.joinToString(", ")
    } ?: listOf(incident.freguesiaName, incident.concelhoName)
        .filter { it.isNotBlank() }
        .joinToString(", ")
    val responses = detail?.responses.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Ocorrência #${incident.id}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cor_texto_secundario,
                )
                if (relativeTimeText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = cor_texto_secundario,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = relativeTimeText,
                            fontSize = 12.sp,
                            color = cor_texto_secundario,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StateBadge(state = resolvedState)
                // Without the detail it is unknown whether another entity has technicians here.
                if (detail != null && actions.canClose) {
                    Button(
                        onClick = onCloseIncidentClick,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cor_primaria,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Done,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSubmitting) "A fechar..." else "Fechar Ocorrência",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        if (detail != null) {
            IncidentPhotoGallery(
                photoRefs = detail.photos.ifEmpty { listOf(PhotosApi.DEFAULT_REF) },
                photoSource = photosApi,
                singlePhotoHeight = 220.dp,
                carouselItemWidth = 260.dp,
                carouselItemHeight = 200.dp,
                cornerRadius = 16.dp,
            )
        }

        DetailSectionCard {
            Text(
                text = detail?.title ?: incident.title,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 27.sp,
                color = cor_preto,
            )

            DetailCategoryPills(categories = categoryPills)

            when {
                isLoadingDetail && detail == null -> {
                    HorizontalDivider(color = cor_fundo_feed)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = cor_primaria,
                        )
                        Text(
                            text = "A carregar detalhes...",
                            fontSize = 13.sp,
                            color = cor_texto_secundario,
                        )
                    }
                }

                detail != null && detail.description.isNotBlank() -> {
                    HorizontalDivider(color = cor_fundo_feed)
                    Text(
                        text = detail.description,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = cor_preto,
                    )
                }
            }
        }

        DetailSectionCard {
            DetailSectionLabel("INFORMAÇÕES")

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DetailInfoIconBox(
                    icon = Icons.Rounded.Place,
                    containerColor = cor_light_green,
                    iconTint = cor_primaria,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "Localização",
                        fontSize = 11.sp,
                        color = cor_texto_secundario,
                    )
                    Text(
                        text = locationText.ifBlank { "Sem localização registada" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_preto,
                    )
                }
                if (canJumpToMap) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onViewOnMapClick(incident.id, incidentLat, incidentLon) },
                        shape = RoundedCornerShape(50),
                        color = cor_light_green,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = cor_primaria,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Mapa",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = cor_primaria,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = cor_fundo_feed)

            DetailInfoRow(
                icon = Icons.Rounded.Person,
                iconContainerColor = cor_fundo_feed,
                iconTint = cor_texto_secundario,
                label = "Reportada por",
                value = detail?.reporterName?.ifBlank { "Cidadão" }
                    ?: if (isLoadingDetail) "A carregar..." else "Cidadão",
            )
        }

        DetailSectionCard {
            DetailSectionLabel("COMUNIDADE")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DetailMetricTile(
                    value = validations.toString(),
                    label = "Validações",
                    containerColor = cor_light_green.copy(alpha = 0.45f),
                    valueColor = cor_primaria,
                    modifier = Modifier.weight(1f),
                )
                DetailMetricTile(
                    value = invalidations.toString(),
                    label = "Invalidações",
                    containerColor = Color(0xFFFEE2E2).copy(alpha = 0.6f),
                    valueColor = cor_light_red,
                    modifier = Modifier.weight(1f),
                )
                DetailMetricTile(
                    value = relevance.toString(),
                    label = "Relevância",
                    containerColor = Color(0xFFFEF3C7).copy(alpha = 0.6f),
                    valueColor = Color(0xFFB45309),
                    modifier = Modifier.weight(1f),
                )
            }

            DetailConsensusBar(
                validationsCount = validations,
                invalidationsCount = invalidations,
            )
        }

        DetailSectionCard {
            DetailSectionLabel("EQUIPA ATRIBUÍDA")

            if (assignedTechnicians.isEmpty()) {
                Text(
                    text = "Nenhum técnico atribuído a esta ocorrência.",
                    fontSize = 13.sp,
                    color = cor_texto_secundario,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    assignedTechnicians.forEach { assigned ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cor_fundo_feed,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DetailInfoIconBox(
                                    icon = Icons.Rounded.Engineering,
                                    containerColor = Color(0xFFEDE9FE),
                                    iconTint = cor_tecnico_atribuido,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = assigned.technicianName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cor_preto,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    assigned.entityName?.let {
                                        Text(text = it, fontSize = 11.sp, color = cor_texto_secundario)
                                    }
                                }
                                if (assigned.technicianId in actions.removableTechnicianIds) {
                                    TextButton(
                                        onClick = { onUnassignTechnicianClick(assigned.technicianId) },
                                        enabled = !isSubmitting,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "Remover",
                                            color = cor_light_red,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (actions.canAssign) {
                HorizontalDivider(color = cor_fundo_feed)

                if (technicians.isEmpty()) {
                    Text(
                        text = "Sem técnicos disponíveis na entidade. Cria um técnico no separador Técnicos.",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                } else if (availableToAssign.isEmpty()) {
                    Text(
                        text = "Todos os técnicos da entidade já estão atribuídos a esta ocorrência.",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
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
                                shape = RoundedCornerShape(12.dp),
                                color = cor_fundo_feed,
                                border = BorderStroke(1.dp, Color(0xFFD1D5DB)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { techExpanded = true },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = selectedTech?.let { "${it.name} (${it.email})" } ?: "Selecionar técnico",
                                        fontSize = 13.sp,
                                        color = cor_preto,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = cor_texto_secundario,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cor_primaria,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.height(40.dp),
                        ) {
                            val label = if (actions.hasOwnTechnician) "Adicionar" else "Atribuir"
                            Text(
                                text = if (isSubmitting) "A atribuir..." else label,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        DetailSectionCard {
            DetailSectionLabel("RESPOSTAS (${responses.size})")

            if (canRespond) {
                OutlinedTextField(
                    value = responseText,
                    onValueChange = onResponseTextChanged,
                    placeholder = { Text("Escreve uma resposta para o cidadão...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onSendResponseClick,
                        enabled = !isSubmitting && responseText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cor_primaria,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSubmitting) "A enviar..." else "Enviar resposta",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (canRespond && responses.isNotEmpty()) {
                HorizontalDivider(color = cor_fundo_feed)
            }

            if (responses.isEmpty() && !canRespond) {
                Text(
                    text = if (isClosed) {
                        "Sem respostas registadas."
                    } else {
                        "Atribui um técnico para responder a esta ocorrência."
                    },
                    fontSize = 13.sp,
                    color = cor_texto_secundario,
                )
            } else if (responses.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    responses.forEach { resp ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cor_fundo_feed,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = resp.userName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cor_preto,
                                    )
                                    Text(
                                        text = formatDetailRelativeTime(resp.dateIso8601, resp.dateIso8601.take(10)),
                                        fontSize = 11.sp,
                                        color = cor_texto_secundario,
                                    )
                                }
                                Text(
                                    text = resp.description,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = cor_preto,
                                )
                                if (resp.photos.isNotEmpty()) {
                                    IncidentPhotoGallery(
                                        photoRefs = resp.photos,
                                        photoSource = photosApi,
                                        modifier = Modifier.padding(top = 4.dp),
                                        singlePhotoHeight = 160.dp,
                                        carouselItemWidth = 180.dp,
                                        carouselItemHeight = 140.dp,
                                        cornerRadius = 10.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
