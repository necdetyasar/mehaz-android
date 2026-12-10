package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.AppTheme
import tr.mehaz.app.core.designsystem.LocalMehazGlass
import tr.mehaz.app.core.designsystem.LocalMehazReducedMotion
import tr.mehaz.app.core.designsystem.MehazDock
import tr.mehaz.app.core.designsystem.MehazFloatingDock
import tr.mehaz.app.core.designsystem.MehazGlassPanel
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.mehazGlassSource
import tr.mehaz.app.core.designsystem.mehazTween
import tr.mehaz.app.core.designsystem.rememberMehazGlassState

/**
 * Uygulama kabuğu: sekme içerikleri (cam kaynağı) + yüzen cam alt çubuk + cam panel.
 * Her sekmenin durumu ayrı saklanır.
 */
@Composable
fun MehazApp(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    glassUserEnabled: Boolean,
    onGlassUserEnabledChange: (Boolean) -> Unit,
    versionText: String,
) {
    var current by rememberSaveable { mutableStateOf(MainDestination.START.route) }
    val destination = MainDestination.fromRoute(current)
    val tabs = MainDestination.visible(hifzEnabled = false)
    val stateHolder = rememberSaveableStateHolder()

    val blocker = GlassPolicy.blocker(
        userEnabled = glassUserEnabled,
        powerSave = rememberPowerSaveMode(),
        thermalStatus = rememberThermalStatus(),
    )
    val glass = rememberMehazGlassState(enabled = blocker == GlassBlocker.NONE)

    // Panel kapanırken (kayma animasyonu boyunca) son açılan lisans görünmeye devam eder.
    var licenseIndex by rememberSaveable { mutableStateOf(0) }
    var licenseOpen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = licenseOpen) { licenseOpen = false }
    // Ara dışındaki bir sekmede geri: Ara'ya dön. Ara'da geri: uygulamadan çık (sistem).
    BackHandler(enabled = !licenseOpen && destination != MainDestination.START) {
        current = MainDestination.START.route
    }

    CompositionLocalProvider(
        LocalMehazGlass provides glass,
        LocalMehazReducedMotion provides rememberReducedMotion(),
    ) {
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

                // Camın arkasında bulanıklaşan içerik.
                val fadeSpec = mehazTween<Float>(MehazTokens.MotionMs.MICRO)
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) },
                    modifier = Modifier
                        .fillMaxSize()
                        .mehazGlassSource(glass),
                    label = "sekme",
                ) { target ->
                    stateHolder.SaveableStateProvider(target.route) {
                        when (target) {
                            MainDestination.ARA -> AraScreen(contentPadding)
                            MainDestination.ARASTIR -> ArastirScreen(contentPadding)
                            MainDestination.HIFZ -> AraScreen(contentPadding) // v1.0'da görünmez
                            MainDestination.KUTUPHANE -> KutuphaneScreen(contentPadding)
                            MainDestination.MENU -> MenuScreen(
                                padding = contentPadding,
                                theme = theme,
                                onThemeChange = onThemeChange,
                                glassUserEnabled = glassUserEnabled,
                                onGlassUserEnabledChange = onGlassUserEnabledChange,
                                glassExplanation = GlassPolicy.explanation(blocker),
                                versionText = versionText,
                                onOpenLicense = {
                                    licenseIndex = it
                                    licenseOpen = true
                                },
                            )
                        }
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

                val entry = Licenses.entries.getOrElse(licenseIndex) { Licenses.entries.first() }
                MehazGlassPanel(
                    visible = licenseOpen,
                    onDismiss = { licenseOpen = false },
                    title = entry.name,
                ) {
                    LicenseText(entry)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.LicenseText(entry: LicenseEntry) {
    val context = LocalContext.current
    val text by produceState(initialValue = "", entry.asset) {
        value = withContext(Dispatchers.IO) {
            context.assets.open(entry.asset).bufferedReader().use { it.readText() }
        }
    }
    Text(
        text = "${entry.version} · ${entry.license}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .weight(1f, fill = false)
            .padding(top = MehazTokens.Space.S.dp)
            .verticalScroll(rememberScrollState()),
    )
}
