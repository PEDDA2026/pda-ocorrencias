package ocorrencias.grupo2.pda.estga.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.api.AppResult
import ocorrencias.grupo2.pda.estga.api.PhotoSource
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.RemoteImageComponent
import ocorrencias.grupo2.pda.estga.components.StateBadge
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.presentation.incidents.IncidentDetailState
import ocorrencias.grupo2.pda.estga.presentation.incidents.IncidentDetailViewModel
import ocorrencias.grupo2.pda.estga.presentation.incidents.ProximityStatus
import ocorrencias.grupo2.pda.estga.presentation.incidents.VoteAction
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_em_analise
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_reportada
import ocorrencias.grupo2.pda.estga.theme.cor_secondaria
import ocorrencias.grupo2.pda.estga.theme.cor_tecnico_atribuido
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario
import pdaocorrencias.app.shared.generated.resources.Res
import pdaocorrencias.app.shared.generated.resources.photo_default_fallback

private val SoftPurpleBg = Color(0xFFEDE9FE)
private val SoftBlueBg = Color(0xFFDBEAFE)
private val SoftRedBg = Color(0xFFFEE2E2)
private val SoftAmberBg = Color(0xFFFEF3C7)
private val AmberAccent = Color(0xFFD97706)
private val AmberText = Color(0xFFB45309)
private val RelevanceActiveBg = Color(0xFFFFFBEB)
private val NeutralBorder = Color(0xFFD1D5DB)

