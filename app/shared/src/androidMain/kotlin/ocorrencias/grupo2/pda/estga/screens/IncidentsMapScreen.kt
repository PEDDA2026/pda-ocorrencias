package ocorrencias.grupo2.pda.estga.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.FilterChipButton
import ocorrencias.grupo2.pda.estga.components.ReportIncidentFab
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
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
fun IncidentsMapScreen(
    viewModel: IncidentsMapViewModel = viewModel { IncidentsMapViewModel() },
    onListClick: () -> Unit = {},
    onReportClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    var radiusExpanded by remember { mutableStateOf(false) }

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                MapTopBar(onListClick = onListClick)
            },
            bottomBar = {
                AppBottomBar(
                    selectedTab = uiState.selectedTab,
                    onTabSelected = { tab ->
                        viewModel.onTabSelected(tab)
                        onTabSelected(tab)
                    },
                )
            },
            floatingActionButton = {
                ReportIncidentFab(onClick = onReportClick)
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Filtros (Localização, Categorias, Raio: 1km, 5km, 10km, 25km, 50km)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChipButton(
                        label = "Localização",
                        onClick = { /* Selecionar localização ou freguesia */ },
                    )
                    FilterChipButton(
                        label = "Categorias",
                        onClick = { /* Selecionar categorias da BD */ },
                    )
                    Box {
                        FilterChipButton(
                            label = "Raio: ${uiState.selectedRadiusKm}km",
                            onClick = { radiusExpanded = true },
                        )
                        DropdownMenu(
                            expanded = radiusExpanded,
                            onDismissRequest = { radiusExpanded = false },
                        ) {
                            uiState.availableRadii.forEach { radius ->
                                DropdownMenuItem(
                                    text = { Text("$radius km") },
                                    onClick = {
                                        viewModel.onRadiusSelected(radius)
                                        radiusExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Área do Mapa com Grelha 10x10 de Tiles, Double Tap Zoom focado no toque e Drag Panning
                var offsetX by remember { mutableStateOf(0f) }
                var offsetY by remember { mutableStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .background(Color(0xFFE5F5ED), RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(uiState.zoom) {
                            coroutineScope {
                                launch {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            val screenWidth = size.width.toFloat()
                                            val screenHeight = size.height.toFloat()
                                            val W = (1 shl uiState.zoom) * 256.0
                                            val latRad = uiState.currentLat * PI / 180.0
                                            val centerWorldX = (uiState.currentLon + 180.0) / 360.0 * W
                                            val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * W

                                            val tapOffsetX = tapOffset.x - (screenWidth / 2f)
                                            val tapOffsetY = tapOffset.y - (screenHeight / 2f)

                                            val tappedWorldX = centerWorldX + tapOffsetX
                                            val tappedWorldY = centerWorldY + tapOffsetY

                                            val newLon = (tappedWorldX / W) * 360.0 - 180.0
                                            val yNorm = 0.5 - (tappedWorldY / W)
                                            val latRadNew = atan(sinh(yNorm * 2.0 * PI))
                                            val newLat = latRadNew * 180.0 / PI

                                            viewModel.zoomInAt(newLat.coerceIn(-90.0, 90.0), newLon.coerceIn(-180.0, 180.0))
                                        }
                                    )
                                }
                                launch {
                                    detectDragGestures(
                                        onDragEnd = {
                                            if (offsetX != 0f || offsetY != 0f) {
                                                val W = (1 shl uiState.zoom) * 256.0
                                                val latRad = uiState.currentLat * PI / 180.0
                                                val centerWorldX = (uiState.currentLon + 180.0) / 360.0 * W
                                                val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * W

                                                val newWorldX = centerWorldX - offsetX
                                                val newWorldY = centerWorldY - offsetY

                                                val newLon = (newWorldX / W) * 360.0 - 180.0
                                                val yNorm = 0.5 - (newWorldY / W)
                                                val latRadNew = atan(sinh(yNorm * 2.0 * PI))
                                                val newLat = latRadNew * 180.0 / PI

                                                offsetX = 0f
                                                offsetY = 0f
                                                viewModel.onLocationUpdated(newLat.coerceIn(-90.0, 90.0), newLon.coerceIn(-180.0, 180.0))
                                            }
                                        }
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
                    val W = (1 shl uiState.zoom) * 256.0
                    val latRad = uiState.currentLat * PI / 180.0
                    val centerWorldX = (uiState.currentLon + 180.0) / 360.0 * W
                    val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * W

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
                                            translationY = screenY.toFloat()
                                        )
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
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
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
                                Text(
                                    text = error,
                                    color = cor_preto,
                                    fontSize = 12.sp,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "A carregar mapa (TilesApi)...",
                                    color = cor_primaria,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                            }
                        }

                        // Marcador georreferenciado da localização atual do dispositivo no mapa
                        val userLoc = uiState.userLocation
                        if (userLoc != null) {
                            val userLatRad = userLoc.latitude * PI / 180.0
                            val userWorldX = (userLoc.longitude + 180.0) / 360.0 * W
                            val userWorldY = (1.0 - ln(tan(userLatRad) + 1.0 / cos(userLatRad)) / PI) / 2.0 * W

                            val markerScreenX = (userWorldX - centerWorldX) + (screenWidth / 2f) + offsetX
                            val markerScreenY = (userWorldY - centerWorldY) + (screenHeight / 2f) + offsetY

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .graphicsLayer(
                                        translationX = markerScreenX.toFloat() - 16f,
                                        translationY = markerScreenY.toFloat() - 16f
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = cor_primaria,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.size(20.dp),
                                    border = BorderStroke(2.dp, Color.White),
                                ) {}
                            }
                        }

                        // Botões de Zoom In (+), Zoom Out (-) e Foco GPS no canto superior direito
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable { viewModel.zoomIn() },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "+",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = cor_preto,
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable { viewModel.zoomOut() },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "–",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = cor_preto,
                                    )
                                }
                            }

                            val context = LocalContext.current
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable {
                                        LocationTracker(context).getLastKnownLocation { loc ->
                                            viewModel.updateUserLocation(loc)
                                        }
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "📍",
                                        fontSize = 16.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun MapTopBar(
    onListClick: () -> Unit,
) {
    Surface(
        color = Color.White,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Ocorrências",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
            Text(
                text = "Lista",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = cor_primaria,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable(onClick = onListClick),
            )
        }
    }
}
