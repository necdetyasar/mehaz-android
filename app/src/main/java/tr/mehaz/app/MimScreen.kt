package tr.mehaz.app

import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.delay
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.clip
import tr.mehaz.app.mim.MimMarkdown
import tr.mehaz.app.mim.SabitCevap
import androidx.compose.ui.text.AnnotatedString
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.mim.MimSohbet
import tr.mehaz.app.mim.ArapcaArac
import tr.mehaz.app.mim.Tahkik
import tr.mehaz.app.okuyucu.OkuyucuActivity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Image
import tr.mehaz.app.model.merkez.BellekPlanlayici
import tr.mehaz.app.model.merkez.ModelMerkezi
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * Araştır sekmesi (K59, K60; 1.19.0): Mim'in sohbet ekranı. + menüsünde Me'haz › Bul ve Mim › Sor · Sohbet · Vird.
 * Bul kütüphanede arar (sohbet açmaz, geçmiş tutmaz); Sor kanıtla cevaplar; Sohbet modelle konuşur; Vird önizlemedir.
 * Mim'in ayar sayfaları ([MimSayfa]) Ayarlar sekmesinde açılır ([MimAyarlari]).
 */
enum class MimSayfa { AYARLAR, MIM_AYAR, VIRD, MODELLER, ANLAM_MODEL, MODEL_DENEMESI, DEFTER, HATIRLATMA, HAFIZA }

/**
 * Sohbet ekranının yerel durumu: seçili kip ve yazma kutusu. Mesajlar, geçmiş ve cevap [MimSohbet]'tedir
 * (gerçek sohbet, `library.db`'de kayıtlı; Görev 6.5a).
 */
@Stable
class SohbetDurumu {
    var kip by mutableStateOf(MimKip.SOHBET)
    /** Kipin iç tanımı (model yuvası, sistem metni, uyarı): Vird ya da Mim. */
    val etkinAsistan: Asistan get() = Asistan.kipin(kip)
    /** Okuyucudaki "Kitapta ara" Bul'u seçti: girişte açılış kipi uygulanmaz. */
    var acilisAtla = false
    var girdi by mutableStateOf("")
    /** "Düzenle" ile kutuya alınan kendi mesajın; gönderilince o mesaj ve sonrası yenisiyle değişir (onaylı). */
    var duzenlenen by mutableStateOf<SohbetGecmisi.Mesaj?>(null)

    /** Ekranda sohbet yok (boş Mim ekranı). */
    val bos: Boolean get() = MimSohbet.acikSohbet == null && MimSohbet.mesajlar.isEmpty() && !MimSohbet.bekleniyor

    fun yeni() {
        MimSohbet.yeni()
        girdi = ""
        duzenlenen = null
    }
}

@Stable
class MimState {
    private val yigin = mutableStateListOf<MimSayfa>()
    val sayfa: MimSayfa? get() = yigin.lastOrNull()
    val sohbet = SohbetDurumu()
    var cekmeceAcik by mutableStateOf(false)
    var kipMenusuAcik by mutableStateOf(false)
    /** Menü (çekmece) ya da + menüsü açılırken klavye açıktı: sohbete dönünce kendiliğinden yeniden açılır. */
    var klavyeGeriAcilsin by mutableStateOf(false)

    // Örnek etkileşimler: yalnız bu oturumda, bellekte.
    val yapilanlar = mutableStateListOf<Int>()
    val silinenHafiza = mutableStateListOf<String>()
    var defterGorunum by mutableStateOf("Sure")
    var acikModel by mutableStateOf(-1)
    var dinliyor by mutableStateOf(false)
    /** Araştır kökünde uygulamadan çıkış için ilk geri kaydırmanın zamanı (iki kez kaydırınca çıkılır). */
    var cikisDenemesi = 0L
    /**
     * Araştır'daki örnekte sayfa açılmaz; ayar sayfası istenince (ör. "Modeller ›") Ayarlar sekmesine gidilir (K60).
     * Ayarlar'daki örnekte null'dır; sayfalar yığına girer.
     */
    var ayarlaraGit: ((MimSayfa) -> Unit)? = null

    fun git(s: MimSayfa) {
        cekmeceAcik = false
        kipMenusuAcik = false
        ayarlaraGit?.let { it(s); return }
        if (sayfa != s) yigin.add(s)
    }

    /** Bir geri (önceki sayfa). */
    fun geri() {
        if (yigin.isNotEmpty()) yigin.removeAt(yigin.lastIndex)
    }

    /**
     * Ayarlar sekmesinden bir sayfaya doğrudan. [kokle]: altına Mim ayarlarının kökü konur (geri önce oraya döner);
     * false ise geri, sayfayı açan Ayarlar sayfasına döner (ör. Kütüphane › Anlam dizini).
     */
    fun dogrudan(s: MimSayfa, kokle: Boolean = true) {
        yigin.clear()
        if (kokle && s != MimSayfa.AYARLAR) yigin.add(MimSayfa.AYARLAR)
        yigin.add(s)
    }

    /** Ayarlar'a her girişte Mim sayfaları kapanır. */
    fun yiginiBosalt() = yigin.clear()

    /** Sekmeden çıkınca: menüler ve açık sohbet kapanır, Bul sonuçları bırakılır; dönüşte son sohbet açılır (1.22.0). */
    fun sifirla(context: android.content.Context) {
        yigin.clear()
        cekmeceAcik = false
        kipMenusuAcik = false
        klavyeGeriAcilsin = false
        dinliyor = false
        sohbet.kip = MimSohbet.acilisKipi
        AraState.SUREC.kapat()
        MimSohbet.ekrandanCik(context)
    }

    /** Sohbet ekranına doğrudan dön (çekmece açılmaz). */
    fun sohbeteDon() {
        yigin.clear()
        cekmeceAcik = false
    }

    /** Ekranda Bul sonuçları var. */
    val bulSonucu: Boolean get() = sohbet.kip == MimKip.BUL && AraState.SUREC.gonderildi

    /** Geri tuşu: çekmece > kip menüsü > alt sayfa > Bul sonuçları > sohbet. İş yapıldıysa true. */
    fun geriTusu(): Boolean = when {
        // Sohbetten geri ile açılan menüde bir geri daha: menü kapanır, boş Mim ekranına dönülür.
        cekmeceAcik -> { cekmeceAcik = false; if (!sohbet.bos) sohbet.yeni(); true }
        kipMenusuAcik -> { kipMenusuAcik = false; true }
        sayfa != null -> { geri(); true }
        bulSonucu -> { AraState.SUREC.kapat(); true }
        !sohbet.bos -> { cekmeceAcik = true; true }
        else -> false
    }

    val geriVar: Boolean get() = cekmeceAcik || kipMenusuAcik || sayfa != null || bulSonucu || !sohbet.bos
}

/**
 * Araştır sekmesi. [altBosluk]: alt çubuk görünürken yazma kutusunun altında bırakılan pay. [onPanel]: Bul'un
 * arama seçenekleri ve Sor'un kapsamı cam panelde açılır. [onAyar]: ayar sayfası Ayarlar sekmesinde açılır.
 */
@Composable
fun MimScreen(
    padding: PaddingValues,
    state: MimState,
    altBosluk: androidx.compose.ui.unit.Dp,
    onPanel: (Panel) -> Unit,
    onAyar: (MimSayfa) -> Unit,
    onOpenBulgu: (kitap: String, sayfaNo: Int, terimler: List<String>) -> Unit,
) {
    state.ayarlaraGit = onAyar
    // Sekmeden çıkınca ekran kapanır; dönüşte yazılan ya da son açık sohbet geri açılır (1.22.0, kullanıcı; 1.14.1'deki
    // "boş giriş ekranı" kalktı). Yazılmakta olan cevap arka planda (MimHizmeti bildirimiyle) bitip kaydedilir.
    // Ekran yalnız yeniden kuruluyorsa (ör. döndürme, karanlık mod) sıfırlanmaz.
    val etkinlik = androidx.activity.compose.LocalActivity.current
    val baglam = LocalContext.current.applicationContext
    DisposableEffect(Unit) { onDispose { if (etkinlik?.isChangingConfigurations != true) state.sifirla(baglam) } }
    SohbetEkrani(padding, state, altBosluk, onPanel, onOpenBulgu)
}

/** Ayarlar › Mim ve alt sayfaları (K60): ayrı bir [MimState] yığını; kökten geri Ayarlar'a döner. */
@Composable
fun MimAyarlari(padding: PaddingValues, state: MimState) {
    when (state.sayfa) {
        null -> Unit
        MimSayfa.AYARLAR -> ScreenColumn(padding) { AyarlarSayfasi(state) }
        MimSayfa.MIM_AYAR -> ScreenColumn(padding) { MimAyarSayfasi(state) }
        MimSayfa.VIRD -> ScreenColumn(padding) { VirdSayfasi(state) }
        MimSayfa.MODELLER -> ScreenColumn(padding) { ModelSayfasi(state, ModelBolumu.MIM_VIRD) }
        MimSayfa.ANLAM_MODEL -> ScreenColumn(padding) { ModelSayfasi(state, ModelBolumu.ANLAM) }
        MimSayfa.MODEL_DENEMESI -> ScreenColumn(padding) { ModelDenemeSayfasi(onBack = { state.geri() }) }
        MimSayfa.DEFTER -> ScreenColumn(padding) { DefterSayfasi(state) }
        MimSayfa.HATIRLATMA -> ScreenColumn(padding) { HatirlatmaSayfasi(state) }
        MimSayfa.HAFIZA -> ScreenColumn(padding) { HafizaSayfasi(state) }
    }
}

/** Beyaz yuvarlak simge düğmesi (sol üst menü, Kütüphane ⚙). */
@Composable
fun YuvarlakDugme(@androidx.annotation.DrawableRes icon: Int, aciklama: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        // 1.7.0: 52 → 44dp (kullanıcı: çember büyük). Dokunma alanı 48dp'nin altına düşmesin diye dışta boşluk.
        modifier = Modifier.padding(2.dp).size(44.dp).clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = aciklama, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
}

