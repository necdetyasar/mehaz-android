package tr.mehaz.app

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * MİM sekmesi (K42, T.1 revizyonu): MİM ve Nida tek ekranı paylaşır. Kip yazma alanındaki + ile seçilir
 * (Kaynaklı soru · Kitap üzerine · Serbest sohbet · Nida ile konuş). Sol üstteki menü çekmeceyi açar:
 * MİM · Nida · Modeller ve Geçmiş. Hepsi önizlemedir; örnek veri yalnız bellekte durur.
 */
enum class MimSayfa { MIM_AYAR, NIDA, MODELLER, MODEL_DENEMESI, DEFTER, HATIRLATMA, HAFIZA }

private val CEKMECE_SAYFALARI = setOf(MimSayfa.MIM_AYAR, MimSayfa.NIDA, MimSayfa.MODELLER)

/** Sohbetin bellekteki örnek mesajları; kaydedilmez. */
@Stable
class SohbetDurumu {
    var kip by mutableStateOf(MimKip.TAHKIK)
    var girdi by mutableStateOf("")
    val mesajlar = mutableStateListOf<MimMesaj>()
    /** Yazılmakta olan cevabın kimliği; null ise beklenmiyor. */
    var bekleyen by mutableStateOf<Long?>(null)
    private var sayac = 100L

    fun ornekleAc(k: MimKip) {
        durdur()
        kip = k
        mesajlar.clear()
        mesajlar.addAll(MimOrnek.baslangic(k))
    }

    fun yeni() {
        durdur()
        mesajlar.clear()
        girdi = ""
    }

    fun sor(metin: String) {
        val soru = metin.trim()
        if (soru.isEmpty() || bekleyen != null) return
        val id = ++sayac
        mesajlar.add(MimMesaj(id, ben = true, kip = kip, metin = soru))
        val cevapId = ++sayac
        mesajlar.add(MimMesaj(cevapId, ben = false, kip = kip, metin = "", asama = MimOrnek.asamalar(kip).first()))
        girdi = ""
        bekleyen = cevapId
    }

    fun durdur() {
        val id = bekleyen ?: return
        bekleyen = null
        degistir(id) { it.copy(asama = null, metin = "Durduruldu.") }
    }

    internal fun degistir(id: Long, f: (MimMesaj) -> MimMesaj) {
        val i = mesajlar.indexOfFirst { it.id == id }
        if (i >= 0) mesajlar[i] = f(mesajlar[i])
    }

    internal fun soruOf(cevapId: Long): String =
        mesajlar.lastOrNull { it.ben && it.id < cevapId }?.metin ?: ""
}

@Stable
class MimState {
    private val yigin = mutableStateListOf<MimSayfa>()
    val sayfa: MimSayfa? get() = yigin.lastOrNull()
    val sohbet = SohbetDurumu()
    var cekmeceAcik by mutableStateOf(false)
    var kipMenusuAcik by mutableStateOf(false)

    // Örnek etkileşimler: yalnız bu oturumda, bellekte.
    val yapilanlar = mutableStateListOf<Int>()
    val silinenHafiza = mutableStateListOf<String>()
    var gecmisSuzgec by mutableStateOf("Tümü")
    var defterGorunum by mutableStateOf("Sure")
    var acikModel by mutableStateOf(-1)
    var dinliyor by mutableStateOf(false)
    /** Geçmişten uzun basışla silinen örnek sohbetler (yalnız bellekte). */
    val silinenGecmis = mutableStateListOf<String>()
    /** Çıkış için ilk geri kaydırmanın zamanı (iki kez kaydırınca MİM'den çıkılır). */
    var cikisDenemesi = 0L

    fun git(s: MimSayfa) {
        cekmeceAcik = false
        kipMenusuAcik = false
        if (sayfa != s) yigin.add(s)
    }

    /** Bir geri. Çekmeceden açılan Mim · Nida · Modeller sayfasından dönünce çekmece yeniden açılır. */
    fun geri() {
        if (yigin.isEmpty()) return
        val cikan = yigin.removeAt(yigin.lastIndex)
        if (yigin.isEmpty() && cikan in CEKMECE_SAYFALARI) cekmeceAcik = true
    }

    /** Sohbet ekranına doğrudan dön (çekmece açılmaz). */
    fun sohbeteDon() {
        yigin.clear()
        cekmeceAcik = false
    }

