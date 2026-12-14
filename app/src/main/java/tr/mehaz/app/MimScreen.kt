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
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.kutuphane.KitapListesi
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
import tr.mehaz.app.model.merkez.ModelKaydi
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * MİM sekmesi (K42, T.1 revizyonu): MİM ve Vird tek ekranı paylaşır. Kip yazma alanındaki + ile seçilir
 * (Tahkik · Mütalaa · Sohbet · Vird). Sol üstteki menü çekmeceyi açar: MİM · Vird · Modeller ve Geçmiş.
 * Görev 6.5a: Sohbet kipi yerel dil modeliyle gerçektir, geçmiş kayıtlıdır. Görev 6.5c: Tahkik ve Mütalaa kütüphaneden
 * kanıtla cevaplar (kaynak kartları). Vird kipi "Önizleme" etiketlidir.
 */
enum class MimSayfa { AYARLAR, MIM_AYAR, VIRD, AYN_AYAR, MODELLER, AYN_MODEL, ANLAM_MODEL, MODEL_DENEMESI, DEFTER, HATIRLATMA, HAFIZA, KAPSAM }

/** Çekmeceden açılan sayfa (1.15.0: yalnız ⚙ Ayarlar); geri gelince çekmece yeniden açılır. */
private val CEKMECE_SAYFALARI = setOf(MimSayfa.AYARLAR)

/** Bir model yuvasının ayar sayfası (uyarıdaki "Modeller ›" düğmesi). */
private fun modelSayfasi(yuva: String): MimSayfa = if (yuva == ModelKaydi.YUVA_AYN) MimSayfa.AYN_MODEL else MimSayfa.MODELLER

/**
 * Sohbet ekranının yerel durumu: seçili kip ve yazma kutusu. Mesajlar, geçmiş ve cevap [MimSohbet]'tedir
 * (gerçek sohbet, `library.db`'de kayıtlı; Görev 6.5a).
 */
@Stable
class SohbetDurumu {
    var kip by mutableStateOf(MimKip.SOHBET)
    /**
     * Seçilen asistan (1.15.0): null ise sekmenin girişi "Me'haz (Müzakere)" ve etkin asistan Mim'dir (1.15.1);
     * çekmeceden seçilince o asistanın logosu ve adı görünür. Geçmiş yalnız bu asistanın sohbetlerini gösterir.
     */
    var asistan by mutableStateOf<Asistan?>(null)
    /** Etkin asistan: seçilen, yoksa kipin asistanı (Mim). */
    val etkinAsistan: Asistan get() = asistan ?: Asistan.kipin(kip)

    /** Asistanı seç; Mim'de seçili Mim kipi korunur, ötekilerde asistanın tek kipi seçilir. */
    fun asistanSec(a: Asistan) {
        asistan = a
        if (kip !in a.kipler) kip = a.varsayilanKip
    }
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
    /** Çıkış için ilk geri kaydırmanın zamanı (iki kez kaydırınca MİM'den çıkılır). */
    var cikisDenemesi = 0L
    /** Çekmece başlığındaki ok: Mim'den çıkar (uygulama kabuğu verir). */
    var cikis: () -> Unit = {}

    fun git(s: MimSayfa) {
        cekmeceAcik = false
        kipMenusuAcik = false
        if (sayfa != s) yigin.add(s)
    }

    /** Bir geri. Çekmeceden açılan Mim · Vird · Modeller sayfasından dönünce çekmece yeniden açılır. */
    fun geri() {
        if (yigin.isEmpty()) return
        val cikan = yigin.removeAt(yigin.lastIndex)
        if (yigin.isEmpty() && cikan in CEKMECE_SAYFALARI) cekmeceAcik = true
    }

    /** Sekmeden çıkınca: alt sayfalar, menüler ve açık sohbet kapanır; bir dahaki girişte boş Mim ekranı. */
    fun sifirla() {
        yigin.clear()
        cekmeceAcik = false
        kipMenusuAcik = false
        klavyeGeriAcilsin = false
        dinliyor = false
        sohbet.asistan = null
        sohbet.kip = MimSohbet.acilisKipi
        MimSohbet.ekrandanCik()
    }

