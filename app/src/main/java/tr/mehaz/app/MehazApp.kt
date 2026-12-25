package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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

    val kutuphane = remember { KutuphaneState() }
    val menu = remember { MenuState() }
    // Araştır kökünde iki kez geri: çıkış (son denemenin zamanı).
    var cikisDenemesi by remember { mutableStateOf(0L) }

    // Okuyucudaki "Kitapta ara" (Görev 3.2; K59): Araştır › Bul bu kitapla açılır.
    val kitaptaAra = OkuyucuActivity.kitaptaAra
    LaunchedEffect(kitaptaAra) {
        if (kitaptaAra != null) {
            ara.kitaptaAra(kitaptaAra)
            current = MainDestination.ARASTIR.route
            OkuyucuActivity.kitaptaAra = null
        }
    }

    // Ayar sayfasına götüren düğmeler (3.3.1, K86): "Ayarlar › …" diye yazıyla tarif edilmez.
    val ayarAc: (MenuSayfa) -> Unit = {
        menu.sifirla(); menu.git(it)
        current = MainDestination.AYARLAR.route
    }

    // Paylaşılan dosya ya da "kitap eklendi" bildirimi: Kütüphane açılır; ekleme satırı üsttedir (3.3.1, K86).
    val kitapEkleAc = MainActivity.kitapEkleAc
    LaunchedEffect(kitapEkleAc) {
        if (kitapEkleAc) {
            MainActivity.kitapEkleAc = false
            kutuphane.koke()
            current = MainDestination.KUTUPHANE.route
        }
    }

    // Ezber hatırlatmasına dokununca Defterim › Ezber defteri (3.3.2, K87).
    val ezberAc = MainActivity.ezberAc
    LaunchedEffect(ezberAc) {
        if (ezberAc) {
            MainActivity.ezberAc = false
            menu.ezber.ac()
            current = MainDestination.DEFTERIM.route
        }
    }

    // Okuyucudaki "Modeller" düğmesi ve ana ekran aracındaki kitap (3.6.0, K93).
    val modellerAc = MainActivity.modellerAc
    LaunchedEffect(modellerAc) {
        if (modellerAc) {
            MainActivity.modellerAc = false
            ayarAc(MenuSayfa.MODELLER)
        }
    }
    val kitapAc = MainActivity.kitapAc
    LaunchedEffect(kitapAc) {
        if (kitapAc != null) {
            MainActivity.kitapAc = null
            okuyucuyuAc(kitapAc)
        }
    }

    val mimAc = MainActivity.mimAc
    LaunchedEffect(mimAc) {
        if (mimAc) {
            MainActivity.mimAc = false
            tr.mehaz.app.mim.KonusServisi.yeni()
            ara.konus = KonusSayfasi.SOHBET
            current = MainDestination.ARASTIR.route
        }
    }

    val blocker = GlassPolicy.blocker(
        userEnabled = glassUserEnabled,
        powerSave = rememberPowerSaveMode(),
        thermalStatus = rememberThermalStatus(),
    )
    tr.mehaz.app.ses.SesBekcisi()
    val glass = rememberMehazGlassState(enabled = blocker == GlassBlocker.NONE)

    // Panel kapanırken (kayma animasyonu boyunca) son içerik görünmeye devam eder.
    var panel by remember { mutableStateOf<Panel>(Panel.AraSecenekleri) }
    var panelOpen by remember { mutableStateOf(false) }
    val openPanel: (Panel) -> Unit = {
        panel = it
        panelOpen = true
    }

    // Geri tuşu: panel > sekme içi alt sayfa > Araştır'a dönüş > (Araştır kökünde) iki kez kaydırınca çıkış.
    // K60: her ayar sayfasında geri hareketi sol üstteki yuvarlak okla aynıdır (bir önceki sayfa).
    val subpageBack: (() -> Unit)? = when {
        destination == MainDestination.AYARLAR && menu.sayfa != null -> { { menu.geri() } }
        // 3.3.0 (K84): Mim'de geri önce konuşmaya, sonra Araştır'a döner.
        destination == MainDestination.ARASTIR && ara.konus != null -> { { ara.konus = if (ara.konus == KonusSayfasi.SOHBET) null else KonusSayfasi.SOHBET } }
        // 2.0.0 (K69): Araştır'da geri, açık sonuçları kapatır (kutudaki yazı kalır).
        destination == MainDestination.ARASTIR && ara.gonderildi -> { { ara.kapat() } }
        destination == MainDestination.DEFTERIM && menu.ezber.sayfa != null -> { { menu.ezber.geri() } }
        destination == MainDestination.KUTUPHANE && kutuphane.ekleAcik -> { { kutuphane.ekleAcik = false } }
        destination == MainDestination.KUTUPHANE && kutuphane.samileAcik -> { { if (kutuphane.samile.kitap != null) kutuphane.samile.kitap = null else kutuphane.samileAcik = false } }
        destination == MainDestination.KUTUPHANE && kutuphane.duzenle != null && Kitaplar.kitap(kutuphane.duzenle!!) != null -> { { kutuphane.duzenle = null } }
        destination == MainDestination.KUTUPHANE && kutuphane.arsivAcik -> { { kutuphane.arsivAcik = false } }
        destination == MainDestination.KUTUPHANE && kutuphane.dal != null -> { { kutuphane.dal = null } }
        else -> null
    }
    val etkinlik = androidx.activity.compose.LocalActivity.current
    BackHandler(enabled = panelOpen) { panelOpen = false }
    BackHandler(enabled = !panelOpen && subpageBack != null) { subpageBack?.invoke() }
    BackHandler(enabled = !panelOpen && subpageBack == null) {
        // K60: Ayarlar'ın kökünde geri sekme değiştirmez; Araştır kökündeki gibi iki kez kaydırınca çıkılır.
        if (destination != MainDestination.START && destination != MainDestination.AYARLAR) {
            current = MainDestination.START.route
        } else {
            // K60: Araştır kökünde iki kez geri kaydırınca uygulamadan çıkılır.
            val simdi = android.os.SystemClock.uptimeMillis()
            if (simdi - cikisDenemesi < 2_000L) {
                cikisDenemesi = 0L
                etkinlik?.finish()
            } else {
                cikisDenemesi = simdi
                android.widget.Toast.makeText(context, "Çıkmak için bir kez daha kaydır", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // K60: alt çubuk her sekmede; klavye açıkken ve Araştır'ın çekmecesi açıkken gizlenir. Okuyucu ayrı ekrandır (tam ekran).
    // K70: Araştır'da sonuçlar açıkken de alt çubuk gizlenir (kutu üstte, geri oku solunda).
    val dockVisible = !keyboardOpen && !(destination == MainDestination.ARASTIR && (ara.gonderildi || ara.konus != null))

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
                    bottom = nav.calculateBottomPadding() + ALT_CUBUK + edge,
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
                            MainDestination.ARASTIR -> if (ara.konus != null) KonusEkrani(
                                padding = contentPadding,
                                ara = ara,
                                onSecenekler = { openPanel(Panel.AraSecenekleri) },
                                onModeller = {
                                    ara.konus = null
                                    ayarAc(MenuSayfa.MODELLER)
                                },
                                onDeftereIsle = {
                                    ara.konus = null
                                    menu.ezber.ac(); menu.ezber.git(EzberSayfasi.Degerlendir(it))
                                    current = MainDestination.DEFTERIM.route
                                },
                                onEzber = {
                                    ara.konus = null
                                    menu.ezber.ac()
                                    current = MainDestination.DEFTERIM.route
                                },
                            ) else AramaEkrani(
                                padding = contentPadding,
                                ara = ara,
                                altBosluk = if (dockVisible) ALT_CUBUK else 0.dp,
                                panelAcik = panelOpen,
                                onSecenekler = { openPanel(Panel.AraSecenekleri) },
                                // Sonuç okuyucuda o sayfada, eşleşmeler boyalı açılır; geri ile sonuçlara dönülür.
                                onOpenBulgu = { kitap, sayfa, terimler -> OkuyucuActivity.ac(context, kitap, sayfa, terimler) },
                                onAramaAyari = { ayarAc(MenuSayfa.ARAMA) },
                                onModeller = { ayarAc(MenuSayfa.MODELLER) },
                            )
                            MainDestination.KUTUPHANE -> KutuphaneScreen(
                                padding = contentPadding,
                                state = kutuphane,
                                onOpenFilter = { openPanel(Panel.KutuphaneFiltre) },
                                liste = Kitaplar.liste,
                                onOpenKitap = { openPanel(Panel.Kitap(it)) },
                                onOku = okuyucuyuAc,
                            )
                            MainDestination.DEFTERIM -> DefterimScreen(
                                padding = contentPadding,
                                state = menu,
                                onYedek = { ayarAc(MenuSayfa.YEDEKLEME) },
                                onBildirimler = { ayarAc(MenuSayfa.BILDIRIMLER) },
                                onModeller = { ayarAc(MenuSayfa.MODELLER) },
                                onOpenDefterKaydi = { k ->
                                    // Kitap kütüphaneden kalktıysa okuyucu açılamaz; kayıt yine Defterim'de durur.
                                    if (k.kitapAdi == null) {
                                        android.widget.Toast.makeText(context, "Kitap kütüphanede yok", android.widget.Toast.LENGTH_LONG).show()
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
                            MainDestination.AYARLAR -> MenuScreen(
                                padding = contentPadding,
                                state = menu,
                                theme = theme,
                                onThemeChange = onThemeChange,
                                glassUserEnabled = glassUserEnabled,
                                onGlassUserEnabledChange = onGlassUserEnabledChange,
                                glassExplanation = GlassPolicy.explanation(blocker),
                                versionText = versionText,
                                onOpenLicense = { openPanel(Panel.Lisans(it)) },
                            )
                        }
                    }
                }

                // K60: düz alt çubuk; klavye açıkken gizlenir.
                AnimatedVisibility(
                    visible = dockVisible,
                    enter = fadeIn(fadeSpec),
                    exit = fadeOut(fadeSpec),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    AltCubuk(
                        sekmeler = tabs,
                        secili = destination,
                        onSec = {
                            // Ayarlar'a her girişte ana liste açılır (alt sayfada kalınmaz). Diğer sekmeler yerini korur.
                            if (it == MainDestination.AYARLAR) {
                                menu.sifirla()
                            }
                            current = it.route
                        },
                    )
                }

                // Kütüphane'deki + menüsü açıkken arka kararır (3.3.1, K86); menünün kendisi üsttedir.
                AnimatedVisibility(visible = destination == MainDestination.KUTUPHANE && kutuphane.ekleMenusu, enter = fadeIn(fadeSpec), exit = fadeOut(fadeSpec)) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f)))
                }

                MehazGlassPanel(
                    visible = panelOpen,
                    onDismiss = { panelOpen = false },
                    title = panel.title,
                ) {
                    PanelIcerigi(panel, ara, kutuphane, onClose = { panelOpen = false }, onOku = okuyucuyuAc)
                }
            }
        }
    }
}