// ───────────────────────── Sohbet ekranı (MİM + Vird) ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SohbetEkrani(
    padding: PaddingValues,
    state: MimState,
    altBosluk: androidx.compose.ui.unit.Dp,
    onPanel: (Panel) -> Unit,
    onOpenBulgu: (String, Int, List<String>) -> Unit,
) {
    val context = LocalContext.current
    val s = state.sohbet
    val ara = AraState.SUREC
    val vird = s.kip == MimKip.VIRD
    // Gönderince ve boş yere dokununca klavye kapanır; yazma alanına dokununca yeniden açılır.
    val klavye = LocalSoftwareKeyboardController.current
    val odak = LocalFocusManager.current
    // Kutuya basınca (yazmadan önce) genişleyip yukarı kayar; gönderince klavye kapanır.
    var odakli by remember { mutableStateOf(false) }
    val odakIstegi = remember { FocusRequester() }
    val imeAcik = WindowInsets.isImeVisible
    // Menü (çekmece) ya da + menüsü açılınca klavye gizlenir; açıktıysa hatırlanır. Bunlar hangi yoldan
    // kapanırsa kapansın (seçim, dışarı dokunma, geri, alt sayfadan dönüş) sohbete gelince yazma kutusuna
    // odak verilir ve klavye kutuya basmadan yeniden açılır.
    val ortuAcik = state.kipMenusuAcik || state.cekmeceAcik
    val guncelOdak by rememberUpdatedState(odakli)
    val guncelIme by rememberUpdatedState(imeAcik)
    val klavyeyiSakla = {
        if (guncelOdak || guncelIme) state.klavyeGeriAcilsin = true
        odak.clearFocus()
        klavye?.hide()
    }
    LaunchedEffect(ortuAcik) {
        if (ortuAcik) {
            klavyeyiSakla()
        } else if (state.klavyeGeriAcilsin) {
            state.klavyeGeriAcilsin = false
            withFrameNanos { }
            runCatching { odakIstegi.requestFocus() }
            klavye?.show()
        }
    }
    // Menü klavye açıkken açıldıysa düzen (genişlik, ortalama) menü kapanana dek odaklı gibi kalır.
    val odakTutuluyor = odakli || (state.kipMenusuAcik && state.klavyeGeriAcilsin)
    var kokKonumu by remember { mutableStateOf(Offset.Zero) }
    var kutuSiniri by remember { mutableStateOf<Rect?>(null) }
    val klavyeyiKapat = {
        klavye?.hide()
        odak.clearFocus()
    }

    LaunchedEffect(Unit) {
        MimSohbet.yenile(context)
        // Açılış kipi (6.5c): boş girişte seçilir; açık sohbet, yazılmış metin ya da "Kitapta ara" varsa dokunulmaz.
        if (!s.acilisAtla && MimSohbet.acikSohbet == null && s.girdi.isEmpty()) {
            s.kip = MimSohbet.acilisKipi
            // 1.22.0: dönüşte yazılan ya da son açık sohbet geri gelir (boş ekran "silindi" sanılıyordu).
            MimSohbet.donulecekSohbet(context)?.let { MimSohbet.ac(context, it) }
        }
        s.acilisAtla = false
    }
    // K59: Bul ve Sor aynı Kapsam ve Süzgeç'i kullanır (yazma kutusunun altındaki hap ve + menüsü).
    val kapsamOzeti = when (s.kip) {
        MimKip.BUL -> ara.ozet
        MimKip.SOR -> ara.kapsamYazisi
        else -> null
    }
    val kapsamaGit = {
        klavyeyiSakla()
        state.kipMenusuAcik = false
        onPanel(if (s.kip == MimKip.BUL) Panel.AraSecenekleri else Panel.SorKapsami)
    }
    val kaydirma = rememberScrollState()
    val mesajlar = MimSohbet.mesajlar
    val bekleniyor = MimSohbet.bekleniyor
    // Claude gibi (1.14.2 öncesi düzeltme, kullanıcı): gönderilen soru ekranın en üstüne gelir, cevap aşağı doğru
    // akar; eski mesajlar yukarıda kalır. Cevap kutuya ulaşınca ekran kendiliğinden kayar (1.15.1, aşağıda).
    var gorunumYuksekligi by remember { mutableIntStateOf(0) }
    var sonTurY by remember { mutableIntStateOf(0) }
    var sabitleIstendi by remember { mutableStateOf(false) }
    val sonBen = mesajlar.indexOfLast { it.rol == SohbetGecmisi.Rol.BEN }
    val sonBenId = mesajlar.getOrNull(sonBen)?.id
    LaunchedEffect(sonBenId) {
        if (!sabitleIstendi || sonBenId == null) return@LaunchedEffect
        sabitleIstendi = false
        withFrameNanos { }
        withFrameNanos { }
        kaydirma.animateScrollTo(sonTurY)
        // Klavye kapanırken görünüm büyür; yer bir kez daha düzeltilir (kullanıcı bu arada kaydırmadıysa).
        val yer = kaydirma.value
        delay(350)
        if (kaydirma.value == yer && !kaydirma.isScrollInProgress) kaydirma.animateScrollTo(sonTurY)
    }
    // 1.15.1 (kullanıcı): cevap yazılırken metin alttaki yazma kutusuna ulaşınca ekran kendiliğinden kayar. Kullanıcı
    // yukarı kaydırırsa takip bırakılır; en alta dönünce yeniden başlar. Soru önce en üste sabitlenir (yukarıda).
    val takipPayi = with(LocalDensity.current) { 48.dp.toPx() }
    LaunchedEffect(kaydirma) {
        var oncekiMax = kaydirma.maxValue
        snapshotFlow { kaydirma.maxValue }.collect { yeniMax ->
            val alttaydi = kaydirma.value >= oncekiMax - takipPayi
            if (MimSohbet.bekleniyor && alttaydi && yeniMax > kaydirma.value && !kaydirma.isScrollInProgress && !sabitleIstendi) {
                // Araya başka kaydırma girerse iptal edilir; takip sürsün diye toplayıcı düşmez.
                try { kaydirma.scrollTo(yeniMax) } catch (_: kotlinx.coroutines.CancellationException) { }
            }
            oncekiMax = yeniMax
        }
    }
    // Soru kaydedilemeden iş bittiyse (model yok, hata) bekleyen sabitleme isteği düşer.
    LaunchedEffect(MimSohbet.mesgul) {
        if (MimSohbet.mesgul) return@LaunchedEffect
        // Sabit cevapta iş ile kayıt aynı anda biter: sabitleme önce çalışsın diye birkaç kare beklenir.
        repeat(3) { withFrameNanos { } }
        sabitleIstendi = false
    }
    // Geçmiş'ten (ya da "Göster"le) açılan sohbet sonundan gösterilir.
    LaunchedEffect(MimSohbet.acilma) {
        if (MimSohbet.acilma == 0) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        kaydirma.scrollTo(kaydirma.maxValue)
    }
    val bos = s.bos
    var duzenlemeOnayi by remember { mutableStateOf(false) }
    // Başka sohbet açılınca yarım kalan düzenleme bırakılır.
    LaunchedEffect(MimSohbet.acikSohbet?.id) {
        s.duzenlenen?.let {
            if (it.sohbetId != MimSohbet.acikSohbet?.id) {
                s.duzenlenen = null
                s.girdi = ""
            }
        }
    }
    val sonId = mesajlar.lastOrNull()?.id
    val mesajCiz: @Composable (SohbetGecmisi.Mesaj) -> Unit = { m ->
        if (m.rol == SohbetGecmisi.Rol.BEN) {
            val cevapsiz = m.id == sonId && !bekleniyor
            BenimMesajim(m, onYenidenSor = if (cevapsiz) ({ MimSohbet.yenidenYaz(context, m) }) else null) { d ->
                s.duzenlenen = d
                s.girdi = d.metin
                runCatching { odakIstegi.requestFocus() }
                klavye?.show()
            }
        } else if (!(bekleniyor && m.id == MimSohbet.yenidenYazilanId)) {
            CevapMesaji(
                m,
                son = m.id == sonId,
                onDevam = { MimSohbet.devamEt(context, m) },
                onYenidenYaz = { MimSohbet.yenidenYaz(context, m) },
            )
        }
    }
    if (duzenlemeOnayi) {
        val d = s.duzenlenen
        val sonra = if (d == null) 0 else mesajlar.count { it.sira > d.sira }
        AlertDialog(
            onDismissRequest = { duzenlemeOnayi = false },
            title = { Text("Mesaj değişsin mi?") },
            text = { Text("Düzenlediğin mesaj ve ardından gelen $sonra mesaj silinir; yeni mesajın gönderilir ve cevabı yeniden yazılır.") },
            confirmButton = {
                TextButton(onClick = {
                    duzenlemeOnayi = false
                    if (d != null && MimSohbet.sor(context, s.girdi, s.kip.kayitAdi, kesSira = d.sira)) {
                        s.girdi = ""
                        s.duzenlenen = null
                        sabitleIstendi = true
                        klavyeyiKapat()
                    }
                }) { Text("Gönder") }
            },
            dismissButton = { TextButton(onClick = { duzenlemeOnayi = false }) { Text("Vazgeç") } },
        )
    }
    // Açılan sohbet (çekmece, "Göster", yeni kayıt) ekranın kipini belirler; yazılan soru o kipe gider (denetim 1.15.0).
    LaunchedEffect(MimSohbet.acikSohbet?.id) {
        MimSohbet.acikSohbet?.let { o ->
            val k = MimKip.kayittan(o.kip).takeIf { it.calisiyor } ?: MimKip.SOHBET
            if (Asistan.kipin(s.kip) != Asistan.kipin(k) || s.kip == MimKip.BUL) s.kip = k
        }
    }
    val gonder: () -> Unit = {
        if (s.kip == MimKip.BUL) {
            // K59, K60: Bul sohbet açmaz ve geçmiş tutmaz; sonuçlar ekranda kalır (okuyucudan dönünce de).
            if (s.girdi.isNotBlank()) {
                if (!s.bos) MimSohbet.yeni()
                s.duzenlenen = null
                ara.sorgu = s.girdi.trim()
                ara.ara(context)
            }
        } else if (!s.kip.calisiyor) {
            Toast.makeText(context, "${s.kip.menuAdi}: ${s.kip.surum.gelirMesaji} Şimdilik Bul, Sor ve Sohbet çalışıyor.", Toast.LENGTH_LONG).show()
        } else if (s.girdi.isNotBlank() && MimSohbet.mesgul && !bekleniyor) {
            // Sekmeden çıkılmışken başlayan cevap arka planda sürüyor (1.14.1): sessiz kalmaz.
            Toast.makeText(context, "Mim önceki cevabı arka planda yazıyor. Üstteki “Göster”le o sohbete dön ya da bitmesini bekle.", Toast.LENGTH_LONG).show()
        } else if (s.girdi.isNotBlank() && !MimSohbet.mesgul) {
            val d = s.duzenlenen
            if (d != null && d.sohbetId == MimSohbet.acikSohbet?.id && mesajlar.any { it.sira > d.sira }) {
                duzenlemeOnayi = true
            } else {
                // Kabul edilmezse (model yok, başka iş sürüyor) yazılan metin kutuda kalır.
                if (MimSohbet.sor(context, s.girdi, s.kip.kayitAdi, kesSira = d?.takeIf { it.sohbetId == MimSohbet.acikSohbet?.id }?.sira)) {
                    s.girdi = ""
                    s.duzenlenen = null
                    sabitleIstendi = true
                }
            }
        }
    }

    // Kutu dışına dokununca / aşağı kaydırınca klavye gizlenir: MainActivity kökünde (KlavyeDokunma.kt).
    // Kutu klavyenin hemen üstünde: MainActivity adjustResize (pencere kaydırılmaz), boşluğu aşağıdaki ime payı verir (1.14.1).
    Box(Modifier.fillMaxSize().onGloballyPositioned { kokKonumu = it.positionInRoot() }) {
        val yon = LocalLayoutDirection.current
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = padding.calculateStartPadding(yon), end = padding.calculateEndPadding(yon), top = padding.calculateTopPadding())
                // Altta klavye açıksa klavye, değilse gezinme çubuğu kadar boşluk (ikisi üst üste sayılmaz; 1.14.1).
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom))
                // K60: klavye kapalıyken alt çubuk görünür; yazma kutusu onun üstünde.
                .padding(bottom = MehazTokens.Space.S.dp + altBosluk),
        ) {
            // Üst şerit: dolu zeminli; mesajlar arkasında kaybolmaz. Sol üst her zaman menü (1.14.1, kullanıcı).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).zIndex(1f),
            ) {
                YuvarlakDugme(MehazIcons.menu, "Menü: sohbetler") { klavyeyiSakla(); state.kipMenusuAcik = false; state.cekmeceAcik = true }
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Text(
                    if (bos || state.bulSonucu) "" else MimSohbet.acikSohbet?.baslik ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (MimSohbet.mesgul && !bekleniyor && MimSohbet.calisanSohbetId != null) {
                    // Arka planda yazılan cevap: dokununca o sohbet açılır, bekleyen cevap ve Durdur geri gelir.
                    TextButton(onClick = { MimSohbet.ac(context, MimSohbet.calisanSohbetId!!) }) {
                        Text("Arka planda yazıyor · Göster", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (!s.kip.calisiyor) OnizlemeEtiketi(s.kip.surum)
            }
            // Boş sohbette logo ve başlık kalan alanın ortasında; yazma kutusu her zaman altta, klavye açıkken
            // klavyenin hemen üstünde (1.14.1, kullanıcı: Claude gibi; eski "kutu ortada" düzeni kalktı).
            if (state.bulSonucu) {
                // Bul (K59): sonuç listesi kendi kaydırmasıyla; sohbet mesajları yerine.
                BulSonuclari(ara, Modifier.weight(1f).fillMaxWidth(), onOpenBulgu)
            } else if (bos) {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // K59, K60: Bul'da Me'haz logosu ve adı; Mim kiplerinde (Sor, Sohbet, Vird) mim logosu ve
                        // kipin çağrısı (kullanıcı isteği, 1.20.0).
                        if (s.kip == MimKip.BUL) {
                            Image(
                                painter = painterResource(if (LocalMehazColors.current.isDark) MehazIcons.markDark else MehazIcons.markLight),
                                contentDescription = null,
                                modifier = Modifier.size(width = 52.dp, height = 58.dp),
                            )
                        } else {
                            Icon(
                                painterResource(MehazIcons.mimHarf),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(width = 19.dp, height = 60.dp),
                            )
                        }
                        Spacer(Modifier.height(MehazTokens.Space.L.dp))
                        Text(
                            s.kip.girisYazisi,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        val yuva = s.etkinAsistan.modelYuvasi
                        if (MimSohbet.modelDenetlendi && MimSohbet.modelAdi(yuva) == null && !vird && s.kip != MimKip.BUL) {
                            Spacer(Modifier.height(MehazTokens.Space.M.dp))
                            ModelYokNotu(s.etkinAsistan) { state.git(MimSayfa.MODELLER) }
                        }
                        MimSohbet.uyari?.let { u -> Spacer(Modifier.height(MehazTokens.Space.M.dp)); UyariKarti(u, state) }
                    }
                }
            } else {
                val yogunluk = LocalDensity.current
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .onSizeChanged { gorunumYuksekligi = it.height }
                        .verticalScroll(kaydirma)
                        .padding(vertical = MehazTokens.Space.L.dp),
                    verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp),
                ) {
                    mesajlar.forEachIndexed { i, m ->
                        if (i < sonBen || sonBen < 0) key(m.id) { mesajCiz(m) }
                    }
                    // Son soru ve cevabı: en az bir ekran boyu; böylece soru en üste kaydırılabilir.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = with(yogunluk) { gorunumYuksekligi.toDp() })
                            .onPlaced { sonTurY = it.positionInParent().y.toInt() },
                        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp),
                    ) {
                        if (sonBen >= 0) mesajlar.drop(sonBen).forEach { m -> key(m.id) { mesajCiz(m) } }
                        // "Devam et"te yazılan, devam ettirilen cevabın içinde görünür.
                        val acikKip = (MimSohbet.calisanKip ?: MimSohbet.acikSohbet?.kip)?.let { MimKip.kayittan(it) } ?: s.kip
                        if (bekleniyor && MimSohbet.devamEdilenId == null) BekleyenCevap(acikKip, MimSohbet.calisan, MimSohbet.canli)
                        MimSohbet.uyari?.let { UyariKarti(it, state) }
                        MimSohbet.not?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (!bekleniyor) {
                            Text(
                                Asistan.kipin(acikKip).uyari,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (vird && state.dinliyor) {
                            Text("Dinliyorum… (Türkçe dinleme v2.5'te gelir)", style = MaterialTheme.typography.bodyMedium, color = VIRD_YAZI)
                        }
                    }
                }
            }
            s.duzenlenen?.let {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = MehazTokens.Space.L.dp)) {
                    Icon(painterResource(MehazIcons.edit), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    Text("Mesajını düzenliyorsun", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { s.duzenlenen = null; s.girdi = "" }) { Text("Vazgeç") }
                }
            }
            Box(Modifier.onGloballyPositioned { kutuSiniri = it.boundsInRoot() }.klavyeAlani()) {
            YazmaAlani(
                s = s,
                odakIstegi = odakIstegi,
                bekliyor = bekleniyor,
                onGonder = {
                    gonder()
                    klavyeyiKapat()
                },
                onOdak = { odakli = it },
                // Claude gibi: yazarken klavyenin üstünde geniş; gönderince ve odak yokken altta ince (1.14.1).
                genis = odakTutuluyor || s.girdi.isNotEmpty(),
                dinliyor = vird && state.dinliyor,
                kapsamOzeti = kapsamOzeti,
                onKapsam = kapsamaGit,
                onArti = {
                    if (state.kipMenusuAcik) {
                        state.kipMenusuAcik = false
                    } else {
                        // Klavye açıksa gizlenir (odak bırakılır); kapanınca yukarıdaki etki geri açar.
                        klavyeyiSakla()
                        state.kipMenusuAcik = true
                    }
                },
                onMikrofon = {
                    if (vird) {
                        state.dinliyor = !state.dinliyor
                        gelecekUyarisi(context, Surum.V2_5)
                    } else {
                        Toast.makeText(context, "Mikrofon, + › Vird seçilince açılır.", Toast.LENGTH_SHORT).show()
                    }
                },
            )
            }
        }
        // + menüsü (Claude'daki gibi): yazma kutusunun üstünde açılan kart. Aynı pencerede durur ki klavye
        // denetimi bizde kalsın. Dışarı dokununca, geri hareketiyle ya da seçimle kapanır.
        if (state.kipMenusuAcik) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { state.kipMenusuAcik = false } },
            )
            val bosluk = with(LocalDensity.current) { MehazTokens.Space.S.dp.roundToPx() }
            KipMenusu(
                secili = s.kip,
                kapsamOzeti = kapsamOzeti,
                onKapsam = kapsamaGit,
                modifier = Modifier.layout { olculebilir, kisit ->
                    val p = olculebilir.measure(kisit.copy(minWidth = 0, minHeight = 0))
                    layout(kisit.maxWidth, kisit.maxHeight) {
                        val kutu = kutuSiniri?.topLeft ?: Offset.Zero
                        val x = (kutu.x - kokKonumu.x).toInt() + bosluk
                        val y = (kutu.y - kokKonumu.y).toInt() - p.height - bosluk
                        p.place(x.coerceIn(0, (kisit.maxWidth - p.width).coerceAtLeast(0)), y.coerceAtLeast(0))
                    }
                },
            ) { k ->
                // Bul'dan çıkınca sonuçlar bırakılır; açık sohbette Bul seçilirse sohbet Son sohbetler'de kalır.
                if (k != MimKip.BUL) ara.kapat()
                s.kip = k
                if (k != MimKip.VIRD) state.dinliyor = false
                state.kipMenusuAcik = false
            }
        }
        if (state.cekmeceAcik) Cekmece(state)
    }
}