    /** Geri tuşu: çekmece > kip menüsü > alt sayfa. İş yapıldıysa true. */
    fun geriTusu(): Boolean = when {
        // Sohbetten geri ile açılan menüde bir geri daha: menü kapanır, boş Mim ekranına dönülür.
        cekmeceAcik -> { cekmeceAcik = false; if (sohbet.mesajlar.isNotEmpty()) sohbet.yeni(); true }
        kipMenusuAcik -> { kipMenusuAcik = false; true }
        sayfa != null -> { geri(); true }
        sohbet.mesajlar.isNotEmpty() -> { cekmeceAcik = true; true }
        else -> false
    }

    val geriVar: Boolean get() = cekmeceAcik || kipMenusuAcik || sayfa != null || sohbet.mesajlar.isNotEmpty()
}

@Composable
fun MimScreen(padding: PaddingValues, state: MimState) {
    when (state.sayfa) {
        null -> SohbetEkrani(padding, state)
        MimSayfa.MIM_AYAR -> ScreenColumn(padding) { MimAyarSayfasi(state) }
        MimSayfa.NIDA -> ScreenColumn(padding) { NidaSayfasi(state) }
        MimSayfa.MODELLER -> ScreenColumn(padding) { ModellerSayfasi(state) }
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
        modifier = Modifier.size(52.dp).clickable(role = Role.Button, onClickLabel = aciklama, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = aciklama, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        }
    }
}

// ───────────────────────── Sohbet ekranı (MİM + Nida) ─────────────────────────

