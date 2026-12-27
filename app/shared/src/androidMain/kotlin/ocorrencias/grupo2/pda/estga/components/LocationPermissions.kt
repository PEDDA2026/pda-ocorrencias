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
    hadRationaleBefore: Boolean,
    shouldShowPreciseRationale: Boolean,
    shouldShowApproximateRationale: Boolean,
    wasPreviouslyDeniedAny: Boolean = false,
    wasPreviouslyDeniedPrecise: Boolean = false,
): LocationPermissionOutcome = when {
    hasPrecise -> LocationPermissionOutcome.Granted
    hasApproximate && !requirePrecise -> LocationPermissionOutcome.Granted
    hasApproximate && requirePrecise -> LocationPermissionOutcome.PreciseRequired(
        permanentlyDenied = !shouldShowPreciseRationale &&
            (hadRationaleBefore || wasPreviouslyDeniedPrecise),
    )
    else -> {
        val rationaleAfter = if (requirePrecise) {
            shouldShowPreciseRationale
        } else {
            shouldShowApproximateRationale || shouldShowPreciseRationale
        }
        val previouslyDenied = if (requirePrecise) {
            wasPreviouslyDeniedPrecise || wasPreviouslyDeniedAny
        } else {
            wasPreviouslyDeniedAny
        }
        LocationPermissionOutcome.Denied(
            permanentlyDenied = !rationaleAfter && (hadRationaleBefore || previouslyDenied),
        )
    }
}

internal data class SavedPendingLocationRequest(
    val actionKey: String,
    val requirePrecise: Boolean,
    val rationaleMessage: String,
    val deniedMessage: String,
    val hadRationaleBefore: Boolean,
    val awaitingRationaleConfirmation: Boolean,
) {
    fun toStringList(): ArrayList<String> = arrayListOf(
        actionKey,
        requirePrecise.toString(),
        rationaleMessage,
        deniedMessage,
        hadRationaleBefore.toString(),
        awaitingRationaleConfirmation.toString(),
    )

    companion object {
        fun fromStringList(list: List<String>?): SavedPendingLocationRequest? {
            if (list == null || list.size < 6) return null
            return SavedPendingLocationRequest(
                actionKey = list[0],
                requirePrecise = list[1].toBooleanStrictOrNull() ?: return null,
                rationaleMessage = list[2],
                deniedMessage = list[3],
                hadRationaleBefore = list[4].toBooleanStrictOrNull() ?: return null,
                awaitingRationaleConfirmation = list[5].toBooleanStrictOrNull() ?: return null,
            )
        }
    }
}

internal interface LocationPermissionHistory {
    var deniedAny: Boolean
    var deniedPrecise: Boolean
}

private class SharedPrefsLocationPermissionHistory(context: Context) : LocationPermissionHistory {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var deniedAny: Boolean
        get() = prefs.getBoolean(KEY_DENIED_ANY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DENIED_ANY, value).apply()
        }

    override var deniedPrecise: Boolean
        get() = prefs.getBoolean(KEY_DENIED_PRECISE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DENIED_PRECISE, value).apply()
        }

    private companion object {
        const val PREFS_NAME = "pda_location_permissions"
        const val KEY_DENIED_ANY = "denied_any"
        const val KEY_DENIED_PRECISE = "denied_precise"
    }
}

/**
 * Pure state machine driving [rememberLocationPermissionRequester] so pending requests
 * survive rotation (via [SavedPendingLocationRequest]), double-taps are ignored while
 * a request is in flight, and permanent denial is distinguished from first-time dismissal.
 */
