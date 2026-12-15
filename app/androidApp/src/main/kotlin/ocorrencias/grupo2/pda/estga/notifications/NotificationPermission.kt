package ocorrencias.grupo2.pda.estga.notifications

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ocorrencias.grupo2.pda.estga.screens.NotificationSettingsButton

@Composable
internal fun NotificationPermissionButton() {
    val activity = LocalActivity.current ?: return
    val notifications = remember(activity) { NotificationManagerCompat.from(activity) }
    val permission = Manifest.permission.POST_NOTIFICATIONS
    var mostrarBotao by remember(notifications) { mutableStateOf(!notifications.areNotificationsEnabled()) }
    var dialogo by rememberSaveable { mutableStateOf<DialogoPermissao?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        mostrarBotao = !notifications.areNotificationsEnabled()
        if (!mostrarBotao) dialogo = null
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedida ->
        mostrarBotao = !notifications.areNotificationsEnabled()
        if (!concedida && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
            dialogo = DialogoPermissao.Definicoes
        }
    }

    if (mostrarBotao) {
        NotificationSettingsButton {
            when {
                notifications.areNotificationsEnabled() -> mostrarBotao = false
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED ->
                    dialogo = DialogoPermissao.Definicoes
                ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) ->
                    dialogo = DialogoPermissao.Explicacao
                else -> launcher.launch(permission)
            }
        }
    }

    dialogo?.let { atual ->
        val explicar = atual == DialogoPermissao.Explicacao
        AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text("Notificações da app") },
            text = {
                Text(
                    if (explicar) "Permite receber alertas no telemóvel mesmo com a app fechada."
                    else "Podes ativar as notificações nas definições do Android.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dialogo = null
                    if (explicar) {
                        launcher.launch(permission)
                    } else {
                        activity.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", activity.packageName, null)
                            },
                        )
                    }
                }) { Text(if (explicar) "Continuar" else "Abrir definições") }
            },
            dismissButton = {
                TextButton(onClick = { dialogo = null }) { Text("Agora não") }
            },
        )
    }
}

private enum class DialogoPermissao { Explicacao, Definicoes }