@Composable
private fun SohbetEkrani(padding: PaddingValues, state: MimState) {
    val context = LocalContext.current
    val s = state.sohbet
    val nida = s.kip == MimKip.NIDA
    // Gönderince ve boş yere dokununca klavye kapanır; yazma alanına dokununca yeniden açılır.
    val klavye = LocalSoftwareKeyboardController.current
    val odak = LocalFocusManager.current
    // Kutuya basınca (yazmadan önce) genişleyip yukarı kayar; gönderince klavye kapanır.
    var odakli by remember { mutableStateOf(false) }
    val odakIstegi = remember { FocusRequester() }
    // + menüsü açılırken klavye açık mıydı: kapanınca yeniden açmak için.
    var klavyeAcikti by remember { mutableStateOf(false) }
    val klavyeyiKapat = {
        klavye?.hide()
        odak.clearFocus()
    }

    // Örnek cevap: aşamalar sırayla görünür, sonra hazır cevap gelir. "Durdur" bekleyeni silince iş iptal olur.
    val bekleyen = s.bekleyen
    LaunchedEffect(bekleyen) {
        val id = bekleyen ?: return@LaunchedEffect
        val kip = s.kip
        MimOrnek.asamalar(kip).forEach { a ->
            s.degistir(id) { it.copy(asama = a) }
            delay(900)
        }
        delay(500)
        val cevap = MimOrnek.cevap(id, kip, s.soruOf(id))
        s.degistir(id) { cevap }
        s.bekleyen = null
    }
    val kaydirma = rememberScrollState()
    LaunchedEffect(s.mesajlar.size, s.mesajlar.lastOrNull()?.asama) { kaydirma.animateScrollTo(kaydirma.maxValue) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures { klavyeyiKapat() } },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Sohbetteyken sol üst geri oktur; o da geri kaydırma da menüyü (çekmece) açar.
                if (s.mesajlar.isEmpty()) {
                    YuvarlakDugme(MehazIcons.menu, "Mim menüsü") { state.kipMenusuAcik = false; state.cekmeceAcik = true }
                } else {
                    YuvarlakDugme(MehazIcons.arrowLeft, "Geri: Mim menüsü") { klavyeyiKapat(); state.kipMenusuAcik = false; state.cekmeceAcik = true }
                }
                Spacer(Modifier.weight(1f))
                if (s.mesajlar.isNotEmpty()) OrnekEtiketi(Modifier.padding(end = MehazTokens.Space.XS.dp))
                OnizlemeEtiketi(if (nida) Surum.V2_5 else Surum.V2_0)
            }
            // Boş sohbette kutuya basınca logo, başlık ve yazma kutusu birlikte klavyenin üstünde ortalanır
            // (kutu aşağıda kalıp sayfa yukarı kaymaz, logo kaybolmaz). Kutu yine tek yerde çağrılır.
            val ortada = s.mesajlar.isEmpty() && odakli
            if (s.mesajlar.isEmpty()) {
                if (ortada) Spacer(Modifier.weight(1f))
                Box(
                    Modifier.then(if (ortada) Modifier else Modifier.weight(1f)).fillMaxWidth().padding(bottom = if (ortada) MehazTokens.Space.XL.dp else 0.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (nida) {
                            NidaLogo(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.size(92.dp))
                        } else {
                            Icon(
                                painterResource(MehazIcons.mimHarf),
                                contentDescription = "MİM",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.height(92.dp).width(30.dp),
                            )
                        }
                        Spacer(Modifier.height(MehazTokens.Space.L.dp))
                        Text(
                            if (nida) "Nida ile konuş" else "Mim'e sor",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(kaydirma).padding(vertical = MehazTokens.Space.L.dp),
                    verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp),
                ) {
                    s.mesajlar.forEach { m -> if (m.ben) BenimMesajim(m) else CevapMesaji(m) }
                    if (s.bekleyen == null) {
                        Text(
                            "MİM bir yapay zekâdır ve hata yapabilir. Alıntıyı kaynağından doğrula.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (nida && state.dinliyor) {
                        Text("Dinliyorum… (Türkçe dinleme v2.5'te gelir)", style = MaterialTheme.typography.bodyMedium, color = NIDA_YAZI)
                    }
                }
            }
            // + menüsü (Claude'daki gibi): kutunun üstünde açılan kart. Açılırken klavye gizlenir; dışarı dokununca,
            // geri hareketiyle ya da seçimle kapanır ve klavye açıktıysa kendiliğinden yeniden açılır.
            val menuyuKapat = {
                state.kipMenusuAcik = false
                if (klavyeAcikti) {
                    klavyeAcikti = false
                    runCatching { odakIstegi.requestFocus() }
                    klavye?.show()
                }
            }
            Box {
            if (state.kipMenusuAcik) {
                KipMenusu(secili = s.kip, onKapat = menuyuKapat) { k ->
                    s.kip = k
                    if (k != MimKip.NIDA) state.dinliyor = false
                    menuyuKapat()
                }
            }
            YazmaAlani(
                s = s,
                odakIstegi = odakIstegi,
                onGonder = {
                    s.sor(s.girdi)
                    klavyeyiKapat()
                },
                onOdak = { odakli = it },
                genis = odakli || s.mesajlar.isNotEmpty() || s.girdi.isNotEmpty(),
                dinliyor = nida && state.dinliyor,
                onArti = {
                    if (state.kipMenusuAcik) {
                        menuyuKapat()
                    } else {
                        klavyeAcikti = odakli
                        klavye?.hide()
                        state.kipMenusuAcik = true
                    }
                },
                onMikrofon = {
                    if (nida) {
                        state.dinliyor = !state.dinliyor
                        gelecekUyarisi(context, Surum.V2_5)
                    } else {
                        Toast.makeText(context, "Mikrofon, + › Nida ile konuş seçilince açılır.", Toast.LENGTH_SHORT).show()
                    }
                },
            )
            }
            if (ortada) Spacer(Modifier.weight(1f))
        }
        if (state.cekmeceAcik) Cekmece(state)
    }
}

