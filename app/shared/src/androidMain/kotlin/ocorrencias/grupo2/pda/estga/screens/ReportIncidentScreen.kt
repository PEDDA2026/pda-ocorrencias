package ocorrencias.grupo2.pda.estga.screens

import android.widget.Toast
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.components.CategorySelector
import ocorrencias.grupo2.pda.estga.components.MessageBanner
import ocorrencias.grupo2.pda.estga.components.MessageType
import ocorrencias.grupo2.pda.estga.components.rememberSingleActionLocationRequester
import ocorrencias.grupo2.pda.estga.photos.PhotoPickerSection
import ocorrencias.grupo2.pda.estga.rules.IncidentValidationError
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_fundo_feed
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

@Composable
fun ReportIncidentScreen(
    viewModel: ReportIncidentViewModel,
    onBackClick: () -> Unit = {},
    onReportSubmitted: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val locationRequester = rememberSingleActionLocationRequester(
        onActionGranted = viewModel::reportIncident,
        onDeniedMessage = viewModel::showError,
    )
    LaunchedEffect(uiState.submitted) {
        if (!uiState.submitted) return@LaunchedEffect
        if (uiState.savedForLater) {
            Toast.makeText(
                context.applicationContext,
                "Sem ligação: a ocorrência ficou pendente e será enviada quando houver rede.",
                Toast.LENGTH_LONG,
            ).show()
        }
        onReportSubmitted()
    }
    val scrollState = rememberScrollState()

    AppTheme {
        Scaffold(
            containerColor = cor_fundo_feed,
            topBar = {
                ReportTopBar(
                    title = if (uiState.isEditing) "Editar ocorrência" else "Reportar ocorrência",
                    onBackClick = onBackClick,
                )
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
                if (!uiState.isReady) {
                    val loadError = uiState.loadErrorMessage
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (loadError == null) {
                            CircularProgressIndicator(color = cor_primaria)
                        } else {
                            MessageBanner(type = MessageType.ERROR, text = loadError)
                            Button(
                                onClick = viewModel::loadIncident,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                            ) {
                                Text("Tentar novamente", fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                    }
                    return@Column
                }

                // Título
                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = { viewModel.onTitleChanged(it) },
                    placeholder = { Text("Título", color = cor_texto_secundario) },
                    singleLine = true,
                    isError = uiState.showsTitleError,
                    supportingText = if (uiState.showsTitleError) {
                        { Text(IncidentValidationError.INVALID_TITLE.message) }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = cor_primaria,
                        unfocusedBorderColor = cor_borda_input,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Categorias
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Categorias (escolhe pelo menos uma)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = cor_preto,
                    )
                    CategorySelector(
                        categories = uiState.categories,
                        selectedIds = uiState.selectedCategoryIds,
                        onToggle = { viewModel.onCategoryToggled(it) },
                        emptyText = if (uiState.isLoading) "A carregar categorias..." else "Nenhuma categoria disponível.",
                    )
                    if (uiState.categories.isEmpty() && !uiState.isLoading) {
                        TextButton(onClick = viewModel::loadCategories) {
                            Text("Tentar novamente", color = cor_primaria)
                        }
                    }
                }

                // Descrição
                OutlinedTextField(
                    value = uiState.description,
                    onValueChange = { viewModel.onDescriptionChanged(it) },
                    placeholder = { Text("Descrição", color = cor_texto_secundario) },
                    minLines = 4,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = cor_primaria,
                        unfocusedBorderColor = cor_borda_input,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Secção de Fotos (as fotos não se editam)
                if (!uiState.isEditing) {
                    PhotoPickerSection(
                        photos = uiState.photos,
                        onPhotoAdded = viewModel::addPhoto,
                        onPhotosAdded = viewModel::addPhotos,
                        onRemovePhoto = viewModel::removePhotoAt,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                uiState.errorMessage?.let { MessageBanner(type = MessageType.ERROR, text = it) }

                Spacer(modifier = Modifier.height(10.dp))

                // Botões inferiores: Cancelar e Reportar (ou Guardar)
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
                        onClick = {
                            if (uiState.isEditing) {
                                viewModel.saveChanges()
                            } else {
                                locationRequester.run(
                                    action = Unit,
                                    requirePrecise = true,
                                    rationaleMessage = "É preciso localização precisa para reportar uma ocorrência.",
                                )
                            }
                        },
                        enabled = uiState.canSubmit,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = cor_primaria),
                    ) {
                        Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isEditing) "Guardar" else "Reportar", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ReportTopBar(
    title: String,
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

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = cor_preto,
            )
        }
    }
}
