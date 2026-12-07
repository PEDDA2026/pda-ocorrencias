package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.incidents.MainNavTab
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_light_green
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_secondaria

class AppBottomBarComponent(
    val selectedTab: MainNavTab,
    val onTabSelected: (MainNavTab) -> Unit,
    val tabs: List<MainNavTab> = MainNavTab.entries,
) : UiComponent {

    @Composable
    override fun Render(modifier: Modifier) {
        if (tabs.isEmpty()) return

        NavigationBar(
            modifier = modifier,
            containerColor = Color.White,
            tonalElevation = 0.dp,
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = cor_preto,
                        selectedTextColor = cor_secondaria,
                        indicatorColor = cor_light_green,
                        unselectedIconColor = cor_preto,
                        unselectedTextColor = cor_preto,
                    ),
                )
            }
        }
    }
}

@Composable
fun AppBottomBar(
    selectedTab: MainNavTab,
    onTabSelected: (MainNavTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<MainNavTab> = MainNavTab.entries,
) = AppBottomBarComponent(
    selectedTab = selectedTab,
    onTabSelected = onTabSelected,
    tabs = tabs,
).Render(modifier)

@Preview
@Composable
private fun AppBottomBarEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            AppBottomBar(
                selectedTab = MainNavTab.OCORRENCIAS,
                onTabSelected = {},
                tabs = emptyList(),
            )
        }
    }
}

@Preview
@Composable
private fun AppBottomBarNormalPreview() {
    AppTheme {
        AppBottomBar(
            selectedTab = MainNavTab.OCORRENCIAS,
            onTabSelected = {},
        )
    }
}

@Preview
@Composable
private fun AppBottomBarUnmatchedSelectionPreview() {
    AppTheme {
        AppBottomBar(
            selectedTab = MainNavTab.PERFIL,
            onTabSelected = {},
            tabs = listOf(MainNavTab.OCORRENCIAS, MainNavTab.ALERTAS),
        )
    }
}
