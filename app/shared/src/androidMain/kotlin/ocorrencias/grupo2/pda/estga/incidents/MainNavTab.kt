package ocorrencias.grupo2.pda.estga.incidents

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector

enum class MainNavTab(
    val label: String,
    val icon: ImageVector,
) {
    OCORRENCIAS("Ocorrências", Icons.Outlined.LocationOn),
    AS_MINHAS("As minhas", Icons.Outlined.Assignment),
    ALERTAS("Alertas", Icons.Outlined.Notifications),
    PERFIL("Perfil", Icons.Outlined.Person),
}
