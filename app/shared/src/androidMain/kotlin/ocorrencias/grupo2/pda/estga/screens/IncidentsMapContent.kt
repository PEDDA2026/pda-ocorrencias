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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.components.FeedFilterBar
import ocorrencias.grupo2.pda.estga.components.FeedLocationAction
import ocorrencias.grupo2.pda.estga.components.FeedSearchField
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.rememberLocationPermissionRequester
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.incidents.UserLocation
import ocorrencias.grupo2.pda.estga.map.MapViewport
import ocorrencias.grupo2.pda.estga.map.WebMercator
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedViewModel
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

/** Pesquisa, filtros e mapa de ocorrências, sem as barras de cada perfil. */
@Composable
internal fun IncidentsMapContent(
    feedViewModel: FeedViewModel,
    mapViewModel: IncidentsMapViewModel,
    snackbar: SnackbarHostState,
    onIncidentClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val feedState by feedViewModel.uiState.collectAsState()
    val mapState by mapViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val tracker = remember(context) { LocationTracker(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var aLocalizar by remember { mutableStateOf(false) }

    fun centrarNoDispositivo() {
        if (aLocalizar) return
        aLocalizar = true
        scope.launch {
            val result = try {
                tracker.lastKnownLocation()
            } finally {
                aLocalizar = false
            }
            when (result) {
                is LocationResult.Success -> {
                    val coordinate = result.coordinate
                    mapViewModel.updateUserLocation(
                        UserLocation(coordinate.lat, coordinate.lon, result.accuracyMeters),
                    )
                    feedViewModel.updateUserLocation(coordinate)
                }
                LocationResult.NoSignal -> {
                    snackbar.showSnackbar(
                        message = LocationResult.MAP_NO_SIGNAL_MESSAGE,
                        duration = SnackbarDuration.Long,
                    )
                }
                else -> {
                    snackbar.showSnackbar(
                        message = result.toErrorMessage(),
                        duration = SnackbarDuration.Long,
                    )
                }
            }
        }
    }

    val locationRequester = rememberLocationPermissionRequester(
        saveAction = FeedLocationAction::encode,
        restoreAction = FeedLocationAction::decode,
        onActionGranted = { action ->
            when (action) {
                FeedLocationAction.ToggleNearMe -> feedViewModel.toggleNearMe()
                is FeedLocationAction.SelectRadius -> feedViewModel.selectRadiusMeters(action.meters)
                FeedLocationAction.CenterMap -> centrarNoDispositivo()
            }
        },
        onDeniedMessage = { message ->
            scope.launch { snackbar.showSnackbar(message) }
        },
    )

    LaunchedEffect(feedState.filter.lat, feedState.filter.lon) {
        val lat = feedState.filter.lat
        val lon = feedState.filter.lon
        if (lat != null && lon != null && mapState.userLocation == null && mapState.focusedIncidentId == null) {
            mapViewModel.updateUserLocation(UserLocation(lat, lon))
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().then(modifier).padding(horizontal = 16.dp),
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
                    locationRequester.run(
                        action = FeedLocationAction.ToggleNearMe,
                        requirePrecise = false,
                        rationaleMessage = "Permite a localização para ordenar e filtrar ocorrências perto de ti.",
                        deniedMessage = "Sem permissão de localização, não é possível filtrar por proximidade.",
                    )
                }
            },
            onSelectCategory = feedViewModel::selectCategory,
            onSelectRadiusMeters = { meters ->
                if (meters == null || (feedState.filter.lat != null && feedState.filter.lon != null)) {
                    feedViewModel.selectRadiusMeters(meters)
                } else {
                    locationRequester.run(
                        action = FeedLocationAction.SelectRadius(meters),
                        requirePrecise = false,
                        rationaleMessage = "Permite a localização para ordenar e filtrar ocorrências perto de ti.",
                        deniedMessage = "Sem permissão de localização, não é possível filtrar por proximidade.",
                    )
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

        val density = LocalDensity.current
        val tileSizePxInt = with(density) { 256.dp.roundToPx() }
        val tileSizeDp = with(density) { tileSizePxInt.toDp() }
        val tileSizePx = tileSizePxInt.toDouble()

        val latestMapState by rememberUpdatedState(mapState)
        val latestTileSizePx by rememberUpdatedState(tileSizePx)

        var offsetX by remember { mutableStateOf(0f) }
        var offsetY by remember { mutableStateOf(0f) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .background(Color(0xFFE5F5ED), RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    coroutineScope {
                        launch {
                            detectTapGestures(
                                onDoubleTap = { tapOffset ->
                                    val state = latestMapState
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
                                    mapViewModel.zoomInAt(target.lat, target.lon)
                                },
                            )
                        }
                        launch {
                            detectDragGestures(
                                onDragEnd = {
                                    if (offsetX != 0f || offsetY != 0f) {
                                        val state = latestMapState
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
                                        mapViewModel.onLocationUpdated(newCenter.lat, newCenter.lon)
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
                centerLat = mapState.currentLat,
                centerLon = mapState.currentLon,
                zoom = mapState.zoom,
                tileSizePx = tileSizePx,
                viewportWidthPx = constraints.maxWidth.toDouble(),
                viewportHeightPx = constraints.maxHeight.toDouble(),
                panOffsetXPx = offsetX.toDouble(),
                panOffsetYPx = offsetY.toDouble(),
            )
            val cullMarginPx = with(density) { 80.dp.toPx() }

            val tiles = mapState.tiles
            val error = mapState.tileLoadError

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
                        if (item.x != 0.0 || item.y != 0.0) {
                            val isFocused = item.id == focusedId
                            val pinSize = if (isFocused) 44.dp else 36.dp
                            val pinPx = with(density) { pinSize.toPx().toDouble() }
                            val markerCenter = viewport.latLonToScreen(item.y, item.x)

                            if (markerCenter.x in -cullMarginPx..(screenWidth + cullMarginPx) &&
                                markerCenter.y in -cullMarginPx..(screenHeight + cullMarginPx)
                            ) {
                                val markerPos = viewport.markerTopLeft(item.y, item.x, pinPx)
                                val icon = item.categoryIcon().ifBlank { "📍" }
                                val pinBgColor = item.state.backgroundColor
                                val pinBorderColor = if (isFocused) cor_primaria else item.state.textColor

                                Surface(
                                    modifier = Modifier
                                        .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                                        .graphicsLayer(
                                            translationX = markerPos.x,
                                            translationY = markerPos.y,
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
                        val pinSize = 44.dp
                        val pinPx = with(density) { pinSize.toPx().toDouble() }
                        val markerCenter = viewport.latLonToScreen(focusedLat, focusedLon)

                        if (markerCenter.x in -cullMarginPx..(screenWidth + cullMarginPx) &&
                            markerCenter.y in -cullMarginPx..(screenHeight + cullMarginPx)
                        ) {
                            val markerPos = viewport.markerTopLeft(focusedLat, focusedLon, pinPx)
                            Surface(
                                modifier = Modifier
                                    .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                                    .graphicsLayer(
                                        translationX = markerPos.x,
                                        translationY = markerPos.y,
                                    )
                                    .clickable { onIncidentClick(focusedId) },
                                shape = RoundedCornerShape(50),
                                color = Color.White,
                                shadowElevation = 10.dp,
                                border = BorderStroke(3.dp, cor_primaria),
                            ) {
                                Box(
                                    modifier = Modifier.size(pinSize),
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
                    val userDotSize = 32.dp
                    val userDotPx = with(density) { userDotSize.toPx().toDouble() }
                    val userPos = viewport.markerTopLeft(userLoc.latitude, userLoc.longitude, userDotPx)

                    Box(
                        modifier = Modifier
                            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                            .size(userDotSize)
                            .graphicsLayer(
                                translationX = userPos.x,
                                translationY = userPos.y,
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

                val canZoomIn = mapState.zoom < WebMercator.MAX_ZOOM
                val canZoomOut = mapState.zoom > WebMercator.MIN_ZOOM
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clickable(enabled = canZoomIn) { mapViewModel.zoomIn() },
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
                            .clickable(enabled = canZoomOut) { mapViewModel.zoomOut() },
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

                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .semantics { contentDescription = "Centrar na minha localização" }
                            .clickable(enabled = !aLocalizar) {
                                locationRequester.run(
                                    action = FeedLocationAction.CenterMap,
                                    requirePrecise = false,
                                    rationaleMessage = "Permite a localização para centrar o mapa na tua posição.",
                                    deniedMessage = "Sem permissão, o mapa não consegue centrar-se na tua posição.",
                                )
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
