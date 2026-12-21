package ocorrencias.grupo2.pda.estga.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.RemoteImage
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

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

    val scrollState = rememberScrollState()
    val photoScrollState = rememberScrollState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                DetailTopBar(onBackClick = onBackClick)
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }

                // Badge estado e Botão Respostas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (uiState.stateLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFFFECB3),
                        ) {
                            Text(
                                text = uiState.stateLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF8F6B00),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (uiState.hasResponses) {
                        OutlinedButton(
                            onClick = onResponsesClick,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, cor_primaria),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = cor_primaria),
                        ) {
                            Text("Respostas (${uiState.responsesCount})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                uiState.incidentId?.let {
                    Text(
                        text = "Ocorrência #$it",
                        fontSize = 12.sp,
                        color = cor_texto_secundario,
                    )
                }

                // Título
                Text(
                    text = uiState.title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = cor_preto,
                )

                // Categoria e Ver no mapa
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.categoryName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_preto,
                        modifier = Modifier.weight(1f),
                    )
                    val mapId = uiState.incidentId
                    val mapLat = uiState.incidentLat
                    val mapLon = uiState.incidentLon
                    Text(
                        text = "Ver no mapa >",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = cor_primaria,
                        modifier = Modifier.clickable(enabled = mapId != null && mapLat != null && mapLon != null) {
                            if (mapId != null && mapLat != null && mapLon != null) {
                                onViewOnMapClick(mapId, mapLat, mapLon)
                            }
                        },
                    )
                }

                // Carrossel horizontal de fotos
                if (uiState.photoRefs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(photoScrollState)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        uiState.photoRefs.forEach { photoRef ->
                            RemoteImage(
                                ref = photoRef,
                                api = photosApi,
                                contentDescription = "Foto da ocorrência",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(280.dp, 220.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                        }
                    }
                }

                // Descrição
                Text(
                    text = uiState.description,
                    fontSize = 15.sp,
                    color = cor_preto,
                    lineHeight = 22.sp,
                )

                // Local
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Local",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_texto_secundario,
                    )
                    Text(
                        text = uiState.location,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cor_preto,
                    )
                }

                // Reportada por
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Reportada por",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_texto_secundario,
                    )
                    Text(
                        text = uiState.reportedBy,
                        fontSize = 14.sp,
                        color = cor_preto,
                    )
                }

                // Encaminhada para
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Encaminhada para",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_texto_secundario,
                    )
                    Text(
                        text = uiState.forwardedTo,
                        fontSize = 14.sp,
                        color = cor_preto,
                    )
                }

                // Validações e Muito relevante
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Validações",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_texto_secundario,
                    )
                    Text(
                        text = uiState.validationText,
                        fontSize = 14.sp,
                        color = cor_preto,
                    )

                    if (uiState.isCitizenSession) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (uiState.userInteracted) Color(0xFFFFF3E0) else Color.White,
                            border = BorderStroke(
                                1.dp,
                                if (uiState.userInteracted) Color(0xFFF57C00) else cor_borda_input,
                            ),
                            modifier = Modifier.clickable(enabled = uiState.canInteract) {
                                viewModel.toggleRelevant()
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.ThumbUp,
                                    contentDescription = null,
                                    tint = if (uiState.canInteract || uiState.userInteracted) {
                                        Color(0xFFF57C00)
                                    } else {
                                        cor_texto_secundario
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Muito relevante (${uiState.votesCount})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (uiState.canInteract || uiState.userInteracted) {
                                        cor_preto
                                    } else {
                                        cor_texto_secundario
                                    },
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ThumbUp,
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

                Spacer(modifier = Modifier.height(4.dp))

                // Texto de distância / elegibilidade
                if (uiState.distanceText.isNotBlank()) {
                    Text(
                        text = uiState.distanceText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_preto,
                    )
                }

                uiState.actionMessage?.let {
                    MessageBanner(type = MessageType.SUCCESS, text = it)
                }

                uiState.actionErrorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }

                if (uiState.isCitizenSession) {
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        OutlinedButton(
                            onClick = { triggerWithLocation(viewModel::invalidateIncident) },
                            enabled = uiState.canVote,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.canVote) Color(0xFFD32F2F) else cor_borda_input,
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        ) {
                            if (uiState.isSubmittingVote) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFFD32F2F),
                                )
                            } else {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.userInvalidated) "Invalidada" else "Invalidar",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                            }
                        }

                        Button(
                            onClick = { triggerWithLocation(viewModel::validateIncident) },
                            enabled = uiState.canVote,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                        ) {
                            if (uiState.isSubmittingVote) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.userValidated) "Validada" else "Validar",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DetailTopBar(
    onBackClick: () -> Unit,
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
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
        }
    }
}
