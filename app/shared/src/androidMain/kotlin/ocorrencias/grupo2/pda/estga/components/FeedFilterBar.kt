package ocorrencias.grupo2.pda.estga.components

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.launch
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker
import ocorrencias.grupo2.pda.estga.presentation.incidents.FeedState
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

private val AVAILABLE_RADII_KM = listOf(1, 5, 10, 25, 50)

internal sealed interface PendingLocationAction {
    data object ToggleNearMe : PendingLocationAction
    data class SelectRadius(val meters: Int) : PendingLocationAction
    data object CenterMap : PendingLocationAction
}

internal class LocationPermissionGate(
    private val hasPermission: () -> Boolean,
    private val requestFor: (PendingLocationAction) -> Unit,
    private val execute: (PendingLocationAction) -> Unit,
) {
    fun run(action: PendingLocationAction) {
        if (hasPermission()) {
            execute(action)
        } else {
            requestFor(action)
        }
    }
}

@Composable
internal fun rememberLocationPermissionGate(
    snackbarHostState: SnackbarHostState,
    onActionGranted: (PendingLocationAction) -> Unit,
): LocationPermissionGate {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val tracker = remember(context) { LocationTracker(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val latestOnActionGranted by rememberUpdatedState(onActionGranted)
    var pendingAction by remember { mutableStateOf<PendingLocationAction?>(null) }
    var showRationale by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    fun shouldShowRationale(): Boolean = activity?.let {
        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_COARSE_LOCATION)
    } == true

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val action = pendingAction
        pendingAction = null
        when {
            tracker.hasPermission() -> {
                if (action != null) latestOnActionGranted(action)
            }
            shouldShowRationale() -> scope.launch {
                val message = if (action is PendingLocationAction.CenterMap) {
                    "Sem permissão, o mapa não consegue centrar-se na tua posição."
                } else {
                    "Sem permissão de localização, não é possível filtrar por proximidade."
                }
                snackbarHostState.showSnackbar(message)
            }
            else -> showSettings = true
        }
    }

    fun launchRequest() {
        launcher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    if (showRationale) {
        val rationaleMessage = if (pendingAction is PendingLocationAction.CenterMap) {
            "Permite a localização para centrar o mapa na tua posição."
        } else {
            "Permite a localização para ordenar e filtrar ocorrências perto de ti."
        }
        AlertDialog(
            onDismissRequest = {
                showRationale = false
                pendingAction = null
            },
            text = { Text(rationaleMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRationale = false
                        launchRequest()
                    },
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRationale = false
                        pendingAction = null
                    },
                ) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            text = { Text("Podes permitir a localização nas definições da aplicação.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSettings = false
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    },
                ) {
                    Text("Abrir definições")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    return remember(tracker, activity) {
        LocationPermissionGate(
            hasPermission = tracker::hasPermission,
            requestFor = { action ->
                pendingAction = action
                if (shouldShowRationale()) {
                    showRationale = true
                } else {
                    launchRequest()
                }
            },
            execute = { action -> latestOnActionGranted(action) },
        )
    }
}

@Composable
fun FeedSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = "Pesquisar Ocorrência",
                color = cor_texto_secundario,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = cor_primaria,
            unfocusedBorderColor = cor_borda_input,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FeedFilterBar(
    state: FeedState,
    onToggleNearMe: () -> Unit,
    onSelectCategory: (Int?) -> Unit,
    onSelectRadiusMeters: (Int?) -> Unit,
    onToggleIncludeClosed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var categoryExpanded by rememberSaveable { mutableStateOf(false) }
    var radiusExpanded by rememberSaveable { mutableStateOf(false) }

    val selectedCategory = state.categories.firstOrNull { it.id == state.filter.categoryId }
    val categoryLabel = selectedCategory?.name?.ifBlank { "Categorias" } ?: "Categorias"
    val radiusMeters = state.filter.radiusMeters
    val radiusLabel = if (radiusMeters != null) "Raio: ${radiusMeters / 1000} km" else "Raio"
    val onlyOpen = !state.filter.includeClosed

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilterChipButton(
            label = "Perto de mim",
            selected = state.filter.nearMe,
            onClick = onToggleNearMe,
        )

        Box {
            FilterChipButton(
                label = categoryLabel,
                selected = state.filter.categoryId != null,
                onClick = { categoryExpanded = true },
            )
            DropdownMenu(
                expanded = categoryExpanded,
                onDismissRequest = { categoryExpanded = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Todas as categorias",
                            fontWeight = if (state.filter.categoryId == null) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelectCategory(null)
                        categoryExpanded = false
                    },
                )
                state.categories.forEach { category ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = category.name,
                                fontWeight = if (state.filter.categoryId == category.id) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSelectCategory(category.id)
                            categoryExpanded = false
                        },
                    )
                }
            }
        }

        Box {
            FilterChipButton(
                label = radiusLabel,
                selected = radiusMeters != null,
                onClick = { radiusExpanded = true },
            )
            DropdownMenu(
                expanded = radiusExpanded,
                onDismissRequest = { radiusExpanded = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Qualquer distância",
                            fontWeight = if (radiusMeters == null) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onSelectRadiusMeters(null)
                        radiusExpanded = false
                    },
                )
                AVAILABLE_RADII_KM.forEach { radiusKm ->
                    val meters = radiusKm * 1000
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "$radiusKm km",
                                fontWeight = if (radiusMeters == meters) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSelectRadiusMeters(meters)
                            radiusExpanded = false
                        },
                    )
                }
            }
        }

        FilterChipButton(
            label = if (onlyOpen) "Só abertas" else "Inclui fechadas",
            selected = onlyOpen,
            onClick = onToggleIncludeClosed,
        )
    }
}
