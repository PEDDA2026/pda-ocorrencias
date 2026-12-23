package ocorrencias.grupo2.pda.estga.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.DetailCategoryPills
import ocorrencias.grupo2.pda.estga.components.DetailConsensusBar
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
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_tecnico_atribuido
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopAdminIncidentsScreen(
    viewModel: DesktopAdminIncidentsViewModel,
    photosApi: PhotosApi = PhotosApi(),
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (AdminNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopAdminLayout(
        selectedTab = AdminNavTab.OCORRENCIAS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - LISTA GLOBAL DE OCORRÊNCIAS (MODERAÇÃO)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Pesquisar ocorrências") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val chipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFD0F0C0),
                    )
                    val flaggedChipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFFEF3C7),
                        selectedLabelColor = Color(0xFF92400E),
                        selectedLeadingIconColor = Color(0xFFB45309),
                    )
                    FilterChip(
                        selected = uiState.removed == null,
                        onClick = { viewModel.onRemovedFilterChanged(null) },
                        label = { Text("Todas") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = uiState.removed == false,
                        onClick = { viewModel.onRemovedFilterChanged(false) },
                        label = { Text("Visíveis") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = uiState.removed == true,
                        onClick = { viewModel.onRemovedFilterChanged(true) },
                        label = { Text("Removidas") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = uiState.flagged,
                        onClick = { viewModel.onFlaggedToggled() },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("Sinalizadas") },
                        colors = flaggedChipColors,
                    )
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
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.incidents, key = { it.id }) { item ->
                                val isSelected = uiState.selectedIncident?.id == item.id
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    IncidentCard(
                                        incident = item.feedItem,
                                        onClick = { viewModel.onIncidentSelected(item) },
                                        border = if (isSelected) BorderStroke(1.dp, Color.Black) else null,
                                    )
                                    if (item.isPossibleFalseReport || item.isHidden || item.invalidationsCount > 0) {
                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (item.isPossibleFalseReport) {
                                                ModerationBadge(
                                                    text = "Possível Falso Reporte",
                                                    bgColor = Color(0xFFFEE2E2),
                                                    textColor = Color(0xFFB91C1C),
                                                    leadingIcon = Icons.Rounded.WarningAmber,
                                                )
                                            }
                                            if (item.isHidden) {
                                                ModerationBadge(
                                                    text = "Removida",
                                                    bgColor = Color(0xFFFFEBEE),
                                                    textColor = Color(0xFFC62828),
                                                )
                                            }
                                            if (item.invalidationsCount > 0) {
                                                ModerationBadge(
                                                    text = "${item.invalidationsCount} invalidação(ões)",
                                                    bgColor = Color(0xFFFFF3E0),
                                                    textColor = Color(0xFFE65100),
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
                    AdminIncidentDetailPanel(
                        item = selected,
                        detail = uiState.selectedDetail,
                        isLoadingDetail = uiState.isLoadingDetail,
                        isModerating = uiState.isModerating,
                        photosApi = photosApi,
                        onRemoveClick = { viewModel.onRemoveIncidentClick(selected) },
                        onRestoreClick = { viewModel.onRestoreIncidentClick(selected) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModerationBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    leadingIcon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminIncidentDetailPanel(
    item: AdminManagedIncidentItem,
    detail: IncidentDetailDto?,
    isLoadingDetail: Boolean,
    isModerating: Boolean,
    photosApi: PhotosApi,
    onRemoveClick: () -> Unit,
    onRestoreClick: () -> Unit,
) {
    val incident = item.feedItem
    val resolvedState = detail?.state?.let(IncidentStateUi::fromDto) ?: incident.state
    val validations = detail?.validationsCount ?: incident.validationsCount
    val invalidations = detail?.invalidationsCount ?: item.invalidationsCount
    val relevance = detail?.interactionsCount ?: incident.likesCount
    val relativeTimeText = formatDetailRelativeTime(detail?.dateIso8601, incident.formatRelativeTime())
    val categoryPills = detail?.categories?.map { it.category }?.filter { it.isNotBlank() }.orEmpty().ifEmpty {
        listOf(incident.category).filter { it.isNotBlank() }
    }
    val locationText = detail?.freguesia?.let {
        listOf(it.name, it.concelhoName, it.distritoName).filter { p -> p.isNotBlank() }.joinToString(", ")
    } ?: listOf(incident.freguesiaName, incident.concelhoName)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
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

                Spacer(modifier = Modifier.width(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.isPossibleFalseReport) {
                        ModerationBadge(
                            text = "Possível Falso Reporte",
                            bgColor = Color(0xFFFEE2E2),
                            textColor = Color(0xFFB91C1C),
                            leadingIcon = Icons.Rounded.WarningAmber,
                        )
                    }
                    if (item.isHidden) {
                        ModerationBadge(
                            text = "Removida",
                            bgColor = Color(0xFFFFEBEE),
                            textColor = Color(0xFFC62828),
                        )
                    }
                    StateBadge(state = resolvedState)
                }
            }

            if (item.isPossibleFalseReport) {
                val total = validations + invalidations
                val percent = if (total > 0) (invalidations * 100) / total else 0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEE2E2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFB91C1C),
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Possível Falso Reporte",
                                color = Color(0xFFB91C1C),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Sinalizada com $invalidations invalidações em $total votos ($percent%).",
                                color = Color(0xFF991B1B),
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            if (detail != null) {
                IncidentPhotoGallery(
                    photoRefs = detail.photos.ifEmpty { listOf(PhotosApi.DEFAULT_REF) },
                    photoSource = photosApi,
                    singlePhotoHeight = 230.dp,
                    carouselItemWidth = 280.dp,
                    carouselItemHeight = 210.dp,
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

                DetailInfoRow(
                    icon = Icons.Rounded.Place,
                    iconContainerColor = cor_light_green,
                    iconTint = cor_primaria,
                    label = "Localização",
                    value = locationText.ifBlank { "Sem localização registada" },
                )

                HorizontalDivider(color = cor_fundo_feed)

                DetailInfoRow(
                    icon = Icons.Rounded.Person,
                    iconContainerColor = cor_fundo_feed,
                    iconTint = cor_texto_secundario,
                    label = "Reportada por",
                    value = detail?.reporterName?.ifBlank { "Cidadão" }
                        ?: if (isLoadingDetail) "A carregar..." else "Cidadão",
                )

                if (detail?.assignedTechnicians?.isNotEmpty() == true) {
                    HorizontalDivider(color = cor_fundo_feed)
                    DetailInfoRow(
                        icon = Icons.Rounded.Engineering,
                        iconContainerColor = Color(0xFFEDE9FE),
                        iconTint = cor_tecnico_atribuido,
                        label = "Equipa atribuída",
                        value = detail.assignedTechnicians.joinToString(", ") { it.technicianName },
                    )
                }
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
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Moderação da plataforma",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cor_preto,
                    )
                    Text(
                        text = if (item.isHidden) {
                            "Oculta do feed público."
                        } else {
                            "A remoção oculta do feed e notifica o autor."
                        },
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }

                if (item.isHidden) {
                    Button(
                        onClick = onRestoreClick,
                        enabled = !isModerating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cor_primaria,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(42.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isModerating) "A repor..." else "Repor Ocorrência",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Button(
                        onClick = onRemoveClick,
                        enabled = !isModerating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cor_light_red,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(42.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isModerating) "A remover..." else "Remover Ocorrência",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