internal class LocationPermissionCoordinator<A : Any>(
    private val saveAction: (A) -> String,
    private val restoreAction: (String) -> A?,
    private val hasAnyPermission: () -> Boolean,
    private val hasPrecisePermission: () -> Boolean,
    private val shouldShowRationale: (String) -> Boolean,
    private val history: LocationPermissionHistory,
    private val launchSystemRequest: () -> Unit,
    private val onActionGranted: (A) -> Unit,
    private val onDeniedMessage: (String) -> Unit,
    private val onShowSettingsDialog: (String) -> Unit,
    initialPending: SavedPendingLocationRequest? = null,
    private val onPendingChanged: (SavedPendingLocationRequest?) -> Unit = {},
) {
    var pending: SavedPendingLocationRequest? = initialPending
        private set

    private fun updatePending(next: SavedPendingLocationRequest?) {
        pending = next
        onPendingChanged(next)
    }

    fun run(
        action: A,
        requirePrecise: Boolean = false,
        rationaleMessage: String = defaultRationaleMessage(requirePrecise),
        deniedMessage: String = LocationResult.PERMISSION_DENIED_MESSAGE,
    ) {
        val granted = if (requirePrecise) hasPrecisePermission() else hasAnyPermission()
        if (granted) {
            if (hasPrecisePermission()) {
                history.deniedAny = false
                history.deniedPrecise = false
            } else {
                history.deniedAny = false
            }
            onActionGranted(action)
            return
        }

        // Ignore concurrent taps while a rationale or system permission dialog is already active.
        if (pending != null) return

        val rationaleBefore = currentRationale(requirePrecise)
        val request = SavedPendingLocationRequest(
            actionKey = saveAction(action),
            requirePrecise = requirePrecise,
            rationaleMessage = rationaleMessage,
            deniedMessage = deniedMessage,
            hadRationaleBefore = rationaleBefore,
            awaitingRationaleConfirmation = rationaleBefore,
        )
        updatePending(request)

        if (!rationaleBefore) {
            launchSystemRequest()
        }
    }

    fun confirmRationale() {
        val current = pending ?: return
        if (!current.awaitingRationaleConfirmation) return
        updatePending(
            current.copy(
                awaitingRationaleConfirmation = false,
                hadRationaleBefore = currentRationale(current.requirePrecise) || current.hadRationaleBefore,
            ),
        )
        launchSystemRequest()
    }

    fun cancelRationale() {
        updatePending(null)
    }

    fun onPermissionResult(results: Map<String, Boolean>) {
        val request = pending ?: return
        updatePending(null)

        val hasPrecise = hasPrecisePermission() ||
            (results[Manifest.permission.ACCESS_FINE_LOCATION] == true)
        val hasApproximate = hasAnyPermission() ||
            (results[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        val preciseRationaleAfter = shouldShowRationale(Manifest.permission.ACCESS_FINE_LOCATION)
        val approximateRationaleAfter = shouldShowRationale(Manifest.permission.ACCESS_COARSE_LOCATION)

        val outcome = resolveLocationPermissionOutcome(
            hasPrecise = hasPrecise,
            hasApproximate = hasApproximate,
            requirePrecise = request.requirePrecise,
            hadRationaleBefore = request.hadRationaleBefore,
            shouldShowPreciseRationale = preciseRationaleAfter,
            shouldShowApproximateRationale = approximateRationaleAfter,
            wasPreviouslyDeniedAny = history.deniedAny,
            wasPreviouslyDeniedPrecise = history.deniedPrecise,
        )

        when (outcome) {
            LocationPermissionOutcome.Granted -> {
                history.deniedAny = false
                if (hasPrecise) history.deniedPrecise = false
                restoreAction(request.actionKey)?.let(onActionGranted)
            }
            is LocationPermissionOutcome.PreciseRequired -> {
                history.deniedAny = false
                history.deniedPrecise = true
                onDeniedMessage(LocationResult.PRECISE_PERMISSION_REQUIRED_MESSAGE)
                if (outcome.permanentlyDenied) {
                    onShowSettingsDialog(
                        "É preciso localização precisa. Podes ativá-la nas definições da aplicação.",
                    )
                }
            }
            is LocationPermissionOutcome.Denied -> {
                val rationaleAfter = if (request.requirePrecise) {
                    preciseRationaleAfter
                } else {
                    approximateRationaleAfter || preciseRationaleAfter
                }
                if (rationaleAfter || request.hadRationaleBefore) {
                    history.deniedAny = true
                    if (request.requirePrecise) history.deniedPrecise = true
                }
                onDeniedMessage(request.deniedMessage)
                if (outcome.permanentlyDenied) {
                    onShowSettingsDialog("Podes permitir a localização nas definições da aplicação.")
                }
            }
        }
    }

    private fun currentRationale(requirePrecise: Boolean): Boolean = if (requirePrecise) {
        shouldShowRationale(Manifest.permission.ACCESS_FINE_LOCATION)
    } else {
        shouldShowRationale(Manifest.permission.ACCESS_COARSE_LOCATION) ||
            shouldShowRationale(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

class LocationPermissionRequester<A : Any> internal constructor(
    private val onRun: (
        action: A,
        requirePrecise: Boolean,
        rationaleMessage: String,
        deniedMessage: String,
    ) -> Unit,
) {
    fun run(
        action: A,
        requirePrecise: Boolean = false,
        rationaleMessage: String = defaultRationaleMessage(requirePrecise),
        deniedMessage: String = LocationResult.PERMISSION_DENIED_MESSAGE,
    ) {
        onRun(action, requirePrecise, rationaleMessage, deniedMessage)
    }
}

/**
 * Saveable action keys shared by Feed, Map, and Technician Task screens.
 */
internal sealed interface FeedLocationAction {
    data object ToggleNearMe : FeedLocationAction
    data class SelectRadius(val meters: Int) : FeedLocationAction
    data object CenterMap : FeedLocationAction

    fun encode(): String = when (this) {
        ToggleNearMe -> KEY_NEAR_ME
        is SelectRadius -> "$KEY_RADIUS_PREFIX$meters"
        CenterMap -> KEY_CENTER_MAP
    }

    companion object {
        private const val KEY_NEAR_ME = "near_me"
        private const val KEY_CENTER_MAP = "center_map"
        private const val KEY_RADIUS_PREFIX = "radius:"

        fun decode(raw: String): FeedLocationAction? = when {
            raw == KEY_NEAR_ME -> ToggleNearMe
            raw == KEY_CENTER_MAP -> CenterMap
            raw.startsWith(KEY_RADIUS_PREFIX) ->
                raw.removePrefix(KEY_RADIUS_PREFIX).toIntOrNull()?.let(::SelectRadius)
            else -> null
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
 * only when an action is invoked, persists the pending action across rotation via
 * [rememberSaveable], ignores duplicate taps while a prompt is active, enforces precise
 * location when `requirePrecise = true`, and offers "Abrir definições" on permanent denial.
 */
@Composable
fun <A : Any> rememberLocationPermissionRequester(
    saveAction: (A) -> String,
    restoreAction: (String) -> A?,
    onActionGranted: (A) -> Unit,
    onDeniedMessage: (String) -> Unit,
): LocationPermissionRequester<A> {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val tracker = remember(context) { LocationTracker(context.applicationContext) }
    val history = remember(context) { SharedPrefsLocationPermissionHistory(context.applicationContext) }
    val latestSaveAction by rememberUpdatedState(saveAction)
    val latestRestoreAction by rememberUpdatedState(restoreAction)
    val latestOnActionGranted by rememberUpdatedState(onActionGranted)
    val latestOnDeniedMessage by rememberUpdatedState(onDeniedMessage)
    var savedPendingFields by rememberSaveable {
        mutableStateOf<ArrayList<String>?>(null)
    }
    val savedPending = SavedPendingLocationRequest.fromStringList(savedPendingFields)
    var settingsDialogMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val coordinatorHolder = remember { arrayOfNulls<LocationPermissionCoordinator<A>>(1) }

    val launchRequest = rememberRequestPermissions(
        permissions = LOCATION_PERMISSIONS,
        onGranted = { results -> coordinatorHolder[0]?.onPermissionResult(results) },
        onDenied = { coordinatorHolder[0]?.onPermissionResult(emptyMap()) },
    )

    val coordinator = remember(tracker, activity, history, launchRequest) {
        LocationPermissionCoordinator(
            saveAction = { latestSaveAction(it) },
            restoreAction = { latestRestoreAction(it) },
            hasAnyPermission = tracker::hasPermission,
            hasPrecisePermission = tracker::hasPrecisePermission,
            shouldShowRationale = { permission ->
                activity?.let {
                    ActivityCompat.shouldShowRequestPermissionRationale(it, permission)
                } == true
            },
            history = history,
            launchSystemRequest = launchRequest,
            onActionGranted = { latestOnActionGranted(it) },
            onDeniedMessage = { latestOnDeniedMessage(it) },
            onShowSettingsDialog = { settingsDialogMessage = it },
            initialPending = savedPending,
            onPendingChanged = { savedPendingFields = it?.toStringList() },
        )
    }
    coordinatorHolder[0] = coordinator

    savedPending?.takeIf { it.awaitingRationaleConfirmation }?.let { pending ->
        AlertDialog(
            onDismissRequest = coordinator::cancelRationale,
            text = { Text(pending.rationaleMessage) },
            confirmButton = {
                TextButton(onClick = coordinator::confirmRationale) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(onClick = coordinator::cancelRationale) {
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

    return remember(coordinator) {
        LocationPermissionRequester(coordinator::run)
    }
}

@Composable
fun rememberSingleActionLocationRequester(
    onActionGranted: () -> Unit,
    onDeniedMessage: (String) -> Unit,
): LocationPermissionRequester<Unit> = rememberLocationPermissionRequester(
    saveAction = { "action" },
    restoreAction = { if (it == "action") Unit else null },
    onActionGranted = { onActionGranted() },
    onDeniedMessage = onDeniedMessage,
)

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
