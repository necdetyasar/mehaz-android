package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.MehazDock
import tr.mehaz.app.core.designsystem.MehazFloatingDock
import tr.mehaz.app.core.designsystem.MehazTokens

/** Uygulama kabuğu: sekme içerikleri + yüzen alt çubuk. Her sekmenin durumu ayrı saklanır. */
@Composable
fun MehazApp(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    versionText: String,
) {
    var current by rememberSaveable { mutableStateOf(MainDestination.START.route) }
    val destination = MainDestination.fromRoute(current)
    val tabs = MainDestination.visible(hifzEnabled = false)
    val stateHolder = rememberSaveableStateHolder()

    // Ara dışındaki bir sekmede geri: Ara'ya dön. Ara'da geri: uygulamadan çık (sistem).
    BackHandler(enabled = destination != MainDestination.START) {
        current = MainDestination.START.route
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            val system = WindowInsets.statusBars.asPaddingValues()
            val nav = WindowInsets.navigationBars.asPaddingValues()
            val edge = MehazTokens.Layout.SCREEN_EDGE.dp
            val contentPadding = PaddingValues(
                start = edge,
                end = edge,
                top = system.calculateTopPadding() + edge,
                bottom = nav.calculateBottomPadding() + MehazDock.contentReserve,
            )
            stateHolder.SaveableStateProvider(destination.route) {
                when (destination) {
                    MainDestination.ARA -> AraScreen(contentPadding)
                    MainDestination.ARASTIR -> ArastirScreen(contentPadding)
                    MainDestination.HIFZ -> AraScreen(contentPadding) // v1.0'da görünmez
                    MainDestination.KUTUPHANE -> KutuphaneScreen(contentPadding)
                    MainDestination.MENU -> MenuScreen(contentPadding, theme, onThemeChange, versionText)
                }
            }
            MehazFloatingDock(
                items = tabs.map { it.toDockItem() },
                selectedKey = destination.route,
                onSelect = { current = it.key },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = nav.calculateBottomPadding() + MehazDock.bottomMargin),
            )
        }
    }
}