    /** Sohbet ekranına doğrudan dön (çekmece açılmaz). */
    fun sohbeteDon() {
        yigin.clear()
        cekmeceAcik = false
    }

    /** Geri tuşu: çekmece > kip menüsü > alt sayfa. İş yapıldıysa true. */
    fun geriTusu(): Boolean = when {
        // Sohbetten geri ile açılan menüde bir geri daha: menü kapanır, boş Mim ekranına dönülür.
        cekmeceAcik -> { cekmeceAcik = false; if (!sohbet.bos) sohbet.yeni(); true }
        kipMenusuAcik -> { kipMenusuAcik = false; true }
        sayfa != null -> { geri(); true }
        !sohbet.bos -> { cekmeceAcik = true; true }
        else -> false
    }

    val geriVar: Boolean get() = cekmeceAcik || kipMenusuAcik || sayfa != null || !sohbet.bos
}

@Composable
fun MimScreen(padding: PaddingValues, state: MimState, onCikis: () -> Unit = {}) {
    state.cikis = onCikis
    // Mim sekmesinden çıkınca bir dahaki girişte giriş ekranı açılır (1.14.1, kullanıcı). Sohbet silinmez,
    // Geçmiş'te durur; yazılmakta olan cevap arka planda bitip kaydedilir.
    // Ekran yalnız yeniden kuruluyorsa (ör. döndürme, karanlık mod) sıfırlanmaz.
    val etkinlik = androidx.activity.compose.LocalActivity.current
    DisposableEffect(Unit) { onDispose { if (etkinlik?.isChangingConfigurations != true) state.sifirla() } }
    when (state.sayfa) {
        null -> SohbetEkrani(padding, state)
        MimSayfa.AYARLAR -> ScreenColumn(padding) { AyarlarSayfasi(state) }
        MimSayfa.MIM_AYAR -> ScreenColumn(padding) { MimAyarSayfasi(state) }
        MimSayfa.VIRD -> ScreenColumn(padding) { VirdSayfasi(state) }
        MimSayfa.AYN_AYAR -> ScreenColumn(padding) { AynAyarSayfasi(state) }
        MimSayfa.MODELLER -> ScreenColumn(padding) { ModelSayfasi(state, ModelBolumu.MIM_VIRD) }
        MimSayfa.AYN_MODEL -> ScreenColumn(padding) { ModelSayfasi(state, ModelBolumu.AYN) }
        MimSayfa.ANLAM_MODEL -> ScreenColumn(padding) { ModelSayfasi(state, ModelBolumu.ANLAM) }
        MimSayfa.MODEL_DENEMESI -> ScreenColumn(padding) { ModelDenemeSayfasi(onBack = { state.geri() }) }
        MimSayfa.DEFTER -> ScreenColumn(padding) { DefterSayfasi(state) }
        MimSayfa.HATIRLATMA -> ScreenColumn(padding) { HatirlatmaSayfasi(state) }
        MimSayfa.HAFIZA -> ScreenColumn(padding) { HafizaSayfasi(state) }
        MimSayfa.KAPSAM -> ScreenColumn(padding) { KapsamSayfasi(state) }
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
private fun SohbetEkrani(padding: PaddingValues, state: MimState) {
    val context = LocalContext.current
    val s = state.sohbet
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
        MimSohbet.kapsamOku(context)
        // Açılış kipi (6.5c): boş Mim girişinde seçilir; açık sohbet ya da seçilmiş asistan varsa dokunulmaz.
        if (s.asistan == null && MimSohbet.acikSohbet == null && s.girdi.isEmpty()) s.kip = MimSohbet.acilisKipi
    }
    // Görev 6.5b: Tahkik ve Mütalaa'nın kapsamı (yazma kutusunun altındaki hap ve + menüsü).
    val rafKitaplari = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    val kapsamOzeti = if (s.kip == MimKip.MUTALAA && Kitaplar.liste !is KitapListesi.Hazir) {
        "Kitaplar okunuyor…"
    } else {
        MimKapsami.ozet(s.kip, MimSohbet.kapsam) { id -> rafKitaplari.firstOrNull { it.id == id }?.baslik }
    }
    val kapsamaGit = { state.git(MimSayfa.KAPSAM) }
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
    // Açılan sohbet (çekmece, "Göster", yeni kayıt) ekranın asistanını ve kipini belirler; yazılan soru o asistana gider (denetim 1.15.0).
    LaunchedEffect(MimSohbet.acikSohbet?.id) {
        MimSohbet.acikSohbet?.let { o ->
            val a = Asistan.kayittan(o.kip)
            if (s.asistan != a || Asistan.kipin(s.kip) != a) {
                s.asistan = a
                s.kip = MimKip.kayittan(o.kip).takeIf { it.calisiyor } ?: a.varsayilanKip
            }
        }
    }
    val gonder: () -> Unit = {
        if (!s.kip.calisiyor) {
            Toast.makeText(context, "${s.kip.menuAdi}: ${s.kip.surum.gelirMesaji} Şimdilik Mim (Tahkik · Mütalaa · Sohbet) ve Ayn çalışıyor.", Toast.LENGTH_LONG).show()
        } else if (s.girdi.isNotBlank() && MimSohbet.mesgul && !bekleniyor) {
            // Sekmeden çıkılmışken başlayan cevap arka planda sürüyor (1.14.1): sessiz kalmaz.
            Toast.makeText(context, "${MimSohbet.gecmis.firstOrNull { it.id == MimSohbet.calisanSohbetId }?.let { Asistan.kayittan(it.kip).ad } ?: "Asistan"} önceki cevabı arka planda yazıyor. Üstteki “Göster”le o sohbete dön ya da bitmesini bekle.", Toast.LENGTH_LONG).show()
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
                .padding(bottom = MehazTokens.Space.S.dp),
        ) {
            // Üst şerit: dolu zeminli; mesajlar arkasında kaybolmaz. Sol üst her zaman menü (1.14.1, kullanıcı).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).zIndex(1f),
            ) {
                YuvarlakDugme(MehazIcons.menu, "Müzakere menüsü") { klavyeyiSakla(); state.kipMenusuAcik = false; state.cekmeceAcik = true }
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Text(
                    if (bos) "" else MimSohbet.acikSohbet?.baslik ?: "",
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
            if (bos) {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // 1.15.1 (K55): sekmenin girişi "Me'haz (Müzakere)", varsayılan asistan Mim; asistan seçilince
                        // onun logosu ve çağrısı (Ayn'da göz logosu + "Ayn'a sor", ayrı yazı logosu yok).
                        when (s.asistan) {
                            null -> {
                                Text(
                                    "Me'haz",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    "(Müzakere)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Asistan.AYN -> {
                                AynLogo(Modifier.width(132.dp))
                                Spacer(Modifier.height(MehazTokens.Space.L.dp))
                                Text(
                                    Asistan.AYN.cagri,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            else -> {
                                if (vird) {
                                    VirdLogo(MaterialTheme.colorScheme.primary, Modifier.size(92.dp))
                                } else {
                                    Icon(
                                        painterResource(MehazIcons.mimHarf),
                                        contentDescription = "Mim",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.height(92.dp).width(30.dp),
                                    )
                                }
                                Spacer(Modifier.height(MehazTokens.Space.L.dp))
                                Text(
                                    s.etkinAsistan.cagri,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                        val yuva = s.etkinAsistan.modelYuvasi
                        if (MimSohbet.modelDenetlendi && MimSohbet.modelAdi(yuva) == null && !vird) {
                            Spacer(Modifier.height(MehazTokens.Space.M.dp))
                            ModelYokNotu(s.etkinAsistan) { state.git(modelSayfasi(yuva)) }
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
                asistan = s.etkinAsistan,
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
                s.kip = k
                if (s.asistan != null) s.asistan = Asistan.kipin(k)
                if (k != MimKip.VIRD) state.dinliyor = false
                state.kipMenusuAcik = false
            }
        }
        if (state.cekmeceAcik) Cekmece(state)
    }
}

/**
 * + menüsü kartı: yazma kutusunun üstünde, soldan hizalı (Claude'un + menüsü gibi). Yerini [modifier] verir.
 * 1.15.1 (K55): yalnız açık asistanın kipleri (Mim: Tahkik · Mütalaa · Sohbet; Vird ve Ayn: kendileri);
 * 6.5b (K56): Tahkik ve Mütalaa'da altında Kapsam satırı.
 */
@Composable
private fun KipMenusu(asistan: Asistan, secili: MimKip, kapsamOzeti: String?, onKapsam: () -> Unit, modifier: Modifier, onSec: (MimKip) -> Unit) {
    // 1.15.1 (kullanıcı): + menüsünde yalnız açık asistanın kipleri; asistan çekmeceden değişir.
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        shadowElevation = 8.dp,
        modifier = modifier.width(264.dp),
    ) {
        Column(Modifier.padding(vertical = MehazTokens.Space.M.dp)) {
            asistan.kipler.forEach { k ->
                MenuSatiri(
                    secili = k == secili,
                    onizleme = k.surum.takeIf { !k.calisiyor },
                    sag = null,
                    simge = {
                        if (asistan.kipler.size == 1) {
                            AsistanSimgesi(asistan, 24)
                        } else {
                            Icon(painterResource(k.simge), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        }
                    },
                    ad = k.menuAdi,
                    onClick = { onSec(k) },
                )
            }
            // Görev 6.5b: Tahkik ve Mütalaa'da kapsam satırı.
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
                        Text("Kapsam", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal)
                        Text(kapsamOzeti, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(painterResource(MehazIcons.chevronRight), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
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

/** Asistanın küçük simgesi (menü, çekmece). */
@Composable
private fun AsistanSimgesi(a: Asistan, boyut: Int) {
    when (a) {
        // 1.15.1 (kullanıcı): menülerde de boş ekrandaki Arapça mim harfi.
        Asistan.MIM -> Icon(painterResource(MehazIcons.mimHarf), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.height((boyut * 1.25f).dp).width((boyut * 0.42f).dp))
        Asistan.VIRD -> VirdLogo(MaterialTheme.colorScheme.onSurface, Modifier.size(boyut.dp))
        Asistan.AYN -> AynLogo(Modifier.width((boyut * 1.4f).dp))
    }
}

/** Yazma kutusundaki yuvarlak düğmelerin boyu (Claude gibi ince kutu, 1.14.1). */
private const val DUGME = 40

private val MimKip.simge: Int
    get() = when (this) {
        MimKip.TAHKIK -> MehazIcons.research
        MimKip.MUTALAA -> MehazIcons.library
        MimKip.SOHBET -> MehazIcons.mimHarf
        else -> MehazIcons.mim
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
                        Text(Asistan.kipin(s.kip).kutuIpucu, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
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
        Surface(
            shape = CircleShape,
            color = colors.primary,
            modifier = Modifier
                .size(DUGME.dp)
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
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colors.surfaceVariant,
                        modifier = Modifier.heightIn(min = DUGME.dp).clickable(role = Role.Button, onClickLabel = "Sohbet türünü değiştir", onClick = onArti),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = DUGME.dp).padding(horizontal = MehazTokens.Space.L.dp)) {
                            Text(s.kip.menuAdi, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                    // Görev 6.5b: kapsam hapı (Tahkik: dal, Mütalaa: kitaplar); dokununca kapsam sayfası.
                    if (kapsamOzeti != null) {
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.surfaceVariant,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .heightIn(min = DUGME.dp)
                                .clickable(role = Role.Button, onClickLabel = "Kapsamı değiştir", onClick = onKapsam),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = DUGME.dp).padding(horizontal = MehazTokens.Space.L.dp)) {
                                Text(kapsamOzeti, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        // 6.6a: model yazdıysa önce cevapta anılan kaynaklar; anılmayanlar "Diğer bulunan pasajlar" altında kapalı.
        val anilan = remember(m.id, m.metin) { if (m.model.isNotEmpty()) Tahkik.atiflar(m.metin) else emptySet() }
        val (ust, diger) = if (anilan.isEmpty()) kaynaklar to emptyList() else kaynaklar.partition { it.no in anilan }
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
private fun KaynakKarti(k: Tahkik.Kaynak) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.SMALL.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text(
                "[${k.no}] ${k.eser}" + (k.muellif?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                "s. ${k.sayfaNo}" + (k.bolum?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            k.katman?.let { EtiketCipi(it) }
            SelectionContainer { Text("“${k.alinti}”", style = MaterialTheme.typography.bodyMedium) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { OkuyucuActivity.ac(context, k.kitap, k.sayfaNo, k.terimler) }) { Text("Kitapta aç") }
                TextButton(onClick = {
                    panoyaKopyala(context, "Me'haz", Tahkik.kunyeli(k))
                    Toast.makeText(context, "Künyesiyle kopyalandı.", Toast.LENGTH_SHORT).show()
                }) { Text("Künyeyle kopyala") }
            }
        }
    }
}

/** Bekleme aşamasının yazısı; yazmaya başladıysa null. */
private fun asamaYazisi(calisan: MimSohbet.Is?): String? = when (calisan) {
    is MimSohbet.Is.ModelHazirlaniyor -> "Model belleğe yükleniyor… (biraz sürer; sohbet geçmişi kayıtlı, yeniden okunuyor)"
    MimSohbet.Is.Okuyor -> "Okuyor…"
    MimSohbet.Is.KaynakAraniyor -> "Kütüphanede kaynak aranıyor…"
    else -> null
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
            Text(asama, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Yazıyor…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
                if (u.modelSayfasi) TextButton(onClick = { MimSohbet.uyariyiKapat(); state.git(modelSayfasi(u.yuva)) }) { Text("Modeller ›") }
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
    val asistan = s.etkinAsistan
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
    /** Asistanın yeni sohbeti: çekmece kapanır, o asistanın boş ekranı açılır. */
    val yeniSohbet: (Asistan) -> Unit = { a ->
        s.yeni()
        s.asistanSec(a)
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
                    // Sol üst: geri oku sekmeden çıkar (iki kez geri kaydırmayla aynı).
                    YuvarlakDugme(MehazIcons.arrowLeft, "Müzakere'den çık") {
                        state.cekmeceAcik = false
                        state.cikis()
                    }
                    Spacer(Modifier.height(MehazTokens.Space.XL.dp))
                    // Asistanlar: basınca o asistanın sohbet ekranı açılır.
                    Asistan.entries.forEach { a ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(role = Role.Button, onClickLabel = "${a.ad} sohbeti") { yeniSohbet(a) },
                        ) {
                            Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) { AsistanSimgesi(a, 24) }
                            Spacer(Modifier.width(MehazTokens.Space.M.dp))
                            Text(
                                a.ad,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = if (a == asistan) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            if (a.kipler.none { it.calisiyor }) OnizlemeEtiketi(a.kipler.first().surum)
                        }
                    }
                    Spacer(Modifier.height(MehazTokens.Space.XL.dp))
                    Text(
                        if (aramada) "Arama · ${asistan.ad}" else "Son sohbetler · ${asistan.ad}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = MehazTokens.Space.S.dp),
                    )
                    // Yalnız seçili asistanın sohbetleri (kullanıcı kararı, 1.15.0).
                    val gorunen = MimSohbet.gecmis.filter { Asistan.kayittan(it.kip) == asistan }
                    if (gorunen.isEmpty()) {
                        Text(
                            if (MimSohbet.arama.isNotBlank()) "${asistan.ad} sohbetlerinde bulunamadı." else "Henüz sohbet yok.",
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
                                            val a = Asistan.kayittan(o.kip)
                                            s.asistan = a
                                            s.kip = MimKip.kayittan(o.kip).takeIf { it.calisiyor } ?: a.varsayilanKip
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
                // Alt şerit (Claude gibi): ⚙ Ayarlar · Ara · ✎ Yeni sohbet.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
                ) {
                    YuvarlakDugme(MehazIcons.settings, "Ayarlar") { state.git(MimSayfa.AYARLAR) }
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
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
                                .clickable(role = Role.Button, onClickLabel = "Yeni sohbet") { yeniSohbet(asistan) },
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
 * ⚙ Ayarlar (1.15.0, K54; 1.15.1 K55): kategorili. Mim ve Vird aynı dil modelini kullanır, birlikte; Ayn'ın modeli
 * ve ayarları ayrı; anlam modeli (arama) ayrı. Performans ve bellekte tutma asistanın kendi sayfasında.
 */
@Composable
private fun ColumnScope.AyarlarSayfasi(state: MimState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ModelMerkezi.yenile(context); MimSohbet.yenile(context) }
    SubpageHeader("Ayarlar", onBack = { state.geri() })
    SectionTitle("Mim ve Vird")
    CardColumn {
        OnizlemeSatiri("Dil modeli", MimSohbet.modelAdi ?: "Yüklü değil", null, onClick = { state.git(MimSayfa.MODELLER) })
        OnizlemeSatiri("Mim", "Araştırma yardımcısı · kipler ve cevap", null, onClick = { state.git(MimSayfa.MIM_AYAR) })
        OnizlemeSatiri("Vird", "Ezber defteri, hatırlatmalar, hafıza, ses", null, onClick = { state.git(MimSayfa.VIRD) })
    }
    SectionTitle("Ayn")
    CardColumn {
        OnizlemeSatiri("Dil modeli", MimSohbet.modelAdi(ModelKaydi.YUVA_AYN) ?: "Yüklü değil", null, onClick = { state.git(MimSayfa.AYN_MODEL) })
        OnizlemeSatiri("Ayn", "Genel bilgi yardımcısı · kurallar", null, onClick = { state.git(MimSayfa.AYN_AYAR) })
    }
    SectionTitle("Arama")
    CardColumn {
        OnizlemeSatiri("Anlam modeli", "Araştır'da Hibrit ve Nakil araması", null, onClick = { state.git(MimSayfa.ANLAM_MODEL) })
    }
    // Model denemesi ayrı kart (1.15.1, kullanıcı); performans ve bellekte tutma her asistanın kendi sayfasında.
    Spacer(Modifier.height(MehazTokens.Space.L.dp))
    CardColumn {
        // Görev 6.1: çalışan ölçüm aracı (önizleme değil).
        OnizlemeSatiri("Model denemesi", "Hız, bellek ve ısı ölçümü · .gguf dosyası", null, onClick = { state.git(MimSayfa.MODEL_DENEMESI) })
    }
    SectionTitle("Gizlilik")
    CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            // 1.14.2: kullanıcıya açık bilgi; ayar değil.
            listOf(
                "Uygulamanın internet izni yok; asistanlar cevap yazarken dışarı çıkmaz. Modeller yalnız dosyadan eklenir.",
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
    SubpageHeader("Mim", onBack = { state.geri() })
    CardColumn {
        val context = LocalContext.current
        var kipSecimi by remember { mutableStateOf(false) }
        OnizlemeSatiri("Açılış kipi", MimSohbet.acilisKipi.menuAdi, null, onClick = { kipSecimi = true })
        DropdownMenu(expanded = kipSecimi, onDismissRequest = { kipSecimi = false }) {
            Asistan.MIM.kipler.forEach { k ->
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
                    "Tahkik ve Mütalaa'da model hiç yazmaz; yalnız kütüphanedeki özgün pasajlar gösterilir",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = MimSohbet.katiMod, onCheckedChange = { MimSohbet.katiModSec(context, it) })
        }
        OnizlemeSatiri("Dil modeli", MimSohbet.modelAdi ?: "Yüklü değil", null, onClick = { state.git(MimSayfa.MODELLER) })
    }
    SectionTitle("Model")
    ModelAyarlari(ModelMerkezi.ROL, "Mim ve Vird için")
}

/** Ayn'ın ayarları ve kuralları (1.15.0, K54; 1.15.1: kendi performans ve bellekte tutma ayarı). */
@Composable
private fun ColumnScope.AynAyarSayfasi(state: MimState) {
    SubpageHeader("Ayn", onBack = { state.geri() })
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = MehazTokens.Space.M.dp)) {
        AynLogo(Modifier.width(64.dp))
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Text("Ayn", style = MaterialTheme.typography.headlineSmall)
    }
    CardColumn {
        OnizlemeSatiri("Dil modeli", MimSohbet.modelAdi(ModelKaydi.YUVA_AYN) ?: "Yüklü değil", null, onClick = { state.git(MimSayfa.AYN_MODEL) })
    }
    SectionTitle("Model")
    ModelAyarlari(ModelKaydi.YUVA_AYN, "Ayn için")
    SectionTitle("Kurallar")
    CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            listOf(
                "Ayn, Me'haz'ın genel bilgi yardımcısıdır. Kendi dil modelini kullanır; Mim ve Vird'in modelinden bağımsızdır.",
                "Me'haz kütüphanesine bakmaz; her cevabı “Kütüphane kaynağı değil” etiketlidir ve kaynak sayılmaz.",
                "Sansürsüz (serbest) modeller yanlış, eksik ya da uygunsuz cevap verebilir. Hangi modelin kullanılacağını sen seçersin.",
                "Ayn ile Mim farklı model ya da farklı performans profili kullanıyorsa aralarında geçerken model yeniden yüklenir; bu biraz sürer.",
                "Ayn de internete çıkmaz; sohbetleri yalnız bu telefonda durur.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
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

/**
 * Kapsam sayfası (Görev 6.5b): Tahkik'te ilim dalı (Araştır'ın Kapsam listesiyle aynı; tek seçim), Mütalaa'da
 * kitaplar (çoklu seçim, en az bir kitap). Seçim hemen saklanır.
 */
@Composable
private fun ColumnScope.KapsamSayfasi(state: MimState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { MimSohbet.kapsamOku(context) }
    val liste = Kitaplar.liste
    val kitaplar = (liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    if (liste !is KitapListesi.Hazir) {
        // Liste okunmadan seçim yazılmaz (kayıtlı kitaplar boş listeyle silinmesin; denetim 6.5b).
        AltSayfaBasligi(if (state.sohbet.kip == MimKip.MUTALAA) "Mütalaa kitapları" else "Tahkik kapsamı", onGeri = { state.geri() })
        BosListe(if (liste is KitapListesi.Hata) "Kitap listesi okunamadı: ${liste.mesaj}" else "Kitaplar yükleniyor…")
        return
    }
    val k = MimSohbet.kapsam
    if (state.sohbet.kip == MimKip.MUTALAA) {
        CokluListe(
            baslik = "Mütalaa kitapları",
            ipucu = "Kitap ara…",
            ogeler = kitaplar.sortedBy { it.baslik }.map { Triple(it.id, it.baslik, null) },
            secili = k.kitaplar,
            // Kütüphanede olmayan (silinen) kitaplar Mütalaa seçimi değişince düşer.
            onChange = { MimSohbet.kapsamSec(context, k.copy(kitaplar = it).temizle(kitaplar.map { b -> b.id }.toSet())) },
            onGeri = { state.geri() },
            bosMetin = "Kütüphanede kitap yok. Kütüphane ⚙ › Kitap Ekle ile ekleyebilirsin.",
            aciklama = { id -> kitaplar.firstOrNull { it.id == id }?.muellif },
            tumu = false,
        )
    } else {
        DalListesi(
            secili = k.dallar,
            kitaplar = kitaplar,
            tumAdi = "Tüm kütüphane",
            baslik = "Tahkik kapsamı",
            onGeri = { state.geri() },
            onSec = {
                MimSohbet.kapsamSec(context, k.copy(dallar = it))
                state.geri()
            },
        )
    }
}

/** Model sayfası: Mim ve Vird, Ayn ya da anlam modeli (1.15.0). */
@Composable
private fun ColumnScope.ModelSayfasi(state: MimState, bolum: ModelBolumu) {
    SubpageHeader(
        when (bolum) {
            ModelBolumu.MIM_VIRD -> "Mim ve Vird modeli"
            ModelBolumu.AYN -> "Ayn modeli"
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
    // "Vird ile konuş" kartı kalktı (1.15.1, kullanıcı): Vird sohbeti çekmeceden açılır.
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
        OnizlemeSatiri("Performans ve bellekte tutma", "Mim ile ortak · Mim ayarlarında", null, onClick = { state.git(MimSayfa.MIM_AYAR) })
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