/**
 * + menüsü kartı: yazma kutusunun üstünde, soldan hizalı. Yerini [modifier] verir.
 * K60: iki bölüm: Me'haz (Bul) ve Mim (tek mim logosu; Sor · Sohbet · Vird). Bul ve Sor'da altında kapsam satırı
 * (Bul: arama seçenekleri; Sor: kapsam ve süzgeç; K59).
 */
@Composable
private fun KipMenusu(secili: MimKip, kapsamOzeti: String?, onKapsam: () -> Unit, modifier: Modifier, onSec: (MimKip) -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        shadowElevation = 8.dp,
        modifier = modifier.width(272.dp),
    ) {
        Column(Modifier.padding(vertical = MehazTokens.Space.M.dp)) {
            val dark = LocalMehazColors.current.isDark
            MenuBolumBasligi("Me'haz") {
                Image(
                    painter = painterResource(if (dark) MehazIcons.markDark else MehazIcons.markLight),
                    contentDescription = null,
                    modifier = Modifier.size(width = 16.dp, height = 18.dp),
                )
            }
            KipSatiri(MimKip.BUL, secili, onSec)
            HorizontalDivider(Modifier.padding(vertical = MehazTokens.Space.XS.dp), color = LocalMehazColors.current.border)
            MenuBolumBasligi("Mim") {
                Icon(painterResource(MehazIcons.mimHarf), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.height(20.dp).width(7.dp))
            }
            listOf(MimKip.SOR, MimKip.SOHBET, MimKip.VIRD).forEach { KipSatiri(it, secili, onSec) }
            if (kapsamOzeti != null) {
                HorizontalDivider(Modifier.padding(vertical = MehazTokens.Space.XS.dp), color = LocalMehazColors.current.border)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button, onClickLabel = "Kapsamı değiştir", onClick = onKapsam)
                        .padding(horizontal = MehazTokens.Space.XL.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (secili == MimKip.BUL) "Arama seçenekleri" else "Kapsam ve süzgeç", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal)
                        Text(kapsamOzeti, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(painterResource(MehazIcons.chevronRight), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MenuBolumBasligi(ad: String, simge: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = MehazTokens.Space.XL.dp, end = MehazTokens.Space.XL.dp, top = MehazTokens.Space.S.dp, bottom = MehazTokens.Space.XS.dp),
    ) {
        Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { simge() }
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text(ad, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun KipSatiri(k: MimKip, secili: MimKip, onSec: (MimKip) -> Unit) {
    MenuSatiri(
        secili = k == secili,
        onizleme = k.surum.takeIf { !k.calisiyor },
        sag = null,
        simge = { Icon(painterResource(k.simge), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp)) },
        ad = k.menuAdi,
        onClick = { onSec(k) },
    )
}

@Composable
private fun MenuSatiri(
    secili: Boolean,
    onizleme: Surum?,
    sag: String?,
    simge: @Composable () -> Unit,
    ad: String,
    girinti: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (girinti) 48.dp else 56.dp)
            .selectable(selected = secili, role = Role.RadioButton, onClick = onClick)
            .padding(start = if (girinti) 56.dp else MehazTokens.Space.XL.dp, end = MehazTokens.Space.XL.dp),
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) { simge() }
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Text(
            ad,
            style = if (girinti) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (onizleme != null) OnizlemeEtiketi(onizleme, Modifier.padding(end = MehazTokens.Space.S.dp))
        if (sag != null) Text(sag, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (secili) Icon(painterResource(MehazIcons.check), contentDescription = "Seçili", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

/** Yazma kutusundaki yuvarlak düğmelerin boyu (Claude gibi ince kutu, 1.14.1). */
private const val DUGME = 40
/** Gönder düğmesi: ötekilerden çok hafif büyük (kullanıcı isteği, 1.21.0). */
private const val GONDER = 38
/** Kip ve kapsam haplarının yüksekliği (1.20.0: ince). */
private const val HAP = 32

/** Boş sohbette logonun altındaki yazı. */
private val MimKip.girisYazisi: String
    get() = when (this) {
        MimKip.BUL -> "Me'haz"
        MimKip.SOR -> "Mim'e sor"
        MimKip.SOHBET -> "Mim'e yaz"
        MimKip.VIRD -> "Vird ile konuş"
    }

/** Yazma kutusunun ipucu. */
private val MimKip.kutuIpucu: String
    get() = when (this) {
        MimKip.BUL -> "Kelime veya ifade"
        MimKip.SOR -> "Kütüphaneye sor"
        MimKip.SOHBET -> "Mim'e yaz"
        MimKip.VIRD -> "Vird'e yaz"
    }

private val MimKip.simge: Int
    get() = when (this) {
        MimKip.BUL -> MehazIcons.search
        MimKip.SOR -> MehazIcons.research
        MimKip.SOHBET -> MehazIcons.asistan
        MimKip.VIRD -> MehazIcons.mic
    }

@Composable
private fun DaireDugme(
    @androidx.annotation.DrawableRes icon: Int,
    aciklama: String,
    zemin: Color,
    renk: Color,
    etkin: Boolean = true,
    boyut: Int = 48,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = zemin,
        modifier = Modifier
            .size(boyut.dp)
            .alpha(if (etkin) 1f else 0.4f)
            .clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = aciklama, tint = renk, modifier = Modifier.size(if (boyut < 48) 20.dp else 24.dp))
        }
    }
}

/** Yazma alanı: + (kip) · metin · Vird mikrofonu · MİM gönder (↑) / Durdur. Sohbet başlayınca iki satır olur, altta etkin kip görünür. */
@Composable
private fun YazmaAlani(s: SohbetDurumu, bekliyor: Boolean, odakIstegi: FocusRequester, onGonder: () -> Unit, onOdak: (Boolean) -> Unit, genis: Boolean, dinliyor: Boolean, kapsamOzeti: String?, onKapsam: () -> Unit, onArti: () -> Unit, onMikrofon: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val vird = s.kip == MimKip.VIRD
    val metin: @Composable (Modifier) -> Unit = { mod ->
        BasicTextField(
            value = s.girdi,
            onValueChange = { s.girdi = it },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            maxLines = 5,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onGonder() }),
            modifier = mod,
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (s.girdi.isEmpty()) {
                        Text(s.kip.kutuIpucu, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
    }
    val arti: @Composable () -> Unit = {
        DaireDugme(MehazIcons.plus, "Sohbet türü", colors.surfaceVariant, colors.onSurface, boyut = DUGME, onClick = onArti)
    }
    val sag: @Composable () -> Unit = {
        DaireDugme(
            MehazIcons.mic,
            if (dinliyor) "Dinlemeyi durdur" else "Vird'e sesle konuş",
            if (dinliyor) VIRD_ZEMIN else colors.surfaceVariant,
            if (dinliyor) VIRD_YAZI else colors.onSurface,
            etkin = vird,
            boyut = DUGME,
            onClick = onMikrofon,
        )
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Box(Modifier.size(GONDER.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = CircleShape,
            color = colors.primary,
            modifier = Modifier
                .size(GONDER.dp)
                .alpha(if (bekliyor || s.girdi.isNotBlank()) 1f else 0.45f)
                .semantics { contentDescription = if (bekliyor) "Durdur" else "Gönder" }
                .clickable(role = Role.Button, onClick = { if (bekliyor) MimSohbet.durdur() else onGonder() }),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (bekliyor) {
                    Surface(shape = RoundedCornerShape(2.dp), color = colors.onPrimary, modifier = Modifier.size(12.dp)) {}
                } else {
                    Icon(painterResource(MehazIcons.arrowUp), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }
        }
    }
    // Tek düzen: metin alanı hep aynı yerde kalır (düzen değişince yeniden kurulup klavye kaybolmasın).
    Surface(
        shape = RoundedCornerShape(if (genis) 24.dp else 50.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(if (genis) MehazTokens.Space.S.dp else 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!genis) {
                    arti()
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                }
                metin(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = if (genis) MehazTokens.Space.S.dp else 0.dp, vertical = if (genis) MehazTokens.Space.M.dp else MehazTokens.Space.S.dp)
                        .focusRequester(odakIstegi)
                        .onFocusChanged { onOdak(it.isFocused) },
                )
                if (genis && s.girdi.isNotEmpty()) {
                    // 1.20.0: yazılanı tek dokunuşla siler (yeni arama için; kullanıcı isteği).
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(DUGME.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "Yazılanı sil") {
                                s.girdi = ""
                                odakIstegi.requestFocus()
                            }
                            .semantics { contentDescription = "Yazılanı sil" },
                    ) {
                        Surface(shape = CircleShape, color = colors.surfaceVariant, modifier = Modifier.size(24.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(MehazIcons.close), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
                if (!genis) {
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    sag()
                }
            }
            if (genis) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = MehazTokens.Space.S.dp)) {
                    arti()
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    // 6.6a: haplar kendi satırında; kapsam hapı boş yerin tamamını kullanır ("K…" diye kesilmez).
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    // 1.20.0: haplar ince ve hafif (kullanıcı isteği): alçak, ince çerçeveli, normal kalınlıkta yazı.
                    // Dokunma alanı düğmelerle aynı boyda (40 dp); görünen hap 32 dp (denetim 6.6).
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.height(DUGME.dp).clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = "Sohbet türünü değiştir", onClick = onArti),
                    ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, LocalMehazColors.current.border),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.height(HAP.dp).padding(horizontal = MehazTokens.Space.M.dp)) {
                            Text(s.kip.menuAdi, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
                        }
                    }
                    }
                    // Görev 6.5b: kapsam hapı (Tahkik: dal, Mütalaa: kitaplar); dokununca kapsam sayfası.
                    if (kapsamOzeti != null) {
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .height(DUGME.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Button, onClickLabel = "Kapsamı değiştir", onClick = onKapsam),
                        ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, LocalMehazColors.current.border),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.height(HAP.dp).padding(horizontal = MehazTokens.Space.M.dp)) {
                                Text(kapsamOzeti, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        }
                    }
                    }
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    sag()
                }
            }
        }
    }
}

