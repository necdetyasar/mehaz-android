package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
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
import tr.mehaz.app.okuyucu.KitapPaketi
import tr.mehaz.app.okuyucu.OkuyucuDurumDeposu
import tr.mehaz.app.okuyucu.OkuyucuEkrani

/**
 * Uygulama kabuğu: sekme içerikleri (cam kaynağı) + yüzen cam alt çubuk + cam panel.
 * Sekme içi durumlar burada tutulur; geri tuşu tek yerden ve öncelik sırasıyla çözülür.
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

    val context = LocalContext.current
    // Görev 2.1: APK içindeki uydurma örnek kitaplar (gerçek kitaplar Görev 2.2'de).
    val ornekPaket = remember {
        runCatching {
            KitapPaketi.oku(context.assets.open(KitapPaketi.ORNEK_VARLIK).bufferedReader().use { it.readText() })
        }.getOrNull()
    }
    val okuyucuDepo = remember { OkuyucuDurumDeposu(java.io.File(context.filesDir, "okuyucu")) }
    var okuyucuKitap by rememberSaveable { mutableStateOf<String?>(null) }

    val ara = remember { AraState() }
    val kutuphane = remember { KutuphaneState() }
    val menu = remember { MenuState() }

    val blocker = GlassPolicy.blocker(
        userEnabled = glassUserEnabled,
        powerSave = rememberPowerSaveMode(),
        thermalStatus = rememberThermalStatus(),
    )
    val glass = rememberMehazGlassState(enabled = blocker == GlassBlocker.NONE)

    // Panel kapanırken (kayma animasyonu boyunca) son içerik görünmeye devam eder.
    var panel by remember { mutableStateOf<Panel>(Panel.AraSecenekleri) }
    var panelOpen by remember { mutableStateOf(false) }
    val openPanel: (Panel) -> Unit = {
        panel = it
        panelOpen = true
    }

    // Geri tuşu: panel > sekme içi alt sayfa > Araştır'a dönüş. Koşullar birbirini dışlar.
    val subpageBack: (() -> Unit)? = when {
        destination == MainDestination.MENU && menu.sayfa != null -> { { menu.sayfa = null } }
        destination == MainDestination.KUTUPHANE && kutuphane.dal != null -> { { kutuphane.dal = null } }
        destination == MainDestination.ARASTIR && ara.gonderildi -> { { ara.gonderildi = false } }
        else -> null
    }
    BackHandler(enabled = panelOpen) { panelOpen = false }
    BackHandler(enabled = !panelOpen && subpageBack != null) { subpageBack?.invoke() }
    BackHandler(enabled = !panelOpen && subpageBack == null && destination != MainDestination.START) {
        current = MainDestination.START.route
    }

    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // Araştır sonuçlarında alt çubuk gizlenir; geri veya ✕ ile başlangıca dönülünce geri gelir.
    val araSonucu = destination == MainDestination.ARASTIR && ara.gonderildi
    val dockVisible = !keyboardOpen && !araSonucu && okuyucuKitap == null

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
                val noDockPadding = PaddingValues(
                    start = edge,
                    end = edge,
                    top = system.calculateTopPadding() + edge,
                    bottom = nav.calculateBottomPadding() + edge,
                )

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
                            MainDestination.ARASTIR, MainDestination.HIFZ -> AraScreen(
                                padding = if (araSonucu) noDockPadding else contentPadding,
                                state = ara,
                                onOpenOptions = { openPanel(Panel.AraSecenekleri) },
                                onOpenEser = { openPanel(Panel.Eser(it)) },
                            )
                            MainDestination.KUTUPHANE -> KutuphaneScreen(
                                padding = contentPadding,
                                state = kutuphane,
                                onOpenFilter = { openPanel(Panel.KutuphaneFiltre) },
                                onOpenSort = { openPanel(Panel.KutuphaneSira) },
                                onOpenEser = { openPanel(Panel.Eser(it)) },
                                ornekKitaplar = ornekPaket?.kitaplar.orEmpty(),
                                onOpenKitap = { okuyucuKitap = it },
                            )
                            MainDestination.MENU -> MenuScreen(
                                padding = contentPadding,
                                state = menu,
                                theme = theme,
                                onThemeChange = onThemeChange,
                                glassUserEnabled = glassUserEnabled,
                                onGlassUserEnabledChange = onGlassUserEnabledChange,
                                glassExplanation = GlassPolicy.explanation(blocker),
                                versionText = versionText,
                                onOpenLicense = { openPanel(Panel.Lisans(it)) },
                                onOpenEser = { openPanel(Panel.Eser(it)) },
                            )
                        }
                    }
                }

                // Klavye açıkken ve Araştır sonuçlarında alt çubuk gizlenir (TASARIM.md 4, K25).
                AnimatedVisibility(
                    visible = dockVisible,
                    enter = fadeIn(fadeSpec),
                    exit = fadeOut(fadeSpec),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = nav.calculateBottomPadding() + MehazDock.bottomMargin),
                ) {
                    MehazFloatingDock(
                        items = tabs.map { it.toDockItem() },
                        selectedKey = destination.route,
                        onSelect = {
                            // Menü'ye her girişte ana liste açılır (alt sayfada kalınmaz). Araştır ve Kütüphane yerini korur.
                            if (it.key == MainDestination.MENU.route) menu.sayfa = null
                            current = it.key
                        },
                    )
                }

                MehazGlassPanel(
                    visible = panelOpen,
                    onDismiss = { panelOpen = false },
                    title = panel.title,
                ) {
                    PanelIcerigi(panel, ara, kutuphane, onClose = { panelOpen = false })
                }

                // Okuyucu tam ekran, her şeyin üstünde; alt çubuk gizli (OKUYUCU.md).
                val kitap = okuyucuKitap
                if (kitap != null && ornekPaket != null && ornekPaket.kitap(kitap) != null) {
                    OkuyucuEkrani(
                        paket = ornekPaket,
                        kitapId = kitap,
                        depo = okuyucuDepo,
                        onKapat = { okuyucuKitap = null },
                    )
                }
            }
        }
    }
}
