package ocorrencias.grupo2.pda.estga.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import ocorrencias.grupo2.pda.estga.geo.LocationResult
import ocorrencias.grupo2.pda.estga.incidents.LocationTracker

/**
 * Location permissions requested together (mandatory from Android 12 onward).
 */
val LOCATION_PERMISSIONS: Array<String> = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

/**
 * Reusable permission launcher over [ActivityResultContracts.RequestMultiplePermissions].
 * Calls [onGranted] when at least one requested permission is granted, or [onDenied] otherwise.
 */
@Composable
fun rememberRequestPermissions(
    permissions: Array<String>,
    onGranted: (Map<String, Boolean>) -> Unit,
    onDenied: () -> Unit,
): () -> Unit {
    val latestOnGranted by rememberUpdatedState(onGranted)
    val latestOnDenied by rememberUpdatedState(onDenied)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.any { it }) {
            latestOnGranted(results)
        } else {
            latestOnDenied()
        }
    }
    return remember(launcher, permissions) {
        { launcher.launch(permissions) }
    }
}

internal sealed interface LocationPermissionOutcome {
    data object Granted : LocationPermissionOutcome
    data class PreciseRequired(val permanentlyDenied: Boolean) : LocationPermissionOutcome
    data class Denied(val permanentlyDenied: Boolean) : LocationPermissionOutcome
}

internal fun resolveLocationPermissionOutcome(
    hasPrecise: Boolean,
    hasApproximate: Boolean,
    requirePrecise: Boolean,
    shouldShowPreciseRationale: Boolean,
    shouldShowApproximateRationale: Boolean,
): LocationPermissionOutcome = when {
    hasPrecise -> LocationPermissionOutcome.Granted
    hasApproximate && !requirePrecise -> LocationPermissionOutcome.Granted
    hasApproximate && requirePrecise -> LocationPermissionOutcome.PreciseRequired(
        permanentlyDenied = !shouldShowPreciseRationale,
    )
    else -> LocationPermissionOutcome.Denied(
        permanentlyDenied = if (requirePrecise) {
            !shouldShowPreciseRationale
        } else {
            !shouldShowApproximateRationale && !shouldShowPreciseRationale
        },
    )
}

internal data class PendingLocationRequest(
    val requirePrecise: Boolean,
    val rationaleMessage: String,
    val deniedMessage: String,
    val action: () -> Unit,
)

class LocationPermissionRequester internal constructor(
    private val hasAnyPermission: () -> Boolean,
    private val hasPrecisePermission: () -> Boolean,
    private val requestFor: (PendingLocationRequest) -> Unit,
) {
    fun run(
        requirePrecise: Boolean = false,
        rationaleMessage: String = defaultRationaleMessage(requirePrecise),
        deniedMessage: String = LocationResult.PERMISSION_DENIED_MESSAGE,
        action: () -> Unit,
    ) {
        val granted = if (requirePrecise) hasPrecisePermission() else hasAnyPermission()
        if (granted) {
            action()
        } else {
            requestFor(
                PendingLocationRequest(
                    requirePrecise = requirePrecise,
                    rationaleMessage = rationaleMessage,
                    deniedMessage = deniedMessage,
                    action = action,
                ),
            )
        }
    }
}

private fun defaultRationaleMessage(requirePrecise: Boolean): String = if (requirePrecise) {
    "É preciso localização precisa para continuar."
} else {
    "Permite a localização para usar esta funcionalidade."
}

/**
 * Reusable on-demand location permission gate that requests [LOCATION_PERMISSIONS]
 * only when an action is invoked, resumes the action once granted, enforces precise
 * location when [LocationPermissionRequester.run] sets `requirePrecise = true`, and
 * offers "Abrir definições" on permanent denial.
 */
@Composable
fun rememberLocationPermissionRequester(
    onDeniedMessage: (String) -> Unit,
): LocationPermissionRequester {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val tracker = remember(context) { LocationTracker(context.applicationContext) }
    val latestOnDeniedMessage by rememberUpdatedState(onDeniedMessage)
    var pendingRequest by remember { mutableStateOf<PendingLocationRequest?>(null) }
    var rationaleDialogMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsDialogMessage by rememberSaveable { mutableStateOf<String?>(null) }

    fun shouldShowRationale(permission: String): Boolean = activity?.let {
        ActivityCompat.shouldShowRequestPermissionRationale(it, permission)
    } == true

    fun handleResult(results: Map<String, Boolean>) {
        val request = pendingRequest
        pendingRequest = null
        if (request == null) return

        val hasPrecise = tracker.hasPrecisePermission() ||
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val hasApproximate = tracker.hasPermission() ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        when (
            val outcome = resolveLocationPermissionOutcome(
                hasPrecise = hasPrecise,
                hasApproximate = hasApproximate,
                requirePrecise = request.requirePrecise,
                shouldShowPreciseRationale = shouldShowRationale(Manifest.permission.ACCESS_FINE_LOCATION),
                shouldShowApproximateRationale = shouldShowRationale(Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        ) {
            LocationPermissionOutcome.Granted -> request.action()
            is LocationPermissionOutcome.PreciseRequired -> {
                latestOnDeniedMessage(LocationResult.PRECISE_PERMISSION_REQUIRED_MESSAGE)
                if (outcome.permanentlyDenied) {
                    settingsDialogMessage =
                        "É preciso localização precisa. Podes ativá-la nas definições da aplicação."
                }
            }
            is LocationPermissionOutcome.Denied -> {
                latestOnDeniedMessage(request.deniedMessage)
                if (outcome.permanentlyDenied) {
                    settingsDialogMessage = "Podes permitir a localização nas definições da aplicação."
                }
            }
        }
    }

    val launchRequest = rememberRequestPermissions(
        permissions = LOCATION_PERMISSIONS,
        onGranted = ::handleResult,
        onDenied = { handleResult(emptyMap()) },
    )

    rationaleDialogMessage?.let { message ->
        AlertDialog(
            onDismissRequest = {
                rationaleDialogMessage = null
                pendingRequest = null
            },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        rationaleDialogMessage = null
                        launchRequest()
                    },
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        rationaleDialogMessage = null
                        pendingRequest = null
                    },
                ) {
                    Text("Cancelar")
                }
            },
        )
    }

    settingsDialogMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { settingsDialogMessage = null },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        settingsDialogMessage = null
                        openApplicationSettings(context)
                    },
                ) {
                    Text("Abrir definições")
                }
            },
            dismissButton = {
                TextButton(onClick = { settingsDialogMessage = null }) {
                    Text("Cancelar")
                }
            },
        )
    }

    return remember(tracker, activity, launchRequest) {
        LocationPermissionRequester(
            hasAnyPermission = tracker::hasPermission,
            hasPrecisePermission = tracker::hasPrecisePermission,
            requestFor = { request ->
                pendingRequest = request
                val showRationale = if (request.requirePrecise) {
                    shouldShowRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                } else {
                    shouldShowRationale(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                        shouldShowRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                if (showRationale) {
                    rationaleDialogMessage = request.rationaleMessage
                } else {
                    launchRequest()
                }
            },
        )
    }
}

internal fun openApplicationSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).apply {
        if (context !is android.app.Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    context.startActivity(intent)
}