/** Kendi mesajın. Uzun basınca: Kopyala · Düzenle (1.14.2). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BenimMesajim(m: SohbetGecmisi.Mesaj, onYenidenSor: (() -> Boolean)?, onDuzenle: (SohbetGecmisi.Mesaj) -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = LocalMehazColors.current.selected,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .combinedClickable(onLongClickLabel = "Kopyala, düzenle", onLongClick = { menu = true }) {},
            ) {
                Text(m.metin, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(16.dp)) {
                SecenekSatiri(MehazIcons.copy, "Kopyala") {
                    menu = false
                    panoyaKopyala(context, "Me'haz", m.metin)
                    Toast.makeText(context, "Kopyalandı.", Toast.LENGTH_SHORT).show()
                }
                SecenekSatiri(MehazIcons.edit, "Düzenle") {
                    menu = false
                    if (MimSohbet.mesgul) {
                        Toast.makeText(context, "Mim cevap yazıyor; önce Durdur'a bas.", Toast.LENGTH_SHORT).show()
                    } else {
                        onDuzenle(m)
                    }
                }
                // Cevapsız kalmış son soru (hata, boş cevap, model yoktu) yeniden gönderilebilir.
                if (onYenidenSor != null) {
                    SecenekSatiri(MehazIcons.refresh, "Yeniden sor") {
                        menu = false
                        if (!onYenidenSor()) Toast.makeText(context, "Şu an gönderilemedi.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun EtiketCipi(yazi: String) {
    Surface(shape = RoundedCornerShape(50), color = Color(0xFFF6EAD5)) {
        Text(yazi, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B4A12), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/**
 * Kayıtlı cevap: kip, etiket ("Kütüphane kaynağı değil" ya da "Mim hakkında"), Markdown'lı metin, yarıda kaldıysa notu.
 * Son cevabın altında: Yeniden yaz ve (yarıda kaldıysa) Devam et (1.14.2). Henüz çalışmayan Defterim'e kaydet ve
 * Sesli oku düğmeleri gizli (gelecek sürümlerde çalışınca görünür).
 */
