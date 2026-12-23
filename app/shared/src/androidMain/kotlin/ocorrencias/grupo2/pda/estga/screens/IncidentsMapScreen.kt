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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.components.AppBottomBar
import ocorrencias.grupo2.pda.estga.components.FeedFilterBar
import ocorrencias.grupo2.pda.estga.components.FeedSearchField
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.PendingLocationAction
import ocorrencias.grupo2.pda.estga.components.ReportIncidentFab
import ocorrencias.grupo2.pda.estga.components.rememberLocationPermissionGate
import ocorrencias.grupo2.pda.estga.geo.Coordinate
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedMode
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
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
    feedViewModel: FeedViewModel,
    mapViewModel: IncidentsMapViewModel,
    isAuthenticated: Boolean = true,
    onLoginClick: () -> Unit = {},
    onListClick: () -> Unit = {},
    onIncidentClick: (Int) -> Unit = {},
    onReportClick: () -> Unit = {},
    onTabSelected: (MainNavTab) -> Unit = {},
) {
    val feedState by feedViewModel.uiState.collectAsState()
    val mapState by mapViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val tracker = remember(context) { LocationTracker(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var aLocalizar by remember { mutableStateOf(false) }

    fun centrarNoDispositivo() {
        if (aLocalizar) return
        aLocalizar = true
        scope.launch {
            val location = try {
                tracker.currentLocation()
            } finally {
                aLocalizar = false
            }
            if (location != null) {
                mapViewModel.updateUserLocation(location)
                feedViewModel.updateUserLocation(Coordinate(lat = location.latitude, lon = location.longitude))
            } else {
                snackbar.showSnackbar(
                    message = "Localização indisponível. Confirma se está ativa e tenta novamente.",
                    duration = SnackbarDuration.Long,
                )
            }
        }
    }

    val locationGate = rememberLocationPermissionGate(snackbar) { action ->
        when (action) {
            PendingLocationAction.ToggleNearMe -> feedViewModel.toggleNearMe()
            is PendingLocationAction.SelectRadius -> feedViewModel.selectRadiusMeters(action.meters)
            PendingLocationAction.CenterMap -> centrarNoDispositivo()
        }
    }

    LaunchedEffect(feedState.filter.lat, feedState.filter.lon) {
        val lat = feedState.filter.lat
        val lon = feedState.filter.lon
        if (lat != null && lon != null && mapState.userLocation == null && mapState.focusedIncidentId == null) {
            mapViewModel.updateUserLocation(UserLocation(lat, lon))
        }
    }

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                MapTopBar(
                    isAuthenticated = isAuthenticated,
                    onListClick = {
                        feedViewModel.setMode(FeedMode.LIST)
                        onListClick()
                    },
                    onLoginClick = onLoginClick,
                )
            },
            bottomBar = {
                if (isAuthenticated) {
                    AppBottomBar(
                        selectedTab = MainNavTab.OCORRENCIAS,
                        onTabSelected = onTabSelected,
                    )
                }
            },
            floatingActionButton = {
                if (isAuthenticated) {
                    ReportIncidentFab(onClick = onReportClick)
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                FeedSearchField(
                    query = feedState.searchQuery,
                    onQueryChange = feedViewModel::search,
                )

                Spacer(modifier = Modifier.height(12.dp))

                FeedFilterBar(
                    state = feedState,
                    onToggleNearMe = {
                        if (feedState.filter.nearMe) {
                            feedViewModel.toggleNearMe()
                        } else {
                            locationGate.run(PendingLocationAction.ToggleNearMe)
                        }
                    },
                    onSelectCategory = feedViewModel::selectCategory,
                    onSelectRadiusMeters = { meters ->
                        if (meters == null || (feedState.filter.lat != null && feedState.filter.lon != null)) {
                            feedViewModel.selectRadiusMeters(meters)
                        } else {
                            locationGate.run(PendingLocationAction.SelectRadius(meters))
                        }
                    },
                    onToggleIncludeClosed = feedViewModel::toggleIncludeClosed,
                )

                if (feedState.errorMessage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    MessageBanner(
                        type = MessageType.ERROR,
                        text = feedState.errorMessage!!,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                var offsetX by remember { mutableStateOf(0f) }
                var offsetY by remember { mutableStateOf(0f) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .background(Color(0xFFE5F5ED), RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(mapState.zoom) {
                            coroutineScope {
                                launch {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            val screenWidth = size.width.toFloat()
                                            val screenHeight = size.height.toFloat()
                                            val W = (1 shl mapState.zoom) * 256.0
                                            val latRad = mapState.currentLat * PI / 180.0
                                            val centerWorldX = (mapState.currentLon + 180.0) / 360.0 * W
                                            val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * W

                                            val tapOffsetX = tapOffset.x - (screenWidth / 2f)
                                            val tapOffsetY = tapOffset.y - (screenHeight / 2f)

                                            val tappedWorldX = centerWorldX + tapOffsetX
                                            val tappedWorldY = centerWorldY + tapOffsetY

                                            val newLon = (tappedWorldX / W) * 360.0 - 180.0
                                            val yNorm = 0.5 - (tappedWorldY / W)
                                            val latRadNew = atan(sinh(yNorm * 2.0 * PI))
                                            val newLat = latRadNew * 180.0 / PI

                                            mapViewModel.zoomInAt(newLat.coerceIn(-90.0, 90.0), newLon.coerceIn(-180.0, 180.0))
                                        }
                                    )
                                }
                                launch {
                                    detectDragGestures(
                                        onDragEnd = {
                                            if (offsetX != 0f || offsetY != 0f) {
                                                val W = (1 shl mapState.zoom) * 256.0
                                                val latRad = mapState.currentLat * PI / 180.0
                                                val centerWorldX = (mapState.currentLon + 180.0) / 360.0 * W
                                                val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * W

                                                val newWorldX = centerWorldX - offsetX
                                                val newWorldY = centerWorldY - offsetY

                                                val newLon = (newWorldX / W) * 360.0 - 180.0
                                                val yNorm = 0.5 - (newWorldY / W)
                                                val latRadNew = atan(sinh(yNorm * 2.0 * PI))
                                                val newLat = latRadNew * 180.0 / PI

                                                offsetX = 0f
                                                offsetY = 0f
                                                mapViewModel.onLocationUpdated(newLat.coerceIn(-90.0, 90.0), newLon.coerceIn(-180.0, 180.0))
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
                    val W = (1 shl mapState.zoom) * 256.0
                    val latRad = mapState.currentLat * PI / 180.0
                    val centerWorldX = (mapState.currentLon + 180.0) / 360.0 * W
                    val centerWorldY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * W

                    val tiles = mapState.tiles
                    val error = mapState.tileLoadError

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

                        val focusedId = mapState.focusedIncidentId
                        val focusedInList = focusedId != null && feedState.incidents.any { it.id == focusedId }

                        feedState.incidents
                            .sortedBy { it.id == focusedId }
                            .forEach { item ->
                                if (item.x != 0.0 && item.y != 0.0) {
                                    val incLatRad = item.y * PI / 180.0
                                    val incWorldX = (item.x + 180.0) / 360.0 * W
                                    val incWorldY = (1.0 - ln(tan(incLatRad) + 1.0 / cos(incLatRad)) / PI) / 2.0 * W

                                    val markerScreenX = (incWorldX - centerWorldX) + (screenWidth / 2f) + offsetX
                                    val markerScreenY = (incWorldY - centerWorldY) + (screenHeight / 2f) + offsetY

                                    if (markerScreenX in -150f..(screenWidth + 150f) &&
                                        markerScreenY in -150f..(screenHeight + 150f)
                                    ) {
                                        val isFocused = item.id == focusedId
                                        val icon = item.categoryIcon().ifBlank { "📍" }
                                        val pinBgColor = item.state.backgroundColor
                                        val pinBorderColor = if (isFocused) cor_primaria else item.state.textColor
                                        val pinSize = if (isFocused) 44.dp else 36.dp
                                        val halfPinPx = if (isFocused) 22f else 18f

                                        Surface(
                                            modifier = Modifier
                                                .graphicsLayer(
                                                    translationX = markerScreenX.toFloat() - halfPinPx,
                                                    translationY = markerScreenY.toFloat() - halfPinPx,
                                                )
                                                .clickable { onIncidentClick(item.id) },
                                            shape = RoundedCornerShape(50),
                                            color = pinBgColor,
                                            shadowElevation = if (isFocused) 10.dp else 6.dp,
                                            border = BorderStroke(if (isFocused) 3.dp else 2.dp, pinBorderColor),
                                        ) {
                                            Box(
                                                modifier = Modifier.size(pinSize),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(text = icon, fontSize = if (isFocused) 22.sp else 18.sp)
                                            }
                                        }
                                    }
                                }
                            }

                        if (focusedId != null && !focusedInList) {
                            val focusedLat = mapState.focusedLat
                            val focusedLon = mapState.focusedLon
                            if (focusedLat != null && focusedLon != null) {
                                val incLatRad = focusedLat * PI / 180.0
                                val incWorldX = (focusedLon + 180.0) / 360.0 * W
                                val incWorldY = (1.0 - ln(tan(incLatRad) + 1.0 / cos(incLatRad)) / PI) / 2.0 * W

                                val markerScreenX = (incWorldX - centerWorldX) + (screenWidth / 2f) + offsetX
                                val markerScreenY = (incWorldY - centerWorldY) + (screenHeight / 2f) + offsetY

                                if (markerScreenX in -150f..(screenWidth + 150f) &&
                                    markerScreenY in -150f..(screenHeight + 150f)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .graphicsLayer(
                                                translationX = markerScreenX.toFloat() - 22f,
                                                translationY = markerScreenY.toFloat() - 22f,
                                            )
                                            .clickable { onIncidentClick(focusedId) },
                                        shape = RoundedCornerShape(50),
                                        color = Color.White,
                                        shadowElevation = 10.dp,
                                        border = BorderStroke(3.dp, cor_primaria),
                                    ) {
                                        Box(
                                            modifier = Modifier.size(44.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(text = "📍", fontSize = 22.sp)
                                        }
                                    }
                                }
                            }
                        }

                        val userLoc = mapState.userLocation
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

                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable { mapViewModel.zoomIn() },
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
                                    .clickable { mapViewModel.zoomOut() },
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

                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
                                    .semantics { contentDescription = "Centrar na minha localização" }
                                    .clickable(enabled = !aLocalizar) {
                                        locationGate.run(PendingLocationAction.CenterMap)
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
    isAuthenticated: Boolean,
    onListClick: () -> Unit,
    onLoginClick: () -> Unit,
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lista",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_primaria,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onListClick),
                )
                if (!isAuthenticated) {
                    Text(
                        text = "Entrar",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_primaria,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable(onClick = onLoginClick),
                    )
                }
            }
        }
    }
}
