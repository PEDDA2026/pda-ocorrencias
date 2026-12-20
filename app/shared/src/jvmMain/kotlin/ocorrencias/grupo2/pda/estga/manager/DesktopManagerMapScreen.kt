package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

@Composable
fun DesktopManagerMapScreen(
    viewModel: DesktopManagerMapViewModel,
    photosApi: PhotosApi = PhotosApi(),
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.MAPA,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Esquerda - MAPA + PINS DAS OCORRÊNCIAS DA ENTIDADE
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.White),
            ) {
                var offsetX by remember { mutableStateOf(0f) }
                var offsetY by remember { mutableStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFE5F5ED), RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(uiState.zoom, uiState.currentLat, uiState.currentLon) {
                            coroutineScope {
                                launch {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            val screenWidth = size.width.toFloat()
                                            val screenHeight = size.height.toFloat()
                                            val worldSize = (1 shl uiState.zoom) * 256.0
                                            val latRad = uiState.currentLat * PI / 180.0
                                            val centerWorldX = (uiState.currentLon + 180.0) / 360.0 * worldSize
                                            val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldSize

                                            val tappedWorldX = centerWorldX + (tapOffset.x - screenWidth / 2f)
                                            val tappedWorldY = centerWorldY + (tapOffset.y - screenHeight / 2f)

                                            val newLon = (tappedWorldX / worldSize) * 360.0 - 180.0
                                            val yNorm = 0.5 - (tappedWorldY / worldSize)
                                            val newLat = atan(sinh(yNorm * 2.0 * PI)) * 180.0 / PI

                                            viewModel.zoomInAt(newLat.coerceIn(-85.0, 85.0), newLon.coerceIn(-180.0, 180.0))
                                        },
                                    )
                                }
                                launch {
                                    detectDragGestures(
                                        onDragEnd = {
                                            if (offsetX != 0f || offsetY != 0f) {
                                                val worldSize = (1 shl uiState.zoom) * 256.0
                                                val latRad = uiState.currentLat * PI / 180.0
                                                val centerWorldX = (uiState.currentLon + 180.0) / 360.0 * worldSize
                                                val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldSize

                                                val newWorldX = centerWorldX - offsetX
                                                val newWorldY = centerWorldY - offsetY

                                                val newLon = (newWorldX / worldSize) * 360.0 - 180.0
                                                val yNorm = 0.5 - (newWorldY / worldSize)
                                                val newLat = atan(sinh(yNorm * 2.0 * PI)) * 180.0 / PI

                                                offsetX = 0f
                                                offsetY = 0f
                                                viewModel.onLocationUpdated(newLat.coerceIn(-85.0, 85.0), newLon.coerceIn(-180.0, 180.0))
                                            }
                                        },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        offsetX += dragAmount.x
                                        offsetY += dragAmount.y
                                    }
                                }
                            }
                        },
                ) {
                    val screenWidth = constraints.maxWidth.toFloat()
                    val screenHeight = constraints.maxHeight.toFloat()
                    val worldSize = (1 shl uiState.zoom) * 256.0
                    val latRad = uiState.currentLat * PI / 180.0
                    val centerWorldX = (uiState.currentLon + 180.0) / 360.0 * worldSize
                    val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldSize

                    val tiles = uiState.tiles
                    val error = uiState.tileLoadError

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (tiles.isNotEmpty()) {
                            tiles.entries.sortedWith(compareBy({ it.key.second }, { it.key.first })).forEach { (key, bitmap) ->
                                val tx = key.first
                                val ty = key.second
                                val tileWorldX = tx * 256.0
                                val tileWorldY = ty * 256.0

                                val screenX = (tileWorldX - centerWorldX) + (screenWidth / 2f) + offsetX
                                val screenY = (tileWorldY - centerWorldY) + (screenHeight / 2f) + offsetY

                                Box(
                                    modifier = Modifier
                                        .size(256.dp)
                                        .graphicsLayer(
                                            translationX = screenX.toFloat(),
                                            translationY = screenY.toFloat(),
                                        ),
                                ) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Tile $tx,$ty",
                                        contentScale = ContentScale.None,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        } else if (error != null) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "Não foi possível carregar o mapa",
                                    color = Color(0xFFD32F2F),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = error, color = cor_preto, fontSize = 12.sp)
                            }
                        }

                        // Marcadores das ocorrências reais da entidade (selecionada desenhada por cima)
                        uiState.incidents
                            .sortedBy { it.id == uiState.selectedIncident?.id }
                            .forEach { incident ->
                            if (incident.x != 0.0 || incident.y != 0.0) {
                                val incLatRad = incident.y.coerceIn(-85.0, 85.0) * PI / 180.0
                                val incWorldX = (incident.x + 180.0) / 360.0 * worldSize
                                val incWorldY = (1.0 - ln(tan(incLatRad) + 1.0 / cos(incLatRad)) / PI) / 2.0 * worldSize

                                val pinSizePx = 28f
                                val pinX = (incWorldX - centerWorldX) + (screenWidth / 2f) + offsetX - (pinSizePx / 2f)
                                val pinY = (incWorldY - centerWorldY) + (screenHeight / 2f) + offsetY - (pinSizePx / 2f)

                                if (pinX in -40f..(screenWidth + 40f) && pinY in -40f..(screenHeight + 40f)) {
                                    val isSelected = uiState.selectedIncident?.id == incident.id
                                    Surface(
                                        modifier = Modifier
                                            .size(if (isSelected) 34.dp else 28.dp)
                                            .graphicsLayer(
                                                translationX = pinX.toFloat(),
                                                translationY = pinY.toFloat(),
                                            )
                                            .clickable { viewModel.selectIncident(incident) },
                                        shape = CircleShape,
                                        color = if (isSelected) cor_primaria else incident.state.textColor,
                                        border = BorderStroke(2.dp, Color.White),
                                        shadowElevation = if (isSelected) 6.dp else 3.dp,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "#${incident.id}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Barra superior flutuante: contagem + filtro incluir fechadas
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.94f),
                                shadowElevation = 2.dp,
                            ) {
                                Text(
                                    text = "${uiState.incidents.size} ocorrências da entidade",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cor_preto,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            FilterChip(
                                selected = uiState.includeClosed,
                                onClick = { viewModel.onToggleIncludeClosed() },
                                label = { Text("Incluir fechadas") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.94f),
                                    selectedContainerColor = Color(0xFFD0F0C0),
                                ),
                            )
                        }

                        // Botões de Zoom In (+) e Zoom Out (-)
                        val canZoomIn = uiState.zoom < DesktopManagerMapViewModel.MAX_ZOOM
                        val canZoomOut = uiState.zoom > DesktopManagerMapViewModel.MIN_ZOOM
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable(enabled = canZoomIn) { viewModel.zoomIn() },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "+",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (canZoomIn) cor_preto else cor_preto.copy(alpha = 0.3f),
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable(enabled = canZoomOut) { viewModel.zoomOut() },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "–",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (canZoomOut) cor_preto else cor_preto.copy(alpha = 0.3f),
                                    )
                                }
                            }
                        }

                        uiState.incidentsError?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            ) {
                                MessageBanner(type = MessageType.ERROR, text = msg)
                            }
                        }

                        uiState.actionMessage?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(12.dp),
                            ) {
                                MessageBanner(type = MessageType.SUCCESS, text = msg)
                            }
                        }
                    }
                }
            }

            // Direita - DETALHES + AÇÕES DA OCORRÊNCIA SELECIONADA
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
                        Text(
                            text = if (uiState.isLoadingIncidents) {
                                "A carregar ocorrências da entidade..."
                            } else {
                                "Seleciona um marcador no mapa para ver os detalhes."
                            },
                            fontSize = 14.sp,
                            color = Color.DarkGray,
                        )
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
                        onViewOnMapClick = null,
                    )
                }
            }
        }
    }
}
