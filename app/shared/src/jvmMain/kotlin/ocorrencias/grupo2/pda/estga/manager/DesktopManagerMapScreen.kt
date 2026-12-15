package ocorrencias.grupo2.pda.estga.manager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.incidents.IncidentFeedItem
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.components.RemoteImageComponent
import ocorrencias.grupo2.pda.estga.components.UiComponent
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import org.jetbrains.compose.resources.painterResource
import pdaocorrencias.app.shared.generated.resources.Res
import pdaocorrencias.app.shared.generated.resources.logo_ocorrencias
import kotlin.math.*

@Composable
fun DesktopManagerMapScreen(
    viewModel: DesktopManagerMapViewModel = viewModel { DesktopManagerMapViewModel() },
    onLogoutClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onTabSelected: (ManagerNavTab) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    DesktopManagerLayout(
        entityName = uiState.entityName,
        selectedTab = ManagerNavTab.MAPA,
        onTabSelected = onTabSelected,
        onLogoutClick = onLogoutClick,
        onProfileClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Esquerda - MAPA
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.White)
            ) {
                var offsetX by remember { mutableStateOf(0f) }
                var offsetY by remember { mutableStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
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
                        }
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
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(text = "Não foi possível carregar o mapa", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = error, color = cor_preto, fontSize = 12.sp)
                            }
                        }

                        // Botões de Zoom In (+) e Zoom Out (-)
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(38.dp).clickable { viewModel.zoomIn() },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = cor_preto)
                                }
                            }
                            Surface(
                                modifier = Modifier.size(38.dp).clickable { viewModel.zoomOut() },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("–", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = cor_preto)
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
                    IncidentDetailPanel(uiState.selectedIncident!!)
                }
            }
        }
    }
}

@Composable
private fun IncidentDetailPanel(incident: IncidentFeedItem) {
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

        // No Mock do IncidentFeedItem nao temos um ID da photo
        // O Componente RemoteImage do próprio projeto faz fetch e exibe as fotos ou um default state (Cinza c/ icon)
        val imageComponent = RemoteImageComponent(
            ref = "",
            api = PhotosApi(),
            contentDescription = "Foto da ocorrência"
        )
        imageComponent.Render(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Descrição", fontSize = 11.sp, color = Color.Gray)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Ocorrência descrita pelo cidadão. Relativamente perto da zona assinalada. Pode causar perigo para a circulação.",
            fontSize = 13.sp,
            color = Color.DarkGray
        )
    }
}