@Composable
fun IncidentDetailScreen(
    viewModel: IncidentDetailViewModel,
    photosApi: PhotosApi = PhotosApi(),
    onBackClick: () -> Unit = {},
    onViewOnMapClick: (incidentId: Int, lat: Double, lon: Double) -> Unit = { _, _, _ -> },
    onResponsesClick: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val tracker = remember(context) { LocationTracker(context.applicationContext) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val action = pendingAction
        pendingAction = null
        if (action != null) {
            action()
        } else {
            viewModel.refreshDistance()
        }
    }

    fun triggerWithLocation(action: () -> Unit) {
        if (tracker.hasPermission()) {
            action()
        } else {
            pendingAction = action
            permissions.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    IncidentDetailContent(
        uiState = uiState,
        photoSource = photosApi,
        onBackClick = onBackClick,
        onRetryClick = viewModel::reload,
        onViewOnMapClick = onViewOnMapClick,
        onResponsesClick = onResponsesClick,
        onToggleRelevantClick = viewModel::toggleRelevant,
        onActivateLocationClick = { triggerWithLocation(viewModel::refreshDistance) },
        onValidateClick = { triggerWithLocation(viewModel::validateIncident) },
        onInvalidateClick = { triggerWithLocation(viewModel::invalidateIncident) },
    )
}

@Composable
internal fun IncidentDetailContent(
    uiState: IncidentDetailState,
    photoSource: PhotoSource,
    onBackClick: () -> Unit = {},
    onRetryClick: () -> Unit = {},
    onViewOnMapClick: (incidentId: Int, lat: Double, lon: Double) -> Unit = { _, _, _ -> },
    onResponsesClick: () -> Unit = {},
    onToggleRelevantClick: () -> Unit = {},
    onActivateLocationClick: () -> Unit = {},
    onValidateClick: () -> Unit = {},
    onInvalidateClick: () -> Unit = {},
) {
    val scrollState = rememberScrollState()
    var selectedPhotoIndex by remember(uiState.photoRefs) { mutableStateOf<Int?>(null) }

    AppTheme {
        selectedPhotoIndex?.let { initialIndex ->
            if (uiState.photoRefs.isNotEmpty()) {
                PhotoPreviewDialog(
                    photoRefs = uiState.photoRefs,
                    initialIndex = initialIndex.coerceIn(0, uiState.photoRefs.lastIndex),
                    photoSource = photoSource,
                    onDismiss = { selectedPhotoIndex = null },
                )
            }
        }

        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                DetailTopBar(
                    incidentId = uiState.incidentId,
                    responsesCount = uiState.responsesCount,
                    hasResponses = uiState.hasResponses,
                    onBackClick = onBackClick,
                    onResponsesClick = onResponsesClick,
                )
            },
        ) { innerPadding ->
            when {
                uiState.isLoading && !uiState.hasLoaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = cor_primaria)
                            Text(
                                text = "A carregar ocorrência...",
                                fontSize = 14.sp,
                                color = cor_texto_secundario,
                            )
                        }
                    }
                }

                uiState.errorMessage != null && !uiState.hasLoaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            MessageBanner(type = MessageType.ERROR, text = uiState.errorMessage)
                            Button(
                                onClick = onRetryClick,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                            ) {
                                Text(
                                    text = "Tentar novamente",
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        uiState.errorMessage?.let {
                            MessageBanner(type = MessageType.ERROR, text = it)
                        }

                        if (uiState.photoRefs.isNotEmpty()) {
                            PhotoGallery(
                                photoRefs = uiState.photoRefs,
                                photoSource = photoSource,
                                onPhotoClick = { index -> selectedPhotoIndex = index },
                            )
                        }

                        HeroCard(uiState = uiState)

                        LocationAndInfoCard(
                            uiState = uiState,
                            onViewOnMapClick = onViewOnMapClick,
                            onResponsesClick = onResponsesClick,
                        )

                        CommunityCard(
                            uiState = uiState,
                            onToggleRelevantClick = onToggleRelevantClick,
                        )

                        LocalValidationCard(
                            uiState = uiState,
                            onActivateLocationClick = onActivateLocationClick,
                            onValidateClick = onValidateClick,
                            onInvalidateClick = onInvalidateClick,
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(
    incidentId: Int?,
    responsesCount: Int,
    hasResponses: Boolean,
    onBackClick: () -> Unit,
    onResponsesClick: () -> Unit,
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onBackClick),
                shape = RoundedCornerShape(50),
                color = cor_primaria,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Detalhe",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (incidentId != null) {
                    Text(
                        text = "Ocorrência #$incidentId",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (hasResponses) {
                Surface(
                    modifier = Modifier.clickable(onClick = onResponsesClick),
                    shape = RoundedCornerShape(50),
                    color = cor_light_green,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = cor_primaria,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Respostas ($responsesCount)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = cor_primaria,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoGallery(
    photoRefs: List<String>,
    photoSource: PhotoSource,
    onPhotoClick: (Int) -> Unit,
) {
    if (photoRefs.size == 1) {
        Card(
            onClick = { onPhotoClick(0) },
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            RemoteImageComponent(
                ref = photoRefs.first(),
                api = photoSource,
                contentDescription = "Foto da ocorrência",
                contentScale = ContentScale.Crop,
                fallbackDrawable = Res.drawable.photo_default_fallback,
            ).Render(Modifier.fillMaxSize())
        }
    } else {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(photoRefs) { index, photoRef ->
                Card(
                    onClick = { onPhotoClick(index) },
                    modifier = Modifier.size(width = 300.dp, height = 220.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        RemoteImageComponent(
                            ref = photoRef,
                            api = photoSource,
                            contentDescription = "Foto ${index + 1} da ocorrência",
                            contentScale = ContentScale.Crop,
                            fallbackDrawable = Res.drawable.photo_default_fallback,
                        ).Render(Modifier.fillMaxSize())

                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.62f),
                        ) {
                            Text(
                                text = "${index + 1}/${photoRefs.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoPreviewDialog(
    photoRefs: List<String>,
    initialIndex: Int,
    photoSource: PhotoSource,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialIndex) { photoRefs.size }
    val coroutineScope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (photoRefs.size > 1) {
                            "Foto ${pagerState.currentPage + 1} de ${photoRefs.size}"
                        } else {
                            "Foto da ocorrência"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cor_preto,
                    )

                    Surface(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDismiss),
                        shape = RoundedCornerShape(50),
                        color = cor_fundo_feed,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar imagem",
                                tint = cor_preto,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF4F5F2)),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        RemoteImageComponent(
                            ref = photoRefs[page],
                            api = photoSource,
                            contentDescription = "Foto ${page + 1} da ocorrência",
                            contentScale = ContentScale.Fit,
                            fallbackDrawable = Res.drawable.photo_default_fallback,
                        ).Render(Modifier.fillMaxSize())
                    }

                    if (photoRefs.size > 1) {
                        if (pagerState.currentPage > 0) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    },
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.55f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Foto anterior",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        if (pagerState.currentPage < photoRefs.lastIndex) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 8.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    },
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.55f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Foto seguinte",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(uiState: IncidentDetailState) {
    val badgeState = uiState.state ?: uiState.stateLabel.takeIf { it.isNotBlank() }?.let {
        IncidentStateUi.DEFAULT.copy(dbCode = it, label = it)
    }
    val categoryPills = uiState.categories.ifEmpty {
        listOf(uiState.categoryName).filter { it.isNotBlank() }
    }

    DetailSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (badgeState != null) {
                StateBadge(state = badgeState)
            }
            Spacer(modifier = Modifier.weight(1f))

            if (uiState.reportedAtText.isNotBlank()) {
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
                        text = uiState.reportedAtText,
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }
            }
        }

        if (uiState.title.isNotBlank()) {
            Text(
                text = uiState.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp,
                color = cor_preto,
            )
        }

        if (categoryPills.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categoryPills.forEach { category ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = cor_fundo_feed,
                    ) {
                        Text(
                            text = category,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = cor_preto,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        if (uiState.description.isNotBlank()) {
            HorizontalDivider(color = cor_fundo_feed)
            Text(
                text = uiState.description,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = cor_preto,
            )
        }
    }
}

@Composable
private fun LocationAndInfoCard(
    uiState: IncidentDetailState,
    onViewOnMapClick: (incidentId: Int, lat: Double, lon: Double) -> Unit,
    onResponsesClick: () -> Unit,
) {
    val mapId = uiState.incidentId
    val mapLat = uiState.incidentLat
    val mapLon = uiState.incidentLon
    val canOpenMap = mapId != null && mapLat != null && mapLon != null

    DetailSectionCard {
        SectionLabel("INFORMAÇÕES")

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoIconBox(
                icon = Icons.Rounded.Place,
                containerColor = cor_light_green,
                iconTint = cor_primaria,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = uiState.location.ifBlank { "Localização não indicada" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cor_preto,
                )
                uiState.distanceBadgeText?.let { badge ->
                    Text(
                        text = "A $badge de ti",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_primaria,
                    )
                }
            }
            if (canOpenMap) {
                Surface(
                    modifier = Modifier.clickable { onViewOnMapClick(mapId, mapLat, mapLon) },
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

        InfoRow(
            icon = Icons.Rounded.Person,
            iconContainerColor = cor_fundo_feed,
            iconTint = cor_texto_secundario,
            label = "Reportada por",
            value = uiState.reportedBy.ifBlank { "Cidadão" },
        )

        HorizontalDivider(color = cor_fundo_feed)

        if (uiState.assignedTechnicians.isNotEmpty()) {
            InfoRow(
                icon = Icons.Rounded.Engineering,
                iconContainerColor = SoftPurpleBg,
                iconTint = cor_tecnico_atribuido,
                label = "Equipa atribuída",
                value = uiState.assignedTechnicians.joinToString(", "),
            )
        } else {
            InfoRow(
                icon = Icons.Rounded.AccountBalance,
                iconContainerColor = cor_fundo_feed,
                iconTint = cor_texto_secundario,
                label = "Encaminhada para",
                value = uiState.forwardedTo,
            )
        }

        if (uiState.hasResponses) {
            HorizontalDivider(color = cor_fundo_feed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onResponsesClick)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoIconBox(
                    icon = Icons.Rounded.Forum,
                    containerColor = SoftBlueBg,
                    iconTint = cor_em_analise,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "Respostas oficiais",
                        fontSize = 11.sp,
                        color = cor_texto_secundario,
                    )
                    Text(
                        text = if (uiState.responsesCount == 1) {
                            "1 resposta"
                        } else {
                            "${uiState.responsesCount} respostas"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cor_em_analise,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = cor_texto_secundario,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CommunityCard(
    uiState: IncidentDetailState,
    onToggleRelevantClick: () -> Unit,
) {
    val totalVotes = uiState.validationsCount + uiState.invalidationsCount

    DetailSectionCard {
        SectionLabel("COMUNIDADE")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTile(
                value = uiState.validationsCount.toString(),
                label = "Validações",
                containerColor = cor_light_green.copy(alpha = 0.45f),
                valueColor = cor_primaria,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                value = uiState.invalidationsCount.toString(),
                label = "Invalidações",
                containerColor = SoftRedBg.copy(alpha = 0.6f),
                valueColor = cor_light_red,
                modifier = Modifier.weight(1f),
            )
            uiState.radiusText?.let { radius ->
                MetricTile(
                    value = radius,
                    label = "Raio",
                    containerColor = SoftBlueBg.copy(alpha = 0.55f),
                    valueColor = cor_secondaria,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (totalVotes > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
            ) {
                if (uiState.validationsCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(uiState.validationsCount.toFloat())
                            .fillMaxHeight()
                            .background(cor_primaria),
                    )
                }
                if (uiState.invalidationsCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(uiState.invalidationsCount.toFloat())
                            .fillMaxHeight()
                            .background(cor_light_red),
                    )
                }
            }
        }

        if (uiState.isCitizenSession) {
            val highlightRelevance = uiState.userInteracted
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = uiState.canInteract, onClick = onToggleRelevantClick),
                shape = RoundedCornerShape(50),
                color = if (highlightRelevance) RelevanceActiveBg else Color.White,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (highlightRelevance) AmberAccent else NeutralBorder,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (uiState.isUpdatingRelevance) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AmberAccent,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = null,
                            tint = if (highlightRelevance || uiState.canInteract) {
                                AmberAccent
                            } else {
                                cor_texto_secundario
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Muito relevante (${uiState.votesCount})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            highlightRelevance -> AmberText
                            uiState.canInteract -> cor_preto
                            else -> cor_texto_secundario
                        },
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ThumbUp,
                    contentDescription = null,
                    tint = cor_texto_secundario,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Muito relevante (${uiState.votesCount})",
                    fontSize = 14.sp,
                    color = cor_texto_secundario,
                )
            }
        }
    }
}

@Composable
private fun LocalValidationCard(
    uiState: IncidentDetailState,
    onActivateLocationClick: () -> Unit,
    onValidateClick: () -> Unit,
    onInvalidateClick: () -> Unit,
) {
    DetailSectionCard {
        SectionLabel("CONFIRMAR NO LOCAL")

        if (uiState.distanceText.isNotBlank()) {
            ProximityNoticeStrip(
                status = uiState.proximityStatus,
                text = uiState.distanceText,
                onActivateLocationClick = onActivateLocationClick,
            )
        }

        uiState.actionMessage?.let {
            MessageBanner(type = MessageType.SUCCESS, text = it)
        }

        uiState.actionErrorMessage?.let {
            MessageBanner(type = MessageType.ERROR, text = it)
        }

        if (uiState.isCitizenSession) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val isInvalidating = uiState.submittingVoteAction == VoteAction.INVALIDATE
                val isValidating = uiState.submittingVoteAction == VoteAction.VALIDATE

                OutlinedButton(
                    onClick = onInvalidateClick,
                    enabled = uiState.canVote,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (uiState.canVote || uiState.userInvalidated) {
                            cor_light_red
                        } else {
                            cor_borda_input.copy(alpha = 0.45f)
                        },
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (uiState.userInvalidated) SoftRedBg else Color.Transparent,
                        contentColor = cor_light_red,
                        disabledContainerColor = if (uiState.userInvalidated) SoftRedBg else Color.Transparent,
                        disabledContentColor = if (uiState.userInvalidated) cor_light_red else cor_texto_secundario,
                    ),
                ) {
                    if (isInvalidating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = cor_light_red,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.userInvalidated) "Invalidada" else "Invalidar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                    }
                }

                Button(
                    onClick = onValidateClick,
                    enabled = uiState.canVote,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cor_primaria,
                        contentColor = Color.White,
                        disabledContainerColor = if (uiState.userValidated) cor_light_green else cor_fundo_feed,
                        disabledContentColor = if (uiState.userValidated) cor_primaria else cor_texto_secundario,
                    ),
                ) {
                    if (isValidating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Done,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.userValidated) "Validada" else "Validar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProximityNoticeStrip(
    status: ProximityStatus,
    text: String,
    onActivateLocationClick: () -> Unit,
) {
    val containerColor: Color
    val iconTint: Color
    val textColor: Color
    val icon: ImageVector

    when (status) {
        ProximityStatus.WITHIN_RADIUS -> {
            containerColor = cor_light_green
            iconTint = cor_primaria
            textColor = cor_primaria
            icon = Icons.Rounded.MyLocation
        }
        ProximityStatus.ALREADY_VALIDATED -> {
            containerColor = cor_light_green
            iconTint = cor_primaria
            textColor = cor_primaria
            icon = Icons.Rounded.CheckCircle
        }
        ProximityStatus.OUTSIDE_RADIUS -> {
            containerColor = SoftAmberBg
            iconTint = AmberText
            textColor = AmberText
            icon = Icons.Rounded.LocationOff
        }
        ProximityStatus.ALREADY_INVALIDATED -> {
            containerColor = SoftRedBg
            iconTint = cor_light_red
            textColor = cor_light_red
            icon = Icons.Rounded.Cancel
        }
        ProximityStatus.LOCATION_REQUIRED -> {
            containerColor = cor_fundo_feed
            iconTint = cor_primaria
            textColor = cor_preto
            icon = Icons.Rounded.MyLocation
        }
        ProximityStatus.OWN_INCIDENT,
        ProximityStatus.SIGN_IN_REQUIRED,
        ProximityStatus.STATE_CLOSED,
        ProximityStatus.DISTANCE_KNOWN,
        -> {
            containerColor = cor_fundo_feed
            iconTint = cor_texto_secundario
            textColor = cor_texto_secundario
            icon = Icons.Rounded.Info
        }
    }

    val isLocationAction = status == ProximityStatus.LOCATION_REQUIRED

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (isLocationAction) {
                    Modifier.clickable(onClick = onActivateLocationClick)
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            if (isLocationAction) {
                Text(
                    text = "Ativar",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_primaria,
                )
            }
        }
    }
}

@Composable
private fun DetailSectionCard(
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = cor_texto_secundario,
    )
}

@Composable
private fun InfoIconBox(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
) {
    Surface(
        modifier = Modifier.size(36.dp),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfoIconBox(
            icon = icon,
            containerColor = iconContainerColor,
            iconTint = iconTint,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = cor_texto_secundario,
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = cor_preto,
            )
        }
    }
}

@Composable
private fun MetricTile(
    value: String,
    label: String,
    containerColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = cor_texto_secundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private object EmptyPreviewPhotoSource : PhotoSource {
    override suspend fun getPhoto(ref: String): AppResult<ByteArray> =
        AppResult.Rejected("Preview", 404)
}

@Preview(showBackground = true)
@Composable
private fun IncidentDetailWithinRadiusPreview() {
    IncidentDetailContent(
        uiState = IncidentDetailState(
            incidentId = 42,
            hasLoaded = true,
            title = "Buraco fundo junto à passadeira da ESTGA",
            categoryName = "🕳️ Buraco na via pública",
            categories = listOf("🕳️ Buraco na via pública", "🚦 Segurança rodoviária"),
            stateLabel = "REPORTADA",
            state = IncidentStateUi(
                id = 1,
                dbCode = "REPORTADA",
                label = "REPORTADA",
                textColor = cor_reportada,
                backgroundColor = SoftAmberBg,
            ),
            description = "O pavimento cedeu junto à passadeira principal e acumula água sempre que chove.",
            location = "Águeda e Borralha, Águeda, Aveiro",
            reportedAtText = "há 2 h",
            reportedBy = "Maria Silva",
            validationsCount = 6,
            invalidationsCount = 1,
            minRadiusMeters = 1000,
            radiusText = "1,0 km",
            incidentLat = 40.5744,
            incidentLon = -8.4437,
            distanceMeters = 320.0,
            distanceBadgeText = "320 m",
            proximityStatus = ProximityStatus.WITHIN_RADIUS,
            votesCount = 12,
            responsesCount = 2,
            distanceText = "Estás a 320 m — podes confirmar ou invalidar esta ocorrência.",
            isCitizenSession = true,
            canVoteState = true,
            photoRefs = emptyList(),
        ),
        photoSource = EmptyPreviewPhotoSource,
    )
}

@Preview(showBackground = true)
@Composable
private fun IncidentDetailValidatedWithTechniciansPreview() {
    IncidentDetailContent(
        uiState = IncidentDetailState(
            incidentId = 18,
            hasLoaded = true,
            title = "Candeeiro de iluminação pública apagado",
            categoryName = "💡 Iluminação pública",
            categories = listOf("💡 Iluminação pública"),
            stateLabel = "TÉCNICO ATRIBUÍDO",
            state = IncidentStateUi(
                id = 2,
                dbCode = "TÉCNICO ATRIBUÍDO",
                label = "TÉCNICO ATRIBUÍDO",
                textColor = cor_tecnico_atribuido,
                backgroundColor = SoftPurpleBg,
            ),
            description = "Dois postes seguidos estão sem luz desde ontem ao final da tarde.",
            location = "Glória e Vera Cruz, Aveiro",
            reportedAtText = "há 1 dia",
            reportedBy = "João Santos",
            assignedTechnicians = listOf("Carlos Ferreira", "Ana Costa"),
            validationsCount = 9,
            invalidationsCount = 0,
            minRadiusMeters = 500,
            radiusText = "500 m",
            incidentLat = 40.6405,
            incidentLon = -8.6538,
            distanceMeters = 120.0,
            distanceBadgeText = "120 m",
            proximityStatus = ProximityStatus.ALREADY_VALIDATED,
            votesCount = 19,
            responsesCount = 1,
            distanceText = "Já validaste esta ocorrência.",
            isCitizenSession = true,
            canVoteState = false,
            userValidated = true,
            userInteracted = true,
            photoRefs = emptyList(),
        ),
        photoSource = EmptyPreviewPhotoSource,
    )
}

@Preview(showBackground = true)
@Composable
private fun IncidentDetailLoadingPreview() {
    IncidentDetailContent(
        uiState = IncidentDetailState(
            incidentId = 42,
            hasLoaded = false,
            isLoading = true,
        ),
        photoSource = EmptyPreviewPhotoSource,
    )
}
