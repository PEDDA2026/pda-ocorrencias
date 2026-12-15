package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.api.AuthUserResponse
import ocorrencias.grupo2.pda.estga.theme.AppTheme

class TopBarComponent(
    val user: AuthUserResponse?,
    val onProfileClick: () -> Unit,
    val onLogoutClick: () -> Unit,
    val appTitle: String = "OcorrênciasPT",
    val profileLabel: String = "A minha conta",
    val logoutLabel: String = "Sair",
    val anonymousLabel: String = "Sem sessão",
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = appTitle,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val roleSubtitle = user?.role?.let(::formatRoleLabel)
                    if (!roleSubtitle.isNullOrBlank()) {
                        Text(
                            text = roleSubtitle,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        onClick = onProfileClick,
                        enabled = user != null,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = profileLabel,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = user?.name?.takeIf { it.isNotBlank() } ?: anonymousLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (user != null) {
                                Text(
                                    text = profileLabel,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onLogoutClick,
                        enabled = user != null,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (user != null) 0.75f else 0.35f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = logoutLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun formatRoleLabel(role: String): String = when (role) {
            "GESTOR_ENTIDADE" -> "Gestor de Entidade"
            "GESTOR_PLATAFORMA" -> "Gestor da Plataforma"
            "TECNICO" -> "Técnico"
            "CIDADAO" -> "Cidadão"
            else -> role
        }
    }
}

@Composable
fun TopBar(
    user: AuthUserResponse?,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    appTitle: String = "OcorrênciasPT",
    profileLabel: String = "A minha conta",
    logoutLabel: String = "Sair",
    anonymousLabel: String = "Sem sessão",
) = TopBarComponent(
    user = user,
    onProfileClick = onProfileClick,
    onLogoutClick = onLogoutClick,
    appTitle = appTitle,
    profileLabel = profileLabel,
    logoutLabel = logoutLabel,
    anonymousLabel = anonymousLabel,
).Render(modifier)

@Preview
@Composable
private fun TopBarEmptyPreview() {
    AppTheme {
        TopBar(
            user = null,
            onProfileClick = {},
            onLogoutClick = {},
        )
    }
}

@Preview
@Composable
private fun TopBarEntityManagerPreview() {
    AppTheme {
        TopBar(
            user = AuthUserResponse(
                id = 1,
                name = "Ana Silva",
                email = "ana.silva@cm-aveiro.pt",
                role = "GESTOR_ENTIDADE",
            ),
            onProfileClick = {},
            onLogoutClick = {},
        )
    }
}

@Preview
@Composable
private fun TopBarPlatformManagerPreview() {
    AppTheme {
        TopBar(
            user = AuthUserResponse(
                id = 2,
                name = "Carlos Mendes",
                email = "admin@ocorrencias.pt",
                role = "GESTOR_PLATAFORMA",
            ),
            onProfileClick = {},
            onLogoutClick = {},
        )
    }
}
