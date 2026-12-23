package ocorrencias.grupo2.pda.estga.technician

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.IncidentDetailDto
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.common.relativeTime
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.PhotoCarousel
import ocorrencias.grupo2.pda.estga.components.ResponseItem
import ocorrencias.grupo2.pda.estga.components.ResponsesBlock
import ocorrencias.grupo2.pda.estga.components.StateBadge
import ocorrencias.grupo2.pda.estga.incidents.IncidentStateUi
import ocorrencias.grupo2.pda.estga.presentation.incidents.TechnicianIncidentState
import ocorrencias.grupo2.pda.estga.presentation.incidents.TechnicianIncidentViewModel
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant

@Composable
fun TechIncidentDetailScreen(
    viewModel: TechnicianIncidentViewModel,
    photosApi: PhotosApi = PhotosApi(),
    onBackClick: () -> Unit = {},
    onReplyClick: () -> Unit = {},
    onViewOnMapClick: (incidentId: Int, lat: Double, lon: Double) -> Unit = { _, _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                TechDetailTopBar(onBackClick = onBackClick)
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

                val incident = uiState.incident
                if (incident != null) {
                    IncidentContent(
                        incident = incident,
                        uiState = uiState,
                        photosApi = photosApi,
                        onChangeState = viewModel::changeState,
                        onReplyClick = onReplyClick,
                        onViewOnMapClick = onViewOnMapClick,
                    )
                } else if (uiState.isLoading) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = cor_primaria)
                    }
                } else if (uiState.errorMessage != null) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Button(onClick = viewModel::reload) {
                            Text("Tentar novamente")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncidentContent(
    incident: IncidentDetailDto,
    uiState: TechnicianIncidentState,
    photosApi: PhotosApi,
    onChangeState: (String) -> Unit,
    onReplyClick: () -> Unit,
    onViewOnMapClick: (Int, Double, Double) -> Unit,
) {
    var isStateMenuOpen by remember { mutableStateOf(false) }
    val nowMillis = Clock.System.now().toEpochMilliseconds()

    // Estado, com o lápis quando há transições permitidas
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StateBadge(IncidentStateUi.fromDto(incident.state))

        if (uiState.transitions.isNotEmpty()) {
            Box {
                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(enabled = !uiState.isChangingState) { isStateMenuOpen = true },
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    border = BorderStroke(1.dp, cor_borda_input),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar estado", modifier = Modifier.size(16.dp), tint = cor_preto)
                    }
                }
                DropdownMenu(expanded = isStateMenuOpen, onDismissRequest = { isStateMenuOpen = false }) {
                    uiState.transitions.forEach { transition ->
                        DropdownMenuItem(
                            text = { Text("Passar a ${transition.to}") },
                            enabled = !uiState.isChangingState,
                            onClick = {
                                isStateMenuOpen = false
                                onChangeState(transition.to)
                            },
                        )
                    }
                }
            }
        }
    }

    uiState.actionErrorMessage?.let {
        MessageBanner(type = MessageType.ERROR, text = it)
    }

    Text(
        text = incident.title,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = cor_preto,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = incident.categories.joinToString(" · ") { it.category },
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = cor_preto,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "Ver no mapa >",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = cor_primaria,
            // y é a latitude e x a longitude
            modifier = Modifier.clickable { onViewOnMapClick(incident.id, incident.y, incident.x) },
        )
    }

    PhotoCarousel(incident.photos, photosApi)

    Text(
        text = incident.description,
        fontSize = 15.sp,
        color = cor_preto,
        lineHeight = 22.sp,
    )

    val location = listOfNotNull(
        incident.freguesia?.name,
        incident.freguesia?.concelhoName,
        incident.freguesia?.distritoName,
    ).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Localização não indicada" }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionLabel("Local")
        Text(text = location, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cor_preto)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionLabel("Reportada por")
        val reportedAt = Instant.parse(incident.dateIso8601).toEpochMilliseconds()
        Text(
            text = "${incident.reporterName} · ${relativeTime(reportedAt, nowMillis)}",
            fontSize = 14.sp,
            color = cor_preto,
        )
    }

    // Validações e relevância só de leitura: o técnico não valida
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("Validações")
        Text(text = validationSummary(incident), fontSize = 14.sp, color = cor_preto)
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
                text = "Muito relevante (${incident.interactionsCount})",
                fontSize = 14.sp,
                color = cor_texto_secundario,
            )
        }
    }

    ResponsesBlock(
        responses = incident.responses.map {
            ResponseItem(
                id = it.id,
                authorName = it.userName,
                authorRole = it.userRole,
                description = it.description,
                createdAtMillis = Instant.parse(it.dateIso8601).toEpochMilliseconds(),
                photoRefs = it.photos,
            )
        },
        nowMillis = nowMillis,
        api = photosApi,
    )

    uiState.actionMessage?.let {
        MessageBanner(type = MessageType.SUCCESS, text = it)
    }

    if (uiState.isResponsePending) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFEF3C7),
        ) {
            Text(
                text = "Sem ligação: a resposta ficou guardada e será enviada quando houver rede.",
                color = Color(0xFF92400E),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }

    if (uiState.canRespond) {
        Button(
            onClick = onReplyClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
        ) {
            Icon(Icons.Rounded.Reply, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Responder", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
        }
    }

    Spacer(modifier = Modifier.height(24.dp))
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cor_texto_secundario)
}

private fun validationSummary(incident: IncidentDetailDto): String {
    val base = "${incident.validationsCount} validação(ões) · ${incident.invalidationsCount} invalidação(ões)"
    val radius = incident.categories.map { it.radiusMeters }.filter { it > 0 }.minOrNull() ?: return base
    val label = if (radius < 1000) {
        "$radius m"
    } else {
        String.format(Locale.forLanguageTag("pt-PT"), "%.1f km", radius / 1000.0)
    }
    return "$base · raio $label"
}

@Composable
private fun TechDetailTopBar(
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
