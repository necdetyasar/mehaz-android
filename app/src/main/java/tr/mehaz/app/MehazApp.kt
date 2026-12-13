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
import androidx.compose.runtime.LaunchedEffect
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
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.okuyucu.OkuyucuActivity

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
    ilkAcilis: Boolean = false,
    onIlkAcilisBitti: () -> Unit = {},
) {
    var current by rememberSaveable { mutableStateOf(MainDestination.START.route) }
    val destination = MainDestination.fromRoute(current)
    val tabs = MainDestination.visible
    val stateHolder = rememberSaveableStateHolder()

    val context = LocalContext.current
    // Kitap listesi (Görev 2.3) MainActivity.onResume'da yenilenir (okuyucudan dönünce son sayfa güncel).
    val okuyucuyuAc: (String) -> Unit = { OkuyucuActivity.ac(context, it) }

    // Arama durumu süreç boyunca tutulur: okuyucudayken ekran döndürülüp ana ekran yeniden kurulsa da sonuçlar ve kaydırma yerinde kalır.
    val ara = AraState.SUREC

    // Okuyucudaki "Kitapta ara" (Görev 3.2): Araştır bu kitapla açılır.
    val kitaptaAra = OkuyucuActivity.kitaptaAra
    LaunchedEffect(kitaptaAra) {
        if (kitaptaAra != null) {
            ara.kitaptaAra(kitaptaAra)
            current = MainDestination.ARASTIR.route
            OkuyucuActivity.kitaptaAra = null
        }
    }
    val kutuphane = remember { KutuphaneState() }
    val menu = remember { MenuState() }
    val mim = remember { MimState() }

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
        destination == MainDestination.MIM && mim.geriVar -> { { mim.geriTusu() } }
        // MİM'den çıkış: iki kez geri kaydırma (alt çubuk MİM'de gizli olduğundan yanlışlıkla çıkılmasın).
        destination == MainDestination.MIM -> { {
            val simdi = android.os.SystemClock.uptimeMillis()
            if (simdi - mim.cikisDenemesi < 2_000L) {
                mim.cikisDenemesi = 0L
                current = MainDestination.START.route
            } else {
                mim.cikisDenemesi = simdi
                android.widget.Toast.makeText(context, "Çıkmak için bir kez daha kaydır", android.widget.Toast.LENGTH_SHORT).show()
            }
        } }
        destination == MainDestination.KUTUPHANE && kutuphane.duzenle != null && Kitaplar.kitap(kutuphane.duzenle!!) != null -> { { kutuphane.duzenle = null } }
        destination == MainDestination.KUTUPHANE && kutuphane.arsivAcik -> { { kutuphane.arsivAcik = false } }
        destination == MainDestination.KUTUPHANE && kutuphane.islemAcik -> { { kutuphane.islemAcik = false } }
        destination == MainDestination.KUTUPHANE && kutuphane.ayarAcik -> { { kutuphane.ayarAcik = false } }
        destination == MainDestination.KUTUPHANE && kutuphane.dal != null -> { { kutuphane.dal = null } }
        destination == MainDestination.ARASTIR && ara.gonderildi -> { { ara.kapat() } }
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
    // MİM sekmesinde alt çubuk gizlidir; çıkış iki kez geri kaydırmayla.
    val mimde = destination == MainDestination.MIM
    val dockVisible = !keyboardOpen && !araSonucu && !mimde

    CompositionLocalProvider(
        LocalMehazGlass provides glass,
        // Menü › Görünüm › Hareket azaltma (Görev 4.5): Sistem ise telefonun ayarı izlenir.
        LocalMehazReducedMotion provides ArayuzAyari.hareket.azalt(rememberReducedMotion()),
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
                            MainDestination.MIM -> MimScreen(padding = noDockPadding, state = mim, onCikis = { current = MainDestination.START.route })
                            MainDestination.ARASTIR -> AraScreen(
                                padding = if (araSonucu) noDockPadding else contentPadding,
                                state = ara,
                                onOpenOptions = { openPanel(Panel.AraSecenekleri) },
                                panelAcik = panelOpen,
                                // Sonuç okuyucuda o sayfada, eşleşmeler boyalı açılır; geri ile sonuçlara dönülür.
                                onOpenBulgu = { kitap, sayfa, terimler -> OkuyucuActivity.ac(context, kitap, sayfa, terimler) },
                                // Görev 6.5c: "Mim'e sor": yeni Tahkik sohbeti, aranan ifade yazma kutusunda.
                                onMimeSor = { ifade ->
                                    mim.sohbeteDon()
                                    mim.sohbet.yeni()
                                    mim.sohbet.asistan = Asistan.MIM
                                    mim.sohbet.kip = MimKip.TAHKIK
                                    mim.sohbet.girdi = ifade
                                    current = MainDestination.MIM.route
                                },
                            )
                            MainDestination.KUTUPHANE -> KutuphaneScreen(
                                padding = contentPadding,
                                state = kutuphane,
                                onOpenFilter = { openPanel(Panel.KutuphaneFiltre) },
                                onOpenSort = { openPanel(Panel.KutuphaneSira) },
                                liste = Kitaplar.liste,
                                onOpenKitap = { openPanel(Panel.Kitap(it)) },
                                onOku = okuyucuyuAc,
                                onKitapEkle = { kutuphane.ayarAcik = true },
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
                                onOpenDefterKaydi = { k ->
                                    // Kitap kütüphaneden kalktıysa okuyucu açılamaz; kayıt yine Defterim'de durur.
                                    if (k.kitapAdi == null) {
                                        android.widget.Toast.makeText(context, "Bu kitap artık kütüphanede yok.", android.widget.Toast.LENGTH_LONG).show()
                                    } else {
                                        // Görev 4.1: tam yere: vurgu/nota kaydırılır, pasajda arama terimleri boyanır.
                                        OkuyucuActivity.ac(
                                            context,
                                            k.kitapId,
                                            k.sayfa,
                                            aramaTerimleri = k.terimler.takeIf { k.tur == tr.mehaz.app.core.database.kitap.Defter.Tur.PASAJ },
                                            defterden = true,
                                            vurguId = k.id.takeIf { k.tur == tr.mehaz.app.core.database.kitap.Defter.Tur.VURGU },
                                        )
                                    }
                                },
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
                        // K33: alt çubukta yalnız simgeler (kullanıcı onayı 0.11.2).
                        showLabels = false,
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
                    PanelIcerigi(panel, ara, kutuphane, onClose = { panelOpen = false }, onOku = okuyucuyuAc)
                }

                // İlk açılış (Görev 4.5): her şeyin üstünde; geri tuşu "Atla" gibidir.
                if (ilkAcilis) {
                    BackHandler { onIlkAcilisBitti() }
                    IlkAcilisEkrani(
                        theme = theme,
                        onThemeChange = onThemeChange,
                        onAtla = onIlkAcilisBitti,
                        onKitapEkle = {
                            onIlkAcilisBitti()
                            kutuphane.ayarAcik = true
                            current = MainDestination.KUTUPHANE.route
                        },
                    )
                }
            }
        }
    }
}
