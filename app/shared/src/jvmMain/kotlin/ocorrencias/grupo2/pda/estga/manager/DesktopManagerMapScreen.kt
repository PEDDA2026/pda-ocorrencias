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
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.map.MapViewport
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.White),
            ) {
                val density = LocalDensity.current
                val tileSizePxInt = with(density) { 256.dp.roundToPx() }
                val tileSizeDp = with(density) { tileSizePxInt.toDp() }
                val tileSizePx = tileSizePxInt.toDouble()

                val latestUiState by rememberUpdatedState(uiState)
                val latestTileSizePx by rememberUpdatedState(tileSizePx)

                var offsetX by remember { mutableStateOf(0f) }
                var offsetY by remember { mutableStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFE5F5ED), RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            coroutineScope {
                                launch {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            val state = latestUiState
                                            val gestureViewport = MapViewport(
                                                centerLat = state.currentLat,
                                                centerLon = state.currentLon,
                                                zoom = state.zoom,
                                                tileSizePx = latestTileSizePx,
                                                viewportWidthPx = size.width.toDouble(),
                                                viewportHeightPx = size.height.toDouble(),
                                                panOffsetXPx = offsetX.toDouble(),
                                                panOffsetYPx = offsetY.toDouble(),
                                            )
                                            val target = gestureViewport.screenToLatLon(
                                                tapOffset.x.toDouble(),
                                                tapOffset.y.toDouble(),
                                            )
                                            offsetX = 0f
                                            offsetY = 0f
                                            viewModel.zoomInAt(target.lat, target.lon)
                                        },
                                    )
                                }
                                launch {
                                    detectDragGestures(
                                        onDragEnd = {
                                            if (offsetX != 0f || offsetY != 0f) {
                                                val state = latestUiState
                                                val gestureViewport = MapViewport(
                                                    centerLat = state.currentLat,
                                                    centerLon = state.currentLon,
                                                    zoom = state.zoom,
                                                    tileSizePx = latestTileSizePx,
                                                    viewportWidthPx = size.width.toDouble(),
                                                    viewportHeightPx = size.height.toDouble(),
                                                )
                                                val newCenter = gestureViewport.centerAfterPan(
                                                    offsetX.toDouble(),
                                                    offsetY.toDouble(),
                                                )
                                                offsetX = 0f
                                                offsetY = 0f
                                                viewModel.onLocationUpdated(newCenter.lat, newCenter.lon)
                                            }
                                        },
                                        onDragCancel = {
                                            offsetX = 0f
                                            offsetY = 0f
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
                    val viewport = MapViewport(
                        centerLat = uiState.currentLat,
                        centerLon = uiState.currentLon,
                        zoom = uiState.zoom,
                        tileSizePx = tileSizePx,
                        viewportWidthPx = constraints.maxWidth.toDouble(),
                        viewportHeightPx = constraints.maxHeight.toDouble(),
                        panOffsetXPx = offsetX.toDouble(),
                        panOffsetYPx = offsetY.toDouble(),
                    )
                    val cullMarginPx = with(density) { 40.dp.toPx() }

                    val tiles = uiState.tiles
                    val error = uiState.tileLoadError

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (tiles.isNotEmpty()) {
                            tiles.entries.sortedWith(compareBy({ it.key.second }, { it.key.first })).forEach { (key, bitmap) ->
                                val tx = key.first
                                val ty = key.second
                                val pos = viewport.tileTopLeft(tx, ty)

                                Box(
                                    modifier = Modifier
                                        .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                                        .size(tileSizeDp)
                                        .graphicsLayer(
                                            translationX = pos.x,
                                            translationY = pos.y,
                                        ),
                                ) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Tile $tx,$ty",
                                        contentScale = ContentScale.FillBounds,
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

                        uiState.incidents
                            .sortedBy { it.id == uiState.selectedIncident?.id }
                            .forEach { incident ->
                                if (incident.x != 0.0 || incident.y != 0.0) {
                                    val isSelected = uiState.selectedIncident?.id == incident.id
                                    val pinSize = if (isSelected) 34.dp else 28.dp
                                    val pinSizePx = with(density) { pinSize.toPx().toDouble() }
                                    val pinCenter = viewport.latLonToScreen(incident.y, incident.x)

                                    if (pinCenter.x in -cullMarginPx..(screenWidth + cullMarginPx) &&
                                        pinCenter.y in -cullMarginPx..(screenHeight + cullMarginPx)
                                    ) {
                                        val pinPos = viewport.markerTopLeft(incident.y, incident.x, pinSizePx)
                                        Surface(
                                            modifier = Modifier
                                                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                                                .size(pinSize)
                                                .graphicsLayer(
                                                    translationX = pinPos.x,
                                                    translationY = pinPos.y,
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
