package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.IncidentCard
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.RemoteImageComponent
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun DesktopManagerIncidentsScreen(
    viewModel: DesktopManagerIncidentsViewModel,
    photosApi: PhotosApi = PhotosApi(),
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.OCORRENCIAS,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - LISTA
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cartões de Totais
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StatusCard(title = "Por tratar", count = uiState.countPorTratar.toString(), countColor = Color(0xFFE65100), modifier = Modifier.weight(1f))
                    StatusCard(title = "Em análise", count = uiState.countEmAnalise.toString(), countColor = Color(0xFF1565C0), modifier = Modifier.weight(1f))
                    StatusCard(title = "Resolvidas", count = uiState.countResolvidas.toString(), countColor = cor_primaria, modifier = Modifier.weight(1f))
                }

                // Pesquisa
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    placeholder = { Text("Filtrar Ocorrências") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    )
                )

                // Chips (Simulação estática)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(onClick = {}, label = { Text("Categoria: Todas ▾") })
                    AssistChip(onClick = {}, label = { Text("Incluir fechadas") })
                    AssistChip(onClick = {}, label = { Text("Localização") })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = { Text("Todas (${uiState.incidents.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE0F2F1))
                    )
                    FilterChip(selected = false, onClick = {}, label = { Text("Por tratar (${uiState.countPorTratar})") })
                    FilterChip(selected = false, onClick = {}, label = { Text("Em análise (${uiState.countEmAnalise})") })
                    FilterChip(selected = false, onClick = {}, label = { Text("Resolvidas (${uiState.countResolvidas})") })
                }

                if (uiState.errorMessage != null) {
                    MessageBanner(
                        type = MessageType.ERROR,
                        text = uiState.errorMessage!!,
                    )
                }

                // Lista de Ocorrências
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
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.incidents, key = { it.id }) { incident ->
                                val isSelected = uiState.selectedIncident?.id == incident.id
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) Color(0xFFD0F0C0) else Color.White)
                                        .clickable { viewModel.onIncidentSelected(incident) }
                                        .padding(if (isSelected) 4.dp else 0.dp)
                                ) {
                                    IncidentCard(
                                        incident = incident,
                                        onClick = { viewModel.onIncidentSelected(incident) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Direita - DETALHES
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cor_fundo_feed)
                    .padding(24.dp)
            ) {
                if (uiState.selectedIncident == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Seleciona uma ocorrência para ver os detalhes.", fontSize = 14.sp, color = Color.DarkGray)
                    }
                } else {
                    IncidentDetailPanel(uiState.selectedIncident!!, photosApi)
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, count: String, countColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(12.dp),
        color = cor_fundo_feed
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = title, fontSize = 11.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = count, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = countColor)
        }
    }
}

// Reutilização ajustada do painel já feito na View de mapas
@Composable
private fun IncidentDetailPanel(incident: IncidentFeedItem, photosApi: PhotosApi) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Detalhes da ocorrência", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = incident.state.backgroundColor,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = incident.state.label,
                        color = incident.state.textColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(28.dp).clickable { /* Editar ocorrência */ }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✏️", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(text = incident.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("ID da ocorrência", fontSize = 11.sp, color = Color.Gray)
                Text("#OC-00${incident.id}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
            }
            Column {
                Text("Categoria", fontSize = 11.sp, color = Color.Gray)
                Text(incident.category, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.Black)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val imageComponent = RemoteImageComponent(
            ref = "",
            api = photosApi,
            contentDescription = "Foto da ocorrência"
        )
        imageComponent.Render(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Localização", fontSize = 11.sp, color = Color.Gray)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = listOf(incident.freguesiaName, incident.concelhoName)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { "Sem localização registada" },
            fontSize = 13.sp,
            color = Color.DarkGray
        )
    }
}