/** + menüsü: yazma kutusunun üstünde, soldan hizalı kart (Claude'un + menüsü gibi). Dışarı dokununca ve geri ile kapanır. */
@Composable
private fun KipMenusu(secili: MimKip, onKapat: () -> Unit, onSec: (MimKip) -> Unit) {
    val bosluk = with(LocalDensity.current) { MehazTokens.Space.S.dp.roundToPx() }
    val konum = remember(bosluk) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left + bosluk else anchorBounds.right - popupContentSize.width - bosluk
                val y = (anchorBounds.top - popupContentSize.height - bosluk).coerceAtLeast(0)
                return IntOffset(x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)), y)
            }
        }
    }
    Popup(popupPositionProvider = konum, onDismissRequest = onKapat, properties = PopupProperties(focusable = true)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, LocalMehazColors.current.border),
            shadowElevation = 8.dp,
            modifier = Modifier.width(264.dp),
        ) {
            Column(Modifier.padding(vertical = MehazTokens.Space.M.dp)) {
                MimKip.entries.forEach { k ->
                    if (k == MimKip.NIDA) {
                        HorizontalDivider(
                            color = LocalMehazColors.current.border,
                            modifier = Modifier.padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.S.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(selected = k == secili, role = Role.RadioButton, onClick = { onSec(k) })
                            .padding(horizontal = MehazTokens.Space.XL.dp),
                    ) {
                        when (k) {
                            MimKip.NIDA -> NidaLogo(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.size(24.dp))
                            else -> Icon(painterResource(k.simge), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(MehazTokens.Space.L.dp))
                        Text(k.menuAdi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, modifier = Modifier.weight(1f))
                        if (k == secili) Icon(painterResource(MehazIcons.check), contentDescription = "Seçili", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

private val MimKip.simge: Int
    get() = when (this) {
        MimKip.TAHKIK -> MehazIcons.research
        MimKip.MUTALAA -> MehazIcons.library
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
            Icon(painterResource(icon), contentDescription = aciklama, tint = renk, modifier = Modifier.size(24.dp))
        }
    }
}

/** Yazma alanı: + (kip) · metin · Nida mikrofonu · MİM gönder (↑) / Durdur. Sohbet başlayınca iki satır olur, altta etkin kip görünür. */
@Composable
private fun YazmaAlani(s: SohbetDurumu, odakIstegi: FocusRequester, onGonder: () -> Unit, onOdak: (Boolean) -> Unit, genis: Boolean, dinliyor: Boolean, onArti: () -> Unit, onMikrofon: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val nida = s.kip == MimKip.NIDA
    val bekliyor = s.bekleyen != null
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
                        Text(if (nida) "Nida'ya yaz" else "Mim'e sor", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
    }
    val arti: @Composable () -> Unit = {
        DaireDugme(MehazIcons.plus, "Sohbet türü", colors.surfaceVariant, colors.onSurface, onClick = onArti)
    }
    val sag: @Composable () -> Unit = {
        DaireDugme(
            MehazIcons.mic,
            if (dinliyor) "Dinlemeyi durdur" else "Nida'ya sesle konuş",
            if (dinliyor) NIDA_ZEMIN else colors.surfaceVariant,
            if (dinliyor) NIDA_YAZI else colors.onSurface,
            etkin = nida,
            onClick = onMikrofon,
        )
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Surface(
            shape = CircleShape,
            color = colors.primary,
            modifier = Modifier
                .size(48.dp)
                .alpha(if (bekliyor || s.girdi.isNotBlank()) 1f else 0.45f)
                .semantics { contentDescription = if (bekliyor) "Durdur" else "Gönder" }
                .clickable(role = Role.Button, onClick = { if (bekliyor) s.durdur() else onGonder() }),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (bekliyor) {
                    Surface(shape = RoundedCornerShape(3.dp), color = colors.onPrimary, modifier = Modifier.size(14.dp)) {}
                } else {
                    Icon(painterResource(MehazIcons.arrowUp), contentDescription = null, tint = colors.onPrimary)
                }
            }
        }
    }
    // Tek düzen: metin alanı hep aynı yerde kalır (düzen değişince yeniden kurulup klavye kaybolmasın).
    Surface(
        shape = RoundedCornerShape(if (genis) 28.dp else 40.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(if (genis) MehazTokens.Space.M.dp else MehazTokens.Space.S.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!genis) {
                    arti()
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                }
                metin(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = if (genis) MehazTokens.Space.S.dp else 0.dp, vertical = if (genis) MehazTokens.Space.L.dp else MehazTokens.Space.M.dp)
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
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colors.surfaceVariant,
                        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Sohbet türünü değiştir", onClick = onArti),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = MehazTokens.Space.L.dp)) {
                            Text(s.kip.menuAdi, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    sag()
                }
            }
        }
    }
}

@Composable
private fun BenimMesajim(m: MimMesaj) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = LocalMehazColors.current.selected,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun CevapMesaji(m: MimMesaj) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
        Text(
            m.kip.gorunenAd + if (m.kaynaklar.isNotEmpty() && m.asama == null) " · ${m.kaynaklar.size} kaynaktan" else "",
            style = MaterialTheme.typography.labelMedium,
            color = if (m.kip == MimKip.NIDA) NIDA_YAZI else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (m.asama != null) {
            Text(m.asama, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        if (m.etiket != null) {
            Surface(shape = RoundedCornerShape(50), color = Color(0xFFF6EAD5)) {
                Text(m.etiket, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B4A12), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        Text(m.metin, style = MaterialTheme.typography.bodyLarge)
        if (m.kaynaklar.isNotEmpty()) m.kaynaklar.forEach { KaynakKarti(it, ilkAcik = it.no == 1) }
        Row {
            SimgeDugmesi(MehazIcons.copy, "Kopyala") { gelecekUyarisi(context, Surum.V2_0) }
            SimgeDugmesi(MehazIcons.bookmark, "Defterim'e kaydet") { gelecekUyarisi(context, Surum.V2_0) }
            SimgeDugmesi(MehazIcons.play, "Sesli oku") { gelecekUyarisi(context, Surum.V2_5) }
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

// ───────────────────────── Çekmece: MİM · Nida · Modeller · Geçmiş ─────────────────────────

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
    var silinecek by remember { mutableStateOf<MimOrnek.GecmisOgesi?>(null) }
    val context = LocalContext.current
    silinecek?.let { o ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("Sohbeti sil?") },
            text = { Text("“${o.ad}” geçmişten silinsin mi? (Örnek sohbet; kaydedilmez.)") },
            confirmButton = {
                TextButton(onClick = {
                    state.silinenGecmis.add(o.ad)
                    silinecek = null
                    Toast.makeText(context, "Sohbet silindi.", Toast.LENGTH_SHORT).show()
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } },
        )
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
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MehazTokens.Space.XXL.dp, vertical = MehazTokens.Space.XXL.dp),
            ) {
                Text("Mim", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(MehazTokens.Space.XXL.dp))
                // Yalnız adlar; simge yok (T.1 rev. 5).
                CekmeceSatiri("Mim") { state.git(MimSayfa.MIM_AYAR) }
                CekmeceSatiri("Nida") { state.git(MimSayfa.NIDA) }
                CekmeceSatiri("Modeller") { state.git(MimSayfa.MODELLER) }
                Spacer(Modifier.height(MehazTokens.Space.XXL.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Geçmiş", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(MehazTokens.Space.S.dp))
                    OrnekEtiketi()
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { state.sohbet.yeni(); state.cekmeceAcik = false }) { Text("Yeni sohbet") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.padding(vertical = MehazTokens.Space.S.dp)) {
                    listOf("Tümü", "MİM", "Nida").forEach { ad -> Hap(ad, secili = state.gecmisSuzgec == ad) { state.gecmisSuzgec = ad } }
                }
                val gorunen = MimOrnek.gecmisSuz(state.gecmisSuzgec).filter { it.ad !in state.silinenGecmis }
                if (gorunen.isEmpty()) {
                    Text("Sohbet yok.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("Silmek için uzun bas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                gorunen.forEach { o ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .combinedClickable(
                                role = Role.Button,
                                onLongClickLabel = "Sohbeti sil",
                                onLongClick = { silinecek = o },
                            ) {
                                state.sohbet.ornekleAc(o.kip)
                                state.cekmeceAcik = false
                            },
                    ) {
                        Text(o.ad, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (o.kip == MimKip.NIDA) {
                            Surface(shape = CircleShape, color = NIDA_YAZI, modifier = Modifier.size(10.dp)) {}
                        }
                    }
                }
            }
        }
    }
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

// ───────────────────────── MİM · Nida · Modeller sayfaları ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.MimAyarSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("Mim", Surum.V2_0, onBack = { state.geri() })
    CardColumn {
        OnizlemeSatiri("Açılış kipi", "Kaynaklı soru", Surum.V2_0)
        AnahtarSatiri("Katı mod", "Yalnız doğrulanmış alıntıyla cevap; desteksiz cümle yazılmaz", false, Surum.V2_0)
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Text("Performans profili", style = MaterialTheme.typography.bodyLarge)
            Text("Telefonun ısınırsa Hafif'e iner", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val profiller = listOf("Otomatik", "Hafif", "Dengeli", "Güçlü")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp)) {
                profiller.forEachIndexed { i, ad ->
                    SegmentedButton(
                        selected = i == 0,
                        onClick = { if (i != 0) gelecekUyarisi(context, Surum.V2_0) },
                        shape = SegmentedButtonDefaults.itemShape(i, profiller.size),
                    ) { Text(ad, maxLines = 1) }
                }
            }
        }
        OnizlemeSatiri("Modeller", "Dil modeli ve anlamla arama", null, onClick = { state.git(MimSayfa.MODELLER) })
    }
}

@Composable
private fun ColumnScope.NidaSayfasi(state: MimState) {
    OnizlemeBasligi("Nida", Surum.V2_5, onBack = { state.geri() })
    NidaKonusKarti {
        state.sohbet.kip = MimKip.NIDA
        state.sohbeteDon()
    }
    Spacer(Modifier.height(MehazTokens.Space.M.dp))
    CardColumn {
        OnizlemeSatiri("Ezber defteri", "Bugünkü işler ve ezberlerin", null, onClick = { state.git(MimSayfa.DEFTER) })
        OnizlemeSatiri("Hatırlatmalar", "Saatler ve kurallar", null, onClick = { state.git(MimSayfa.HATIRLATMA) })
        OnizlemeSatiri("Hafızam", "Nida'nın hatırladıkları", null, onClick = { state.git(MimSayfa.HAFIZA) })
    }
    SectionTitle("Ayarlar")
    CardColumn {
        AnahtarSatiri("Sesli cevap", "Nida cevaplarını okur", true, Surum.V2_5)
        OnizlemeSatiri("Konuşma hızı", "Normal", Surum.V2_5)
        OnizlemeSatiri("Sohbetleri sakla", "Saklanmaz (varsayılan)", Surum.V2_5)
    }
}

/** Nida sayfasının başındaki ayrı kart: temanın hafif rengiyle (seçili zemin); dokununca Nida sohbeti açılır. */
@Composable
private fun NidaKonusKarti(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = colors.primaryContainer,
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = 72.dp).padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.M.dp),
        ) {
            NidaLogo(colors.primary, colors.onPrimary, Modifier.size(40.dp))
            Spacer(Modifier.width(MehazTokens.Space.L.dp))
            Text("Nida ile konuş", style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer, modifier = Modifier.weight(1f))
            Icon(painterResource(MehazIcons.chevronRight), contentDescription = null, tint = colors.onPrimaryContainer)
        }
    }
}

@Composable
private fun ColumnScope.ModellerSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("Modeller", Surum.V2_0, onBack = { state.geri() })
    // Görev 6.1: çalışan ölçüm aracı (önizleme değil).
    CardColumn {
        OnizlemeSatiri("Model denemesi", "Hız, bellek ve ısı ölçümü · .gguf dosyası", null, onClick = { state.git(MimSayfa.MODEL_DENEMESI) })
    }
    CardColumn {
        MimOrnek.modeller.forEachIndexed { i, m ->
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

private val NIDA_ZEMIN = Color(0xFFF4EEDF)
private val NIDA_YAZI = Color(0xFF5E5233)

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
    val nida = kip == MimKip.NIDA
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (nida) NIDA_ZEMIN else LocalMehazColors.current.selected,
        modifier = Modifier.size(boyut.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                kip.harf,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (nida) NIDA_YAZI else MaterialTheme.colorScheme.primary,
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

@Composable
private fun KaynakKarti(k: MimKaynak, ilkAcik: Boolean) {
    val context = LocalContext.current
    var acik by remember { mutableStateOf(ilkAcik) }
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.SMALL.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button, onClickLabel = if (acik) "Alıntıyı gizle" else "Alıntıyı göster") { acik = !acik }
                    .padding(horizontal = MehazTokens.Space.M.dp),
            ) {
                Text("[${k.no}]", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Text(k.eser, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(if (acik) "▴" else "▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (acik) {
                Column(Modifier.padding(start = MehazTokens.Space.M.dp, end = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.S.dp)) {
                    Text(k.kunye, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        MimOrnek.YER_TUTUCU_ALINTI,
                        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl),
                        modifier = Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.S.dp),
                    )
                    TextButton(onClick = { gelecekUyarisi(context, Surum.V2_0) }) { Text("Kitapta aç ›") }
                }
            }
        }
    }
}

/** Yazma alanı: metin + mikrofon + gönder; beklerken gönder düğmesi "Durdur" olur. */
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
        "Ezberini Mushaf'tan yaparsın; burada yalnız ne ezberlediğini ve tekrarlarını işaretlersin. Nida bunu takip eder.",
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
        OnizlemeSatiri("Nida sesli hatırlatsın", "Bildirime dokununca Nida konuşur", Surum.V2_5)
    }
    SectionTitle("Bildirim örneği")
    Surface(shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalMehazColors.current.border)) {
        Row(Modifier.fillMaxWidth().padding(MehazTokens.Space.M.dp), verticalAlignment = Alignment.CenterVertically) {
            Rozet(MimKip.NIDA)
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            Column(Modifier.weight(1f)) {
                Text("Nida · 20:30", style = MaterialTheme.typography.labelLarge)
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
        "Nida'nın senin hakkında hatırladıkları. Hepsini görürsün; istediğini silersin. Yalnız telefonda durur.",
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