@Composable
private fun CevapMesaji(m: SohbetGecmisi.Mesaj, son: Boolean, onDevam: () -> Unit, onYenidenYaz: () -> Unit) {
    val context = LocalContext.current
    val kip = MimKip.kayittan(m.kip)
    val devamda = MimSohbet.devamEdilenId == m.id && MimSohbet.mesgul
    val sabit = SabitCevap.sabitMi(m.etiket)
    val bosta = !MimSohbet.mesgul
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
        Text(
            kip.gorunenAd,
            style = MaterialTheme.typography.labelMedium,
            color = if (kip == MimKip.VIRD) VIRD_YAZI else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (m.etiket.isNotEmpty()) EtiketCipi(m.etiket)
        SelectionContainer { MarkdownMetin(if (devamda) MimMarkdown.akanMetin(m.metin + MimSohbet.canli) else m.metin) }
        // Görev 6.5c: kaynak kartları; hepsi veritabanından (model yazmaz).
        val kaynaklar = remember(m.id, m.kaynaklar) { Tahkik.oku(m.kaynaklar) }
        // 6.6c: kart yalnız kullanılan pasajlar (model yazdıysa cevapta anılanlar); anılmayanlar ve modelin elediği
        // pasajlar "Diğer bulunan pasajlar" altında kapalı.
        val anilan = remember(m.id, m.metin) { if (m.model.isNotEmpty()) Tahkik.atiflar(m.metin) else emptySet() }
        val (ust, diger) = kaynaklar.partition { !it.elendi && (anilan.isEmpty() || it.no in anilan) }
        // 6.6a: aranan terimler (modelin ürettiği sorgu; kaynak değil).
        val aranan = remember(m.id, m.kaynaklar) { Tahkik.aranan(m.kaynaklar) }
        if (aranan != null) {
            Text("Aranan: $aranan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ust.forEach { KaynakKarti(it) }
        if (diger.isNotEmpty()) {
            var acik by remember(m.id) { mutableStateOf(false) }
            TextButton(onClick = { acik = !acik }) {
                Text((if (acik) "Diğer bulunan pasajları gizle" else "Diğer bulunan pasajlar") + " (${diger.size})")
            }
            if (acik) diger.forEach { KaynakKarti(it) }
        }
        if (devamda && MimSohbet.canli.isEmpty()) {
            // 1.14.3: model yeniden yükleniyorsa söylenir (önceden yalnız "Devam ediyor…" yazıp donmuş görünüyordu).
            Text(asamaYazisi(MimSohbet.calisan) ?: "Devam ediyor…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (m.durum == SohbetGecmisi.Durum.DURDURULDU && !devamda) {
            Text("Yarıda kaldı.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SimgeDugmesi(MehazIcons.copy, "Kopyala") {
                // Etiket de kopyalanır: metin başka yerde kaynak gibi görünmesin.
                panoyaKopyala(context, "Me'haz", MimMarkdown.duzMetin(m.metin) + if (m.etiket.isNotEmpty()) "\n\n— ${kip.gorunenAd} · ${m.etiket}" else "")
                Toast.makeText(context, "Kopyalandı.", Toast.LENGTH_SHORT).show()
            }
            if (son && !sabit && bosta) SimgeDugmesi(MehazIcons.refresh, "Yeniden yaz", onYenidenYaz)
            if (son && bosta && m.durum == SohbetGecmisi.Durum.DURDURULDU && !sabit) {
                TextButton(onClick = onDevam) { Text("Devam et") }
            }
        }
    }
}

/**
 * Kaynak kartı (Görev 6.5c): numara, eser — müellif, sayfa, bölüm, özgün alıntı, metin katmanı etiketi.
 * "Kitapta aç" okuyucuyu o sayfada, aranan kelimeler boyalı açar; "Künyeyle kopyala" alıntıyı künyesiyle kopyalar.
 */
@Composable
private fun KaynakKarti(k: Tahkik.Kaynak, manaVar: Boolean = true) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.SMALL.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text(
                (if (k.elendi) "" else "[${k.no}] ") + k.eser + (k.muellif?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                "s. ${k.sayfaNo}" + (k.bolum?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            k.katman?.let { EtiketCipi(it) }
            SelectionContainer { Text("“${k.alinti}”", style = MaterialTheme.typography.bodyMedium) }
            // 1.22.0: Kitapta aç · Künyeyle kopyala · Mana (Mana yalnız Arapça alıntıda); şeffaf, ince çerçeveli düğmeler.
            // Lügat maddesinin içinde yeniden Mana yok (kart içinde kart olmasın; denetim 1.22.0).
            val arapca = manaVar && Tahkik.arapcaMi(k.alinti)
            val manaAnahtari = MimSohbet.aracAnahtari(k, ArapcaArac.MANA)
            val manaCalisiyor = MimSohbet.aracAnahtari == manaAnahtari
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KartDugmesi("Kitapta aç") { OkuyucuActivity.ac(context, k.kitap, k.sayfaNo, k.terimler) }
                KartDugmesi("Künyeyle kopyala") {
                    panoyaKopyala(context, "Me'haz", Tahkik.kunyeli(k))
                    Toast.makeText(context, "Künyesiyle kopyalandı.", Toast.LENGTH_SHORT).show()
                }
                if (arapca) {
                    // Model başka işteyken basılamaz (aynı anda tek iş); çalışırken düğme Durdur olur.
                    KartDugmesi(if (manaCalisiyor) "Durdur" else "Mana", etkin = manaCalisiyor || !MimSohbet.motorMesgul) {
                        if (manaCalisiyor) MimSohbet.aracDurdur() else MimSohbet.aracCalistir(context, k, ArapcaArac.MANA)
                    }
                }
            }
            if (arapca) ManaSonucu(k)
        }
    }
}

/** Kart düğmesi: şeffaf zemin, ince çerçeve, yuvarlak (1.22.0). */
@Composable
private fun KartDugmesi(metin: String, etkin: Boolean = true, onClick: () -> Unit) {
    val renk = if (etkin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    Surface(
        onClick = onClick,
        enabled = etkin,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.dp, if (etkin) LocalMehazColors.current.border else LocalMehazColors.current.border.copy(alpha = 0.5f)),
        modifier = Modifier.heightIn(min = 36.dp),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(metin, style = MaterialTheme.typography.labelLarge, color = renk)
        }
    }
}

/**
 * Mana sonucu (Görev 6.7b; kaydedilmez, etiketli). Satırdaki Arapça kelimeye dokununca kütüphanedeki lügatlerde
 * (ilim dalı Sözlük) aranır (6.7c); bulunan maddeler veritabanından gelir.
 */
@Composable
private fun ManaSonucu(k: Tahkik.Kaynak) {
    val context = LocalContext.current
    val a = ArapcaArac.MANA
    val anahtar = MimSohbet.aracAnahtari(k, a)
    val r = MimSohbet.aracSonuclari[anahtar] ?: return
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.SMALL.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.ad, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                if (!r.bitti) {
                    TextButton(onClick = { MimSohbet.aracDurdur() }) { Text("Durdur") }
                } else {
                    TextButton(onClick = { MimSohbet.aracKapat(anahtar) }) { Text("Kapat") }
                }
            }
            EtiketCipi(ArapcaArac.ETIKET + (r.model?.let { " · $it" } ?: ""))
            when {
                r.metin.isNotEmpty() -> r.metin.lines().filter { it.isNotBlank() }.forEach { satir ->
                    val kelime = ArapcaArac.satirKelimesi(satir)
                    if (kelime != null && r.bitti) {
                        Text(
                            satir.trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().clickable { MimSohbet.lugatAra(context, anahtar, kelime) }.padding(vertical = 2.dp),
                        )
                    } else {
                        Text(satir.trim(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                !r.bitti -> Text("Model hazırlanıyor ve okuyor…", style = MaterialTheme.typography.bodySmall, color = soluk)
            }
            a.uyari?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = soluk) }
            // Durdurmak hata değildir: gri; gerçek hata kırmızı.
            r.durduruldu.takeIf { it }?.let { Text("Durduruldu.", style = MaterialTheme.typography.bodySmall, color = soluk) }
            r.hata?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            LugatSonucu(anahtar)
        }
    }
}

/** 6.7c: dokunulan kelimenin lügat maddeleri (kütüphanedeki Sözlük dalı kitaplarından; model yok). */
@Composable
private fun LugatSonucu(anahtar: String) {
    val l = MimSohbet.lugatSonuclari[anahtar] ?: return
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    HorizontalDivider(color = LocalMehazColors.current.border)
    Text("Lügat · ${l.kelime}", style = MaterialTheme.typography.labelLarge)
    when {
        l.araniyor -> Text("Kütüphanedeki lügatlerde aranıyor…", style = MaterialTheme.typography.bodySmall, color = soluk)
        l.mesaj != null -> Text(l.mesaj, style = MaterialTheme.typography.bodySmall, color = soluk)
        else -> l.maddeler.forEach { KaynakKarti(it, manaVar = false) }
    }
}

/** Bekleme aşamasının yazısı; yazmaya başladıysa null. */
private fun asamaYazisi(calisan: MimSohbet.Is?): String? = when (calisan) {
    is MimSohbet.Is.ModelHazirlaniyor -> "Model belleğe yükleniyor… (ilk soruda biraz sürer)"
    MimSohbet.Is.Okuyor -> "Mim pasajları okuyor…"
    MimSohbet.Is.KaynakAraniyor -> "Kütüphanede aranıyor…"
    else -> null
}

