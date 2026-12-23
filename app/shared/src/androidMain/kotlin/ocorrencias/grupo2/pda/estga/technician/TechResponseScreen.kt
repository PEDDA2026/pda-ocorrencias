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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.photos.PhotoPickerSection
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria

@Composable
fun TechResponseScreen(
    viewModel: TechResponseViewModel,
    techName: String,
    onBackClick: () -> Unit = {},
    onSubmitted: (savedForLater: Boolean) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.submitted) {
        if (uiState.submitted) onSubmitted(uiState.savedForLater)
    }
    val scrollState = rememberScrollState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                TechResponseTopBar(onBackClick = onBackClick)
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
                // Nome do Técnico
                Text(
                    text = techName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cor_preto,
                )

                uiState.errorMessage?.let {
                    MessageBanner(type = MessageType.ERROR, text = it)
                }

                // Texto da Resposta
                OutlinedTextField(
                    value = uiState.responseText,
                    onValueChange = viewModel::onResponseTextChanged,
                    label = { Text("Resposta") },
                    minLines = 5,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = cor_primaria,
                        unfocusedBorderColor = cor_borda_input,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Secção de Fotos
                PhotoPickerSection(
                    photos = uiState.photos,
                    onPhotoAdded = viewModel::addPhoto,
                    onPhotosAdded = viewModel::addPhotos,
                    onRemovePhoto = viewModel::removePhotoAt,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Botões inferiores: Cancelar e Submeter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OutlinedButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, cor_borda_input),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancelar", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Button(
                        onClick = viewModel::submit,
                        enabled = uiState.responseText.isNotBlank() && !uiState.isSubmitting && !uiState.submitted,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                    ) {
                        Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Submeter", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TechResponseTopBar(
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
