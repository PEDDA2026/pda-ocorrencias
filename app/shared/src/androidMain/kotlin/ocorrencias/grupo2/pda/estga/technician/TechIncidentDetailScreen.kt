package ocorrencias.grupo2.pda.estga.technician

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
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.PhotosApi
import ocorrencias.grupo2.pda.estga.components.RemoteImage
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun TechIncidentDetailScreen(
    incidentId: Int? = null,
    photosApi: PhotosApi = PhotosApi(),
    onBackClick: () -> Unit = {},
    onReplyClick: () -> Unit = {},
    onViewOnMapClick: () -> Unit = {},
) {
    val scrollState = rememberScrollState()
    val photoScrollState = rememberScrollState()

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
                // Badge TÉCNICO ATRIBUÍDO com ícone de edição (lápis)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFEDE7F6),
                    ) {
                        Text(
                            text = "TÉCNICO ATRIBUÍDO",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF512DA8),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { /* Editar estado */ },
                        shape = RoundedCornerShape(50),
                        color = Color.White,
                        border = BorderStroke(1.dp, cor_borda_input),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar estado", modifier = Modifier.size(16.dp), tint = cor_preto)
                        }
                    }
                }

                incidentId?.let { Text("Ocorrência #$it · Dados de exemplo") }
                // Título
                Text(
                    text = "Buraco na via pública perto do centro",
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
                        text = "🕳️ Buraco na via pública",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = cor_preto,
                    )
                    Text(
                        text = "Ver no mapa >",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = cor_primaria,
                        modifier = Modifier.clickable(onClick = onViewOnMapClick),
                    )
                }

                // Imagem
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(photoScrollState)
                        .padding(vertical = 4.dp),
                ) {
                    RemoteImage(
                        ref = PhotosApi.DEFAULT_REF,
                        api = photosApi,
                        contentDescription = "Foto da ocorrência",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(280.dp, 220.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }

                // Descrição
                Text(
                    text = "Buraco na via pública, com profundidade de mais ou menos 7 cm.",
                    fontSize = 15.sp,
                    color = cor_preto,
                    lineHeight = 22.sp,
                )

                // Local
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = "Local", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cor_texto_secundario)
                    Text(text = "Glória e Vera Cruz, Aveiro, Aveiro", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cor_preto)
                }

                // Reportada por
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = "Reportada por", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cor_texto_secundario)
                    Text(text = "Rui Cidadão · há 1 dias", fontSize = 14.sp, color = cor_preto)
                }

                // Encaminhada para
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = "Encaminhada para", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cor_texto_secundario)
                    Text(text = "Câmara Municipal de Ílhavo, Proteção Civil — Distrito de Aveiro", fontSize = 14.sp, color = cor_preto)
                }

                // Validações
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Validações", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cor_texto_secundario)
                    Text(text = "0 (valida com 2; raio 10,0 km)", fontSize = 14.sp, color = cor_preto)

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White,
                        border = BorderStroke(1.dp, cor_borda_input),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.ThumbUp, contentDescription = null, tint = Color(0xFFF57C00), modifier = Modifier.size(16.dp))
                            Text(text = "Muito relevante (3)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = cor_preto)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Estás a 3,3 km — podes confirmar que isto ainda existe.",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = cor_preto,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Botão de Responder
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

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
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