/** Aşama yazısı ve geçen saniye (1.22.0): beklerken ekran donmuş görünmesin. */
@Composable
private fun AsamaSayaci(yazi: String, stil: androidx.compose.ui.text.TextStyle) {
    val bas = MimSohbet.asamaBaslangici
    var simdi by remember { mutableStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(bas) {
        while (true) {
            simdi = android.os.SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(1000)
        }
    }
    val sn = ((simdi - bas) / 1000).coerceAtLeast(0)
    Text("$yazi $sn sn", style = stil, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Yazılmakta olan cevap: önce aşama ("Model hazırlanıyor…", "Okuyor…"), sonra gelen metin. */
@Composable
private fun BekleyenCevap(kip: MimKip, calisan: MimSohbet.Is?, canli: String) {
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
        Text(kip.gorunenAd, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        EtiketCipi(MimSohbet.canliEtiket ?: MimSohbet.KAYNAK_DEGIL)
        val asama = asamaYazisi(calisan)
        if (canli.isNotEmpty()) {
            MarkdownMetin(MimMarkdown.akanMetin(canli))
        } else if (asama != null) {
            AsamaSayaci(asama, MaterialTheme.typography.bodyLarge)
        } else {
            Text("Yazıyor…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // K62: Sor'da bulunan kaynaklar model yazmadan önce görünür (cevap bitince cevapta anılanlar kalır).
        MimSohbet.canliKaynaklar.forEach { KaynakKarti(it) }
    }
}

/** Cevaptaki sade Markdown (kalın, italik, başlık, madde, alıntı) çizimi (1.14.2). */
@Composable
private fun MarkdownMetin(metin: String) {
    val satirlar = remember(metin) { MimMarkdown.coz(metin) }
    val stil = MaterialTheme.typography.bodyLarge
    val kodZemini = MaterialTheme.colorScheme.surfaceVariant
    fun yaz(p: List<MimMarkdown.Parca>): AnnotatedString = buildAnnotatedString {
        p.forEach { x ->
            withStyle(
                SpanStyle(
                    fontWeight = if (x.kalin) FontWeight.Bold else null,
                    fontStyle = if (x.italik) FontStyle.Italic else null,
                    fontFamily = when {
                        x.kod -> FontFamily.Monospace
                        x.kalin -> MehazFonts.sansKalin
                        else -> null
                    },
                    background = if (x.kod) kodZemini else Color.Unspecified,
                ),
            ) { append(x.metin) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        satirlar.forEach { st ->
            when (st.tur) {
                MimMarkdown.Tur.BOS -> Spacer(Modifier.height(6.dp))
                MimMarkdown.Tur.BASLIK -> Text(
                    yaz(st.parcalar),
                    style = if (st.duzey <= 1) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                MimMarkdown.Tur.MADDE, MimMarkdown.Tur.NUMARA -> Row(Modifier.padding(start = (st.duzey * 20).dp)) {
                    Text(
                        if (st.tur == MimMarkdown.Tur.MADDE) "•" else st.isaret,
                        style = stil,
                        modifier = Modifier.widthIn(min = 22.dp).padding(end = 6.dp),
                    )
                    Text(yaz(st.parcalar), style = stil)
                }
                MimMarkdown.Tur.PARAGRAF -> Text(yaz(st.parcalar), style = stil)
            }
        }
    }
}

/** Dil modeli yokken boş asistan ekranında (her asistanın kendi model yuvası; 1.15.0). */
@Composable
private fun ModelYokNotu(a: Asistan, onModeller: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = MehazTokens.Space.XL.dp)) {
        Text(
            "Henüz ${a.ad} için dil modeli yok. Cevap yazması için Ayarlar'dan bir dil modeli ekleyip etkinleştir.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onModeller) { Text("Modeller ›") }
    }
}

@Composable
private fun UyariKarti(u: MimSohbet.Uyari, state: MimState) {
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.SMALL.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp)) {
            Text(u.metin, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Row {
                if (u.modelSayfasi) TextButton(onClick = { MimSohbet.uyariyiKapat(); state.git(MimSayfa.MODELLER) }) { Text("Modeller ›") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { MimSohbet.uyariyiKapat() }) { Text("Kapat") }
            }
        }
    }
}

@Composable
private fun SimgeDugmesi(@androidx.annotation.DrawableRes icon: Int, aciklama: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick),
    ) {
        Icon(painterResource(icon), contentDescription = aciklama, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

// ───────────────────────── Çekmece: MİM · Vird · Modeller · Geçmiş ─────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cekmece(state: MimState) {
    // Parmakla sola kaydırınca kapanır.
    var surukle by remember { mutableFloatStateOf(0f) }
    val esik = with(LocalDensity.current) { 96.dp.toPx() }
    val kaydirma = Modifier.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragEnd = { if (surukle < -esik) state.cekmeceAcik = false; surukle = 0f },
            onDragCancel = { surukle = 0f },
        ) { _, d -> surukle = (surukle + d).coerceAtMost(0f) }
    }
    val context = LocalContext.current
    // Uzun basınca sohbetin altında Claude tarzı başlıksız menü: sabitle, yeniden adlandır, sil (onaylı) (1.14.1).
    var secenekli by remember { mutableStateOf<String?>(null) }
    // Son 5 sohbet; altında "Daha fazla göster" (1.14.1, kullanıcı).
    var hepsi by remember { mutableStateOf(false) }
    var silinecek by remember { mutableStateOf<SohbetGecmisi.Sohbet?>(null) }
    var adlandirilan by remember { mutableStateOf<SohbetGecmisi.Sohbet?>(null) }
    silinecek?.let { o ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("Sohbeti sil?") },
            text = { Text("“${o.baslik}” ve içindeki ${o.mesajSayisi} mesaj kalıcı olarak silinsin mi? Bu geri alınamaz (yedeğin varsa oradan dönebilirsin).") },
            confirmButton = {
                TextButton(onClick = {
                    silinecek = null
                    if (MimSohbet.sil(context, o.id)) {
                        Toast.makeText(context, "Sohbet silindi.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Mim bu sohbete cevap yazıyor; önce Durdur'a bas.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } },
        )
    }
    adlandirilan?.let { o ->
        var ad by remember(o.id) { mutableStateOf(o.baslik) }
        AlertDialog(
            onDismissRequest = { adlandirilan = null },
            title = { Text("Yeniden adlandır") },
            text = {
                OutlinedTextField(
                    value = ad,
                    onValueChange = { ad = it.take(SohbetGecmisi.BASLIK_UZUNLUGU) },
                    singleLine = true,
                    label = { Text("Sohbet adı") },
                )
            },
            confirmButton = {
                TextButton(enabled = ad.isNotBlank(), onClick = {
                    MimSohbet.yenidenAdlandir(context, o.id, ad)
                    adlandirilan = null
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { adlandirilan = null }) { Text("Vazgeç") } },
        )
    }
    val s = state.sohbet
    // Arama kipi (1.15.1, Claude gibi): kutuya dokununca ya da içinde yazı varken; sağdaki ✕ ile çıkılır.
    var aramaOdakta by remember { mutableStateOf(false) }
    val aramada = aramaOdakta || MimSohbet.arama.isNotEmpty()
    val cekmeceOdagi = LocalFocusManager.current
    val aramadanCik = {
        MimSohbet.ara(context, "")
        cekmeceOdagi.clearFocus()
    }
    // Çekmece kapanırken arama bırakılır (bir dahaki açılışta tam liste).
    DisposableEffect(Unit) { onDispose { if (MimSohbet.arama.isNotEmpty()) MimSohbet.ara(context, "") } }
    /** Yeni sohbet: çekmece kapanır, boş ekran açılır (Bul seçiliyse açılış kipine dönülür). */
    val yeniSohbet: () -> Unit = {
        s.yeni()
        if (s.kip == MimKip.BUL) {
            AraState.SUREC.kapat()
            s.kip = MimSohbet.acilisKipi
        }
        state.cekmeceAcik = false
    }
    Box(Modifier.fillMaxSize().then(kaydirma)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(onClickLabel = "Menüyü kapat") { state.cekmeceAcik = false },
        )
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.86f)
                .offset { IntOffset(surukle.roundToInt(), 0) },
        ) {
            // 1.15.0 (K54, Claude gibi): üstte asistanlar, ortada seçili asistanın son sohbetleri; altta sabit
            // şerit: solda ⚙ Ayarlar, ortada Ara, sağda ✎ Yeni sohbet.
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = MehazTokens.Space.XXL.dp, vertical = MehazTokens.Space.XXL.dp),
                ) {
                    // K60: çekmecede yalnız Yeni sohbet, Son sohbetler ve Ara; asistan satırı ve çıkış oku yok.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.Button, onClickLabel = "Yeni sohbet") { yeniSohbet() },
                    ) {
                        Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                            Icon(painterResource(MehazIcons.edit), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(MehazTokens.Space.M.dp))
                        Text("Yeni sohbet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Normal)
                    }
                    Spacer(Modifier.height(MehazTokens.Space.XL.dp))
                    Text(
                        if (aramada) "Arama" else "Son sohbetler",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = MehazTokens.Space.S.dp),
                    )
                    val gorunen = MimSohbet.gecmis
                    if (gorunen.isEmpty()) {
                        Text(
                            if (MimSohbet.arama.isNotBlank()) "Sohbetlerde bulunamadı." else "Henüz sohbet yok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val kisa = !hepsi && MimSohbet.arama.isBlank() && gorunen.size > GECMIS_KISA
                    (if (kisa) gorunen.take(GECMIS_KISA) else gorunen).forEach { o ->
                        val acik = MimSohbet.acikSohbet?.id == o.id
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .combinedClickable(
                                        role = Role.Button,
                                        onLongClickLabel = "Sabitle, yeniden adlandır, sil",
                                        onLongClick = { secenekli = o.id },
                                    ) {
                                        if (MimSohbet.mesgul && !acik && o.id != MimSohbet.calisanSohbetId) {
                                            Toast.makeText(context, "Cevap yazılıyor; önce Durdur'a bas.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            if (!acik) MimSohbet.ac(context, o.id)
                                            AraState.SUREC.kapat()
                                            s.kip = MimKip.kayittan(o.kip).takeIf { it.calisiyor } ?: MimKip.SOHBET
                                            state.cekmeceAcik = false
                                        }
                                    },
                            ) {
                                Column(Modifier.weight(1f)) {
                                    // Aramada yazılan kelime renkli (1.15.1, Claude gibi); mesajda bulunduysa altında parça.
                                    Text(
                                        vurgula(o.baslik, MimSohbet.arama, MaterialTheme.colorScheme.primary),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (acik) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    o.eslesme?.let { p ->
                                        Text(
                                            vurgula(p, MimSohbet.arama, MaterialTheme.colorScheme.primary),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (o.sabit) {
                                    Icon(
                                        painterResource(MehazIcons.pin),
                                        contentDescription = "Sabitlenmiş",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = MehazTokens.Space.S.dp).size(16.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = secenekli == o.id,
                                onDismissRequest = { secenekli = null },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                SecenekSatiri(MehazIcons.pin, if (o.sabit) "Sabitlemeyi kaldır" else "Sabitle") {
                                    MimSohbet.sabitle(context, o.id, !o.sabit)
                                    secenekli = null
                                }
                                SecenekSatiri(MehazIcons.edit, "Yeniden adlandır") { adlandirilan = o; secenekli = null }
                                HorizontalDivider(Modifier.padding(vertical = MehazTokens.Space.XS.dp))
                                SecenekSatiri(MehazIcons.trash, "Sil", MaterialTheme.colorScheme.error) { silinecek = o; secenekli = null }
                            }
                        }
                    }
                    if (kisa) {
                        Text(
                            "Daha fazla göster",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) { hepsi = true }
                                .wrapContentHeight(Alignment.CenterVertically),
                        )
                    }
                }
                // Alt şerit (Claude gibi): Ara · ✎ Yeni sohbet. Ayarlar alt çubuktaki Ayarlar sekmesindedir (K60).
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
                ) {
                    // İnce arama kutusu (1.15.1, kullanıcı: Claude gibi): büyüteç, yazı, içinde ⓧ ile silme.
                    CekmeceAramaKutusu(
                        metin = MimSohbet.arama,
                        onDegis = { MimSohbet.ara(context, it) },
                        onOdak = { aramaOdakta = it },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    if (aramada) {
                        // Aramadayken sağda yuvarlak ✕: aramadan çıkar (yazı silinir, klavye kapanır).
                        YuvarlakDugme(MehazIcons.close, "Aramadan çık") { aramadanCik() }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(2.dp)
                                .size(44.dp)
                                .clickable(role = Role.Button, onClickLabel = "Yeni sohbet") { yeniSohbet() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(MehazIcons.edit), contentDescription = "Yeni sohbet", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Çekmecenin ince arama kutusu: 44dp yüksek hap; solda büyüteç, yazı varken sağda ⓧ (yazıyı siler). */
@Composable
private fun CekmeceAramaKutusu(metin: String, onDegis: (String) -> Unit, onOdak: (Boolean) -> Unit, modifier: Modifier) {
    val renkler = MaterialTheme.colorScheme
    val aramaOdagi = LocalFocusManager.current
    BasicTextField(
        value = metin,
        onValueChange = onDegis,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = renkler.onSurface),
        cursorBrush = SolidColor(renkler.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // Klavyenin Ara tuşu: sonuçlar zaten yazarken süzülür; klavye kapanır, liste görünür.
        keyboardActions = KeyboardActions(onSearch = { aramaOdagi.clearFocus() }),
        // Kayıtlı yazı kutusu: içine dokununca klavye kapanmaz.
        modifier = modifier.onFocusChanged { onOdak(it.isFocused) }.klavyeAlani(),
        decorationBox = { ic ->
            Surface(
                shape = RoundedCornerShape(50),
                color = renkler.surface,
                border = BorderStroke(1.dp, LocalMehazColors.current.border),
                modifier = Modifier.height(44.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 6.dp)) {
                    Icon(painterResource(MehazIcons.search), contentDescription = null, tint = renkler.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (metin.isEmpty()) Text("Ara", style = MaterialTheme.typography.bodyLarge, color = renkler.onSurfaceVariant)
                        ic()
                    }
                    if (metin.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clickable(role = Role.Button, onClickLabel = "Yazıyı sil") { onDegis("") },
                        ) {
                            Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.5.dp, renkler.onSurfaceVariant), modifier = Modifier.size(20.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(painterResource(MehazIcons.close), contentDescription = "Yazıyı sil", tint = renkler.onSurfaceVariant, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

/** [metin] içinde [aranan]ın geçtiği yerler renkli ve kalın (büyük/küçük harf ve Türkçe ı/i ayırmadan). */
internal fun vurgula(metin: String, aranan: String, renk: Color): AnnotatedString {
    val q = aramaKucuk(aranan.trim())
    if (q.isEmpty()) return AnnotatedString(metin)
    val k = aramaKucuk(metin)
    // Küçültme uzunluğu değiştirdiyse (nadir harfler) vurgu yapılmaz; yanlış yer boyanmaz.
    if (k.length != metin.length) return AnnotatedString(metin)
    return buildAnnotatedString {
        append(metin)
        var i = k.indexOf(q)
        while (i >= 0) {
            addStyle(SpanStyle(color = renk, fontFamily = MehazFonts.sansKalin, fontWeight = FontWeight.Bold), i, i + q.length)
            i = k.indexOf(q, i + q.length)
        }
    }
}

private val TR_YERELI = java.util.Locale.forLanguageTag("tr")
private fun aramaKucuk(s: String) = s.lowercase(TR_YERELI).replace('ı', 'i')

private const val GECMIS_KISA = 5

@Composable
private fun SecenekSatiri(@androidx.annotation.DrawableRes icon: Int, ad: String, renk: Color = Color.Unspecified, onClick: () -> Unit) {
    val r = if (renk == Color.Unspecified) MaterialTheme.colorScheme.onSurface else renk
    DropdownMenuItem(
        text = { Text(ad, color = r) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = r, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun CekmeceSatiri(ad: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(ad, style = MaterialTheme.typography.titleLarge)
    }
}

// ───────────────────────── MİM · Vird · Modeller sayfaları ─────────────────────────

/**
 * Ayarlar › Mim (K60): Sor ve Sohbet ayarları, modeller (dil, tercüme, anlam), model denemesi.
 * Geri ok ve geri hareketi bir önceki sayfaya (Ayarlar'ın köküne) döner.
 */
@Composable
private fun ColumnScope.AyarlarSayfasi(state: MimState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ModelMerkezi.yenile(context); MimSohbet.yenile(context) }
    SubpageHeader("Mim", onBack = { state.geri() })
    SectionTitle("Mim")
    CardColumn {
        OnizlemeSatiri("Kipler ve cevap", "Açılış kipi ${MimSohbet.acilisKipi.menuAdi} · Katı mod ${if (MimSohbet.katiMod) "açık" else "kapalı"} · performans", null, onClick = { state.git(MimSayfa.MIM_AYAR) })
    }
    SectionTitle("Modeller")
    CardColumn {
        OnizlemeSatiri("Dil modeli", MimSohbet.modelAdi ?: "Yüklü değil", null, onClick = { state.git(MimSayfa.MODELLER) })
        OnizlemeSatiri("Anlam modeli", "Bul'da anlamca arama (Hibrit) ve Sor", null, onClick = { state.git(MimSayfa.ANLAM_MODEL) })
    }
    Spacer(Modifier.height(MehazTokens.Space.L.dp))
    CardColumn {
        // Görev 6.1: çalışan ölçüm aracı (önizleme değil).
        OnizlemeSatiri("Model denemesi", "Hız, bellek ve ısı ölçümü · .gguf dosyası", null, onClick = { state.git(MimSayfa.MODEL_DENEMESI) })
    }
}

/** Ayarlar › Gizlilik (K60): kullanıcıya açık bilgi; ayar değil. */
@Composable
fun GizlilikMetni() {
    CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            // 1.14.2: kullanıcıya açık bilgi; ayar değil.
            listOf(
                "Uygulamanın internet izni yok; Mim cevap yazarken dışarı çıkmaz. Modeller yalnız dosyadan eklenir.",
                "Sohbetler yalnız bu telefonda durur; buluta yedeklenmez, telefondan telefona aktarılmaz.",
                "Yazı kutularında klavye öğrenmez (Gboard'da gizli kip simgesi görünür).",
                "Kopyaladığın metin “hassas” işaretlenir; son uygulamalar ekranında içerik gizlenir.",
                "Dikkat: klavyenin kendi mikrofonuyla (sesle yazma) söylediğin, klavyenin şirketine gidebilir. Vird'in kendi dinlemesi (v2.5) telefonda çalışacak.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun ColumnScope.MimAyarSayfasi(state: MimState) {
    // 6.5c: Açılış kipi ve Katı mod gerçek. Performans ve bellekte tutma 1.15.1'den beri burada (Vird ile ortak).
    SubpageHeader("Kipler ve cevap", onBack = { state.geri() })
    CardColumn {
        val context = LocalContext.current
        var kipSecimi by remember { mutableStateOf(false) }
        OnizlemeSatiri("Açılış kipi", MimSohbet.acilisKipi.menuAdi, null, onClick = { kipSecimi = true })
        DropdownMenu(expanded = kipSecimi, onDismissRequest = { kipSecimi = false }) {
            listOf(MimKip.BUL, MimKip.SOR, MimKip.SOHBET).forEach { k ->
                DropdownMenuItem(
                    text = { Text(k.menuAdi + if (k == MimSohbet.acilisKipi) "  ✓" else "") },
                    onClick = { MimSohbet.acilisKipiSec(context, k); kipSecimi = false },
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Katı mod", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Sor'da model hiç yazmaz; yalnız kütüphanedeki özgün pasajlar gösterilir",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = MimSohbet.katiMod, onCheckedChange = { MimSohbet.katiModSec(context, it) })
        }
        OnizlemeSatiri("Dil modeli", MimSohbet.modelAdi ?: "Yüklü değil", null, onClick = { state.git(MimSayfa.MODELLER) })
    }
    SectionTitle("Model")
    ModelAyarlari(ModelMerkezi.ROL, "Mim için")
}

/**
 * Bir model yuvasının performans profili ve bellekte tutma süresi (1.15.1, kullanıcı: her asistan kendi sayfasında;
 * Mim ve Vird aynı modeli kullandığı için ortak).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelAyarlari(yuva: String, kimin: String) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ModelMerkezi.profiliOku(context); MimSohbet.ayarlariOku(context) }
    CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Text("Performans profili", style = MaterialTheme.typography.bodyLarge)
            Text("$kimin · Otomatik: telefon ısınırsa Hafif'e iner", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Görev 6.2b: çalışır; bellek planlayıcısı her yüklemede bu profilin adaylarını dener (güvenlik sınırı içinde).
            val profiller = BellekPlanlayici.Profil.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp)) {
                profiller.forEachIndexed { i, p ->
                    SegmentedButton(
                        selected = ModelMerkezi.profil(yuva) == p,
                        onClick = { ModelMerkezi.profilSec(context, yuva, p) },
                        shape = SegmentedButtonDefaults.itemShape(i, profiller.size),
                        icon = {},
                    ) { Text(p.ad, maxLines = 1, softWrap = false) }
                }
            }
        }
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Text("Modeli bellekte tut", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Son cevaptan sonra model bu kadar bellekte kalır; sonra telefon rahatlasın diye çıkar. Sohbetler hep kayıtlıdır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val sureler = MimSohbet.BELLEKTE_TUT_SECENEKLERI
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp)) {
                sureler.forEachIndexed { i, dk ->
                    SegmentedButton(
                        selected = MimSohbet.bellekteTutDk(yuva) == dk,
                        onClick = { MimSohbet.bellekteTutSec(context, yuva, dk) },
                        shape = SegmentedButtonDefaults.itemShape(i, sureler.size),
                    ) { Text("$dk dk", maxLines = 1) }
                }
            }
        }
    }
}

/** Model sayfası: dil modeli ya da anlam modeli. */
@Composable
private fun ColumnScope.ModelSayfasi(state: MimState, bolum: ModelBolumu) {
    SubpageHeader(
        when (bolum) {
            ModelBolumu.MIM_VIRD -> "Dil modeli"
            ModelBolumu.ANLAM -> "Anlam modeli"
        },
        onBack = { state.geri() },
    )
    ModelMerkeziBolumu(bolum)
}

@Composable
private fun ColumnScope.VirdSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("Vird", Surum.V2_5, onBack = { state.geri() })
    // Vird, Araştır'da + › Mim › Vird kipiyle açılır (K60).
    CardColumn {
        OnizlemeSatiri("Ezber defteri", "Bugünkü işler ve ezberlerin", null, onClick = { state.git(MimSayfa.DEFTER) })
        OnizlemeSatiri("Hatırlatmalar", "Saatler ve kurallar", null, onClick = { state.git(MimSayfa.HATIRLATMA) })
        OnizlemeSatiri("Hafızam", "Vird'in hatırladıkları", null, onClick = { state.git(MimSayfa.HAFIZA) })
    }
    SectionTitle("Ayarlar")
    CardColumn {
        AnahtarSatiri("Sesli cevap", "Vird cevaplarını okur", true, Surum.V2_5)
        OnizlemeSatiri("Konuşma hızı", "Normal", Surum.V2_5)
        OnizlemeSatiri("Sohbetleri sakla", "Saklanmaz (varsayılan)", Surum.V2_5)
        OnizlemeSatiri("Dil modeli", "Mim ile ortak · ${MimSohbet.modelAdi ?: "yüklü değil"}", null, onClick = { state.git(MimSayfa.MODELLER) })
        OnizlemeSatiri("Performans ve bellekte tutma", "Mim ile ortak · Kipler ve cevap", null, onClick = { state.git(MimSayfa.MIM_AYAR) })
    }
    SectionTitle("Diğer modeller")
    CardColumn {
        MimOrnek.digerModeller.forEachIndexed { i, m ->
            val acik = state.acikModel == i
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .clickable(role = Role.Button) { state.acikModel = if (acik) -1 else i }
                        .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(m.ad, style = MaterialTheme.typography.bodyLarge)
                        Text("Yüklü değil", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OnizlemeEtiketi(m.surum)
                    Text(if (acik) " ▴" else " ▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (acik) {
                    Column(Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp)) {
                        Text(m.aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row {
                            TextButton(onClick = { gelecekUyarisi(context, m.surum) }) { Text("Dosyadan ekle") }
                            TextButton(onClick = { gelecekUyarisi(context, m.surum) }) { Text("Test et") }
                            TextButton(onClick = { gelecekUyarisi(context, m.surum) }) { Text("Sil") }
                        }
                    }
                }
            }
        }
    }
}

private val VIRD_ZEMIN = Color(0xFFF4EEDF)
private val VIRD_YAZI = Color(0xFF5E5233)

@Composable
private fun OnizlemeBasligi(baslik: String, surum: Surum, onBack: () -> Unit, ornek: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SubpageHeader(baslik, onBack) }
        if (ornek) {
            OrnekEtiketi()
            Spacer(Modifier.width(MehazTokens.Space.XS.dp))
        }
        OnizlemeEtiketi(surum)
    }
}

@Composable
private fun Rozet(kip: MimKip, boyut: Int = 30) {
    val vird = kip == MimKip.VIRD
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (vird) VIRD_ZEMIN else LocalMehazColors.current.selected,
        modifier = Modifier.size(boyut.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                kip.harf,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (vird) VIRD_YAZI else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun Hap(yazi: String, secili: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (secili) LocalMehazColors.current.selected else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (secili) MaterialTheme.colorScheme.primary else LocalMehazColors.current.border),
        modifier = Modifier.heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp).clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp).padding(horizontal = 14.dp)) {
            Text(
                yazi,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal,
                color = if (secili) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

// ───────────────────────── Ezber defteri ─────────────────────────

@Composable
private fun DurumRozeti(durum: String) {
    val (zemin, yazi) = when (durum) {
        "Ezberde" -> Color(0xFFDFEADB) to Color(0xFF236344)
        "Tekrarda" -> Color(0xFFF6EAD5) to Color(0xFF6B4A12)
        else -> Color(0xFFE8EEF6) to Color(0xFF2C4A6E)
    }
    Surface(shape = RoundedCornerShape(10.dp), color = zemin) {
        Text(durum, style = MaterialTheme.typography.labelMedium, color = yazi, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.DefterSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("Ezber defteri", Surum.V2_5, onBack = { state.geri() }, ornek = true)
    Text(
        "Ezberini Mushaf'tan yaparsın; burada yalnız ne ezberlediğini ve tekrarlarını işaretlersin. Vird bunu takip eder.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SectionTitle("Bugün")
    CardColumn {
        MimOrnek.bugunkuGorevler.forEachIndexed { i, g ->
            val yapildi = i in state.yapilanlar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(g.ad, style = MaterialTheme.typography.bodyLarge)
                    Text(g.tur, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Hap(if (yapildi) "✓ Yaptım" else "Yaptım", secili = yapildi) {
                    if (yapildi) state.yapilanlar.remove(i) else state.yapilanlar.add(i)
                    ornekUyarisi(context)
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle("Ezberlerim")
        Spacer(Modifier.weight(1f))
        SingleChoiceSegmentedButtonRow {
            listOf("Sure", "Cüz").forEachIndexed { i, ad ->
                SegmentedButton(
                    selected = state.defterGorunum == ad,
                    onClick = { state.defterGorunum = ad },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(ad) }
            }
        }
    }
    CardColumn {
        (if (state.defterGorunum == "Sure") MimOrnek.sureler else MimOrnek.cuzler).forEach { e ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp).padding(horizontal = MehazTokens.Space.L.dp, vertical = 6.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(e.ad, style = MaterialTheme.typography.bodyLarge)
                    Text(e.alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DurumRozeti(e.durum)
            }
        }
    }
    TextButton(onClick = { gelecekUyarisi(context, Surum.V2_5) }) { Text("+ Ezber ekle") }
}

// ───────────────────────── Hatırlatmalar ─────────────────────────

@Composable
private fun ColumnScope.HatirlatmaSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("Hatırlatmalar", Surum.V2_5, onBack = { state.geri() }, ornek = true)
    CardColumn {
        MimOrnek.hatirlatmalar.forEach { h ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            ) {
                Text(h.saat, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(72.dp))
                Column(Modifier.weight(1f)) {
                    Text(h.ad, style = MaterialTheme.typography.bodyLarge)
                    Text(h.gunler, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = h.acik, onCheckedChange = { gelecekUyarisi(context, Surum.V2_5) })
            }
        }
    }
    SectionTitle("Kurallar")
    CardColumn {
        OnizlemeSatiri("Sessiz saatler", "23:00 – 07:00 arası hatırlatma yok", Surum.V2_5)
        OnizlemeSatiri("Kaçırırsam", "Bir kez, yarım saat sonra nazikçe", Surum.V2_5)
        OnizlemeSatiri("Vird sesli hatırlatsın", "Bildirime dokununca Vird konuşur", Surum.V2_5)
    }
    SectionTitle("Bildirim örneği")
    Surface(shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalMehazColors.current.border)) {
        Row(Modifier.fillMaxWidth().padding(MehazTokens.Space.M.dp), verticalAlignment = Alignment.CenterVertically) {
            Rozet(MimKip.VIRD)
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column(Modifier.weight(1f)) {
                Text("Vird · 20:30", style = MaterialTheme.typography.labelLarge)
                Text("Akşam tekrarı zamanı. Bakara 1–4, on dakika yeter.", style = MaterialTheme.typography.bodyMedium)
            }
            OrnekEtiketi()
        }
    }
    TextButton(onClick = { gelecekUyarisi(context, Surum.V2_5) }) { Text("+ Hatırlatma ekle") }
}

// ───────────────────────── Hafızam ─────────────────────────

@Composable
private fun ColumnScope.HafizaSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("Hafızam", Surum.V2_5, onBack = { state.geri() }, ornek = true)
    Text(
        "Vird'in senin hakkında hatırladıkları. Hepsini görürsün; istediğini silersin. Yalnız telefonda durur.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    MimOrnek.hafiza.forEach { (bolum, kayitlar) ->
        val kalan = kayitlar.filter { it.id !in state.silinenHafiza }
        if (kalan.isEmpty()) return@forEach
        SectionTitle(bolum)
        CardColumn {
            kalan.forEach { k ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.XS.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(k.metin, style = MaterialTheme.typography.bodyLarge)
                        Text(k.koken, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { state.silinenHafiza.add(k.id); ornekUyarisi(context) }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    if (MimOrnek.hafiza.all { (_, k) -> k.all { it.id in state.silinenHafiza } }) {
        Text("Hafıza boş.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AnahtarSatiri(baslik: String, alt: String, acik: Boolean, surum: Surum) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge)
            Text(alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = acik, onCheckedChange = { gelecekUyarisi(context, surum) })
    }
}

private fun ornekUyarisi(context: android.content.Context) {
    android.widget.Toast.makeText(context, "Örnek – kaydedilmez.", android.widget.Toast.LENGTH_SHORT).show()
}
