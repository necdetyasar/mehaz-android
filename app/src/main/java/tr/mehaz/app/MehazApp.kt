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

    val kutuphane = remember { KutuphaneState() }
    val menu = remember { MenuState() }
    val mim = remember { MimState() }
    // Ayarlar › Mim sayfaları ayrı bir yığında (K60); Araştır'daki "Modeller ›" buraya getirir.
    val mimAyar = remember { MimState() }
    val ayaraGit: (MimSayfa) -> Unit = { s ->
        menu.sifirla()
        mimAyar.dogrudan(s)
        current = MainDestination.AYARLAR.route
    }

    // Okuyucudaki "Kitapta ara" (Görev 3.2; K59): Araştır › Bul bu kitapla açılır.
    val kitaptaAra = OkuyucuActivity.kitaptaAra
    LaunchedEffect(kitaptaAra) {
        if (kitaptaAra != null) {
            ara.kitaptaAra(kitaptaAra)
            mim.sohbeteDon()
            mim.sohbet.yeni()
            mim.sohbet.kip = MimKip.BUL
            mim.sohbet.acilisAtla = true
            current = MainDestination.ARASTIR.route
            OkuyucuActivity.kitaptaAra = null
        }
    }

    // K60 yeni düzen temizliği: bu sürümün ilk açılışında bir kez, onayla.
    var temizlikSayisi by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(ilkAcilis) {
        if (YeniDuzen.bitti(context)) return@LaunchedEffect
        // Veritabanı okunamadıysa (null) işaret konmaz; bir sonraki açılışta yeniden bakılır.
        val n = YeniDuzen.sohbetSayisi(context) ?: return@LaunchedEffect
        if (n == 0 && !YeniDuzen.aramaGecmisiVar(context)) YeniDuzen.bitir(context) else if (!ilkAcilis) temizlikSayisi = n
    }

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

    // Geri tuşu: panel > sekme içi alt sayfa > Araştır'a dönüş > (Araştır kökünde) iki kez kaydırınca çıkış.
    // K60: her ayar sayfasında geri hareketi sol üstteki yuvarlak okla aynıdır (bir önceki sayfa).
    val subpageBack: (() -> Unit)? = when {
        destination == MainDestination.AYARLAR && mimAyar.sayfa != null -> { { mimAyar.geri() } }
        destination == MainDestination.AYARLAR && menu.sayfa != null -> { { menu.geri() } }
        destination == MainDestination.ARASTIR && mim.geriVar -> { { mim.geriTusu() } }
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
            if (simdi - mim.cikisDenemesi < 2_000L) {
                mim.cikisDenemesi = 0L
                etkinlik?.finish()
            } else {
                mim.cikisDenemesi = simdi
                android.widget.Toast.makeText(context, "Çıkmak için bir kez daha kaydır", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // K60: alt çubuk her sekmede; klavye açıkken ve Araştır'ın çekmecesi açıkken gizlenir. Okuyucu ayrı ekrandır (tam ekran).
    val dockVisible = !keyboardOpen && !(destination == MainDestination.ARASTIR && mim.cekmeceAcik)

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
                            MainDestination.ARASTIR -> MimScreen(
                                padding = contentPadding,
                                state = mim,
                                altBosluk = if (dockVisible) ALT_CUBUK else 0.dp,
                                onPanel = openPanel,
                                onAyar = ayaraGit,
                                // Bul sonucu okuyucuda o sayfada, eşleşmeler boyalı açılır; geri ile sonuçlara dönülür.
                                onOpenBulgu = { kitap, sayfa, terimler -> OkuyucuActivity.ac(context, kitap, sayfa, terimler) },
                            )
                            MainDestination.KUTUPHANE -> KutuphaneScreen(
                                padding = contentPadding,
                                state = kutuphane,
                                onOpenFilter = { openPanel(Panel.KutuphaneFiltre) },
                                onOpenSort = { openPanel(Panel.KutuphaneSira) },
                                liste = Kitaplar.liste,
                                onOpenKitap = { openPanel(Panel.Kitap(it)) },
                                onOku = okuyucuyuAc,
                                // K60: boş Kütüphane'deki "Kitap ekle" Ayarlar › Kütüphane'yi açar.
                                onKitapEkle = {
                                    mimAyar.yiginiBosalt()
                                    menu.sifirla(); menu.git(MenuSayfa.KUTUPHANE)
                                    current = MainDestination.AYARLAR.route
                                },
                            )
                            MainDestination.DEFTERIM -> DefterimScreen(
                                padding = contentPadding,
                                state = menu,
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
                            MainDestination.AYARLAR -> MenuScreen(
                                padding = contentPadding,
                                state = menu,
                                mimAyar = mimAyar,
                                theme = theme,
                                onThemeChange = onThemeChange,
                                glassUserEnabled = glassUserEnabled,
                                onGlassUserEnabledChange = onGlassUserEnabledChange,
                                glassExplanation = GlassPolicy.explanation(blocker),
                                versionText = versionText,
                                onOpenLicense = { openPanel(Panel.Lisans(it)) },
                                onOku = okuyucuyuAc,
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
                                mimAyar.yiginiBosalt()
                            }
                            current = it.route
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

                temizlikSayisi?.let { n ->
                    YeniDuzenPenceresi(
                        sohbetSayisi = n,
                        onSil = {
                            temizlikSayisi = null
                            tr.mehaz.app.mim.MimSohbet.hepsiniSil(context) { silinen ->
                                if (silinen >= 0) {
                                    AramaGecmisi.sil(context)
                                    YeniDuzen.bitir(context)
                                    android.widget.Toast.makeText(context, "Eski sohbetler silindi ($silinen). Kitapların ve Defterim yerinde.", android.widget.Toast.LENGTH_LONG).show()
                                } else {
                                    android.widget.Toast.makeText(context, "Sohbetler silinemedi; uygulama yeniden açılınca yine sorulur.", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onYedek = {
                            temizlikSayisi = null
                            mimAyar.yiginiBosalt()
                            menu.sifirla()
                            menu.git(MenuSayfa.YEDEK)
                            current = MainDestination.AYARLAR.route
                        },
                        onSonra = { temizlikSayisi = null },
                    )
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
                            mimAyar.yiginiBosalt()
                            menu.sifirla()
                            menu.git(MenuSayfa.KUTUPHANE)
                            current = MainDestination.AYARLAR.route
                        },
                    )
                }
            }
        }
    }
}
