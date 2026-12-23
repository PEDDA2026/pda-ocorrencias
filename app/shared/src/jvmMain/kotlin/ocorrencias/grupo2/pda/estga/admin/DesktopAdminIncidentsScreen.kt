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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.RemoteImageComponent
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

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

            // Direita - DETALHES + MODERAÇÃO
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
    val validations = detail?.validationsCount ?: incident.validationsCount
    val invalidations = detail?.invalidationsCount ?: item.invalidationsCount
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Detalhes da ocorrência", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
                FlowRow(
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
                        ModerationBadge("Removida", Color(0xFFFFEBEE), Color(0xFFC62828))
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = incident.state.backgroundColor,
                    ) {
                        Text(
                            text = incident.state.label,
                            color = incident.state.textColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(text = detail?.title ?: incident.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            if (item.isPossibleFalseReport) {
                Spacer(modifier = Modifier.height(10.dp))
                val total = validations + invalidations
                val percent = if (total > 0) (invalidations * 100) / total else 0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEE2E2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("ID da ocorrência", fontSize = 11.sp, color = Color.Gray)
                    Text("#${incident.id}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
                }
                Column {
                    Text("Categoria", fontSize = 11.sp, color = Color.Gray)
                    val categoriesText = detail?.categories?.joinToString(" · ") { it.category }?.ifBlank { incident.category }
                        ?: incident.category
                    Text(categoriesText, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
                }
                Column {
                    Text("Votos", fontSize = 11.sp, color = Color.Gray)
                    Text("$validations val. · $invalidations inval.", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                        .height(240.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (isLoadingDetail && detail == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cor_primaria)
                    Text("A carregar detalhes...", fontSize = 12.sp, color = Color.DarkGray)
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else if (detail != null) {
                Text("Descrição", fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Text(detail.description, fontSize = 13.sp, color = Color.Black)
                Spacer(modifier = Modifier.height(12.dp))

                Text("Reportada por", fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Text(detail.reporterName, fontSize = 13.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text("Localização", fontSize = 11.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))
            val locationText = detail?.freguesia?.let {
                listOf(it.name, it.concelhoName, it.distritoName).filter { p -> p.isNotBlank() }.joinToString(" · ")
            } ?: listOf(incident.freguesiaName, incident.concelhoName)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            Text(
                text = locationText.ifBlank { "Sem localização registada" },
                fontSize = 13.sp,
                color = Color.DarkGray,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (item.isHidden) {
                Button(
                    onClick = onRestoreClick,
                    enabled = !isModerating,
                    colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(if (isModerating) "A repor..." else "↺ Repor Ocorrência")
                }
            } else {
                Button(
                    onClick = onRemoveClick,
                    enabled = !isModerating,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(if (isModerating) "A remover..." else "Remover Ocorrência")
                }
            }
        }
    }
}
