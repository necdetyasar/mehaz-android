package tr.mehaz.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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

/** MİM sekmesinin alt sayfaları (K42). Hepsi önizlemedir; örnek veri yalnız bellekte durur. */
enum class MimSayfa { SOHBET, NIDA, GECMIS, DEFTER, HATIRLATMA, HAFIZA, AYAR }

/** Bir sohbetin bellekteki örnek mesajları; kaydedilmez. */
@Stable
class SohbetDurumu(val kipSabit: MimKip? = null) {
    var kip by mutableStateOf(kipSabit ?: MimKip.TAHKIK)
    var baslik by mutableStateOf("Yeni sohbet")
    var girdi by mutableStateOf("")
    val mesajlar = mutableStateListOf<MimMesaj>()
    /** Yazılmakta olan cevabın kimliği; null ise beklenmiyor. */
    var bekleyen by mutableStateOf<Long?>(null)
    private var sayac = 100L

    fun ornekleAc(k: MimKip, ad: String) {
        durdur()
        kip = kipSabit ?: k
        baslik = ad
        mesajlar.clear()
        mesajlar.addAll(MimOrnek.baslangic(kip))
    }

    fun yeni(soru: String? = null) {
        durdur()
        mesajlar.clear()
        baslik = if (kipSabit == MimKip.NIDA) "Nida" else "Yeni sohbet"
        if (!soru.isNullOrBlank()) sor(soru)
    }

    fun sor(metin: String) {
        val soru = metin.trim()
        if (soru.isEmpty() || bekleyen != null) return
        if (mesajlar.isEmpty() && kipSabit == null) baslik = soru.take(40)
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
    val nida = SohbetDurumu(kipSabit = MimKip.NIDA)
    var anaGirdi by mutableStateOf("")

    // Örnek etkileşimler: yalnız bu oturumda, bellekte.
    val yapilanlar = mutableStateListOf<Int>()
    val silinenHafiza = mutableStateListOf<String>()
    var gecmisSuzgec by mutableStateOf("Hepsi")
    var defterGorunum by mutableStateOf("Sure")
    var acikModel by mutableStateOf(-1)
    var dinliyor by mutableStateOf(false)

    fun git(s: MimSayfa) {
        if (sayfa != s) yigin.add(s)
    }

    fun geri() {
        if (yigin.isNotEmpty()) yigin.removeAt(yigin.lastIndex)
        dinliyor = false
    }

    /** Sohbet ve Nida sayfalarında alt çubuk gizlenir (yazma alanı altta). */
    val tamEkran: Boolean get() = sayfa == MimSayfa.SOHBET || sayfa == MimSayfa.NIDA
}

private val NIDA_ZEMIN = Color(0xFFF4EEDF)
private val NIDA_YAZI = Color(0xFF5E5233)

@Composable
fun MimScreen(padding: PaddingValues, state: MimState) {
    when (state.sayfa) {
        null -> MimAna(padding, state)
        MimSayfa.SOHBET -> SohbetSayfasi(padding, state, state.sohbet)
        MimSayfa.NIDA -> SohbetSayfasi(padding, state, state.nida)
        MimSayfa.GECMIS -> ScreenColumn(padding) { GecmisSayfasi(state) }
        MimSayfa.DEFTER -> ScreenColumn(padding) { DefterSayfasi(state) }
        MimSayfa.HATIRLATMA -> ScreenColumn(padding) { HatirlatmaSayfasi(state) }
        MimSayfa.HAFIZA -> ScreenColumn(padding) { HafizaSayfasi(state) }
        MimSayfa.AYAR -> ScreenColumn(padding) { MimAyarSayfasi(state) }
    }
}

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

// ───────────────────────── Ana sayfa ─────────────────────────

@Composable
private fun MimAna(padding: PaddingValues, state: MimState) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Layout.CARD_GAP.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle("MİM")
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                OnizlemeEtiketi(Surum.V2_0)
                Spacer(Modifier.weight(1f))
                MehazIconButton(MehazIcons.history, "Geçmiş") { state.git(MimSayfa.GECMIS) }
                MehazIconButton(MehazIcons.settings, "MİM ayarları") { state.git(MimSayfa.AYAR) }
            }
            NidaKarti(state)
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    HizliBaslangic("Kaynaklı soru", "Tahkik · bütün kütüphane, alıntılı cevap", Modifier.weight(1f)) {
                        state.sohbet.ornekleAc(MimKip.TAHKIK, "Teyemmümün şartları"); state.git(MimSayfa.SOHBET)
                    }
                    HizliBaslangic("Kitap üzerine", "Mütalaa · seçtiğin kitap veya pasaj", Modifier.weight(1f)) {
                        state.sohbet.ornekleAc(MimKip.MUTALAA, "[Kitap adı] 3. bölüm üzerine"); state.git(MimSayfa.SOHBET)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    HizliBaslangic("Nida ile konuş", "Sohbet, motivasyon, ezber takibi", Modifier.weight(1f), nida = true) {
                        state.nida.ornekleAc(MimKip.NIDA, "Nida"); state.git(MimSayfa.NIDA)
                    }
                    HizliBaslangic("Serbest sohbet", "Model bilgisi · kaynak değil", Modifier.weight(1f)) {
                        state.sohbet.ornekleAc(MimKip.SOHBET, "Usûl kavramları"); state.git(MimSayfa.SOHBET)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Son sohbetler")
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                OrnekEtiketi()
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { state.git(MimSayfa.GECMIS) }) { Text("Tümü") }
            }
            CardColumn {
                MimOrnek.gecmis.filter { it.grup != "Sabitlenen" }.take(3).forEach { o ->
                    GecmisSatiri(o) { gecmisiAc(state, o) }
                }
            }
        }
        SoruAlani(
            deger = state.anaGirdi,
            onDeger = { state.anaGirdi = it },
            ipucu = "Soru yaz",
            bekliyor = false,
            onGonder = {
                val s = state.anaGirdi
                state.anaGirdi = ""
                state.sohbet.kip = MimKip.TAHKIK
                state.sohbet.yeni(s)
                state.git(MimSayfa.SOHBET)
            },
            onDurdur = {},
            onMikrofon = { gelecekUyarisi(context, Surum.V2_5) },
            modifier = Modifier.padding(top = MehazTokens.Space.S.dp),
        )
    }
}

private fun gecmisiAc(state: MimState, o: MimOrnek.GecmisOgesi) {
    if (o.kip == MimKip.NIDA) {
        state.nida.ornekleAc(MimKip.NIDA, o.ad); state.git(MimSayfa.NIDA)
    } else {
        state.sohbet.ornekleAc(o.kip, o.ad); state.git(MimSayfa.SOHBET)
    }
}

@Composable
private fun NidaKarti(state: MimState) {
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = NIDA_ZEMIN,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Nida ile konuş") {
                state.nida.ornekleAc(MimKip.NIDA, "Nida"); state.git(MimSayfa.NIDA)
            },
    ) {
        Column(Modifier.padding(MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Rozet(MimKip.NIDA)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Text("Nida", style = MaterialTheme.typography.titleMedium, color = NIDA_YAZI)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                OnizlemeEtiketi(Surum.V2_5)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { state.git(MimSayfa.DEFTER) }) {
                    Text("Ezber defteri ›", style = MaterialTheme.typography.labelLarge, color = NIDA_YAZI)
                }
            }
            Text(
                "Selamün aleyküm. Bugün sırada Bakara 5. sayfa tekrarı var. İstersen yalnızca iki dakikayla başlayalım.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF202820),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), verticalAlignment = Alignment.CenterVertically) {
                NidaHapi("Sonraki hatırlatma 20:30") { state.git(MimSayfa.HATIRLATMA) }
                NidaHapi("Bu hafta 4 gün çalıştın", null)
                Spacer(Modifier.weight(1f))
                OrnekEtiketi()
            }
        }
    }
}

@Composable
private fun NidaHapi(yazi: String, onClick: (() -> Unit)?) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFFFFFFFF).copy(alpha = 0.7f),
        modifier = if (onClick != null) Modifier.heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp).clickable(role = Role.Button, onClick = onClick) else Modifier,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = if (onClick != null) Modifier.heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp) else Modifier) {
            Text(yazi, style = MaterialTheme.typography.labelMedium, color = NIDA_YAZI, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
}

@Composable
private fun HizliBaslangic(baslik: String, alt: String, modifier: Modifier, nida: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = modifier.heightIn(min = 92.dp).clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.padding(MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(baslik, style = MaterialTheme.typography.titleSmall, color = if (nida) NIDA_YAZI else MaterialTheme.colorScheme.primary)
            Text(alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GecmisSatiri(o: MimOrnek.GecmisOgesi, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
    ) {
        Rozet(o.kip)
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Column(Modifier.weight(1f)) {
            Text(o.ad, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(o.kip.gorunenAd, o.isaret, o.grup.lowercase()).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ───────────────────────── Sohbet (MİM ve Nida) ─────────────────────────

@Composable
private fun SohbetSayfasi(padding: PaddingValues, state: MimState, s: SohbetDurumu) {
    val context = LocalContext.current
    val nida = s.kipSabit == MimKip.NIDA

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

    Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MehazIconButton(MehazIcons.back, "Geri") { s.durdur(); state.geri() }
            Column(Modifier.weight(1f)) {
                Text(s.baslik, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (nida) "Sohbet · motivasyon · ezber takibi" else "${s.kip.ad} · Tüm kütüphane",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OrnekEtiketi()
            Spacer(Modifier.width(MehazTokens.Space.XS.dp))
            OnizlemeEtiketi(if (nida) Surum.V2_5 else Surum.V2_0)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(kaydirma).padding(vertical = MehazTokens.Space.S.dp),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp),
        ) {
            if (s.mesajlar.isEmpty()) {
                Text(
                    if (nida) "Nida'ya yaz ya da mikrofona bas." else "Bir soru yaz ya da aşağıdaki örneklerden birine dokun.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            s.mesajlar.forEach { m -> if (m.ben) BenimMesajim(m) else CevapMesaji(m) }
            if (state.dinliyor && nida) {
                Surface(shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp), color = NIDA_ZEMIN, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Dinliyorum… (önizleme: Türkçe dinleme v2.5'te gelir)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NIDA_YAZI,
                        modifier = Modifier.padding(MehazTokens.Space.M.dp),
                    )
                }
            }
        }
        if (s.bekleyen == null) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = MehazTokens.Space.S.dp),
                horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
            ) {
                (if (nida) MimOrnek.nidaOrnekleri else MimOrnek.ornekSorular).forEach { q ->
                    Hap(q, secili = false) { s.sor(q) }
                }
            }
        }
        if (!nida) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = MehazTokens.Space.S.dp),
                horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
            ) {
                MimKip.entries.forEach { k ->
                    Hap(k.ad, secili = s.kip == k) {
                        if (k == MimKip.NIDA) {
                            s.durdur()
                            state.geri()
                            state.nida.ornekleAc(MimKip.NIDA, "Nida")
                            state.git(MimSayfa.NIDA)
                        } else {
                            s.kip = k
                        }
                    }
                }
            }
        }
        SoruAlani(
            deger = s.girdi,
            onDeger = { s.girdi = it },
            ipucu = if (nida) "Nida'ya yaz" else "Soru",
            bekliyor = s.bekleyen != null,
            onGonder = { s.sor(s.girdi) },
            onDurdur = { s.durdur() },
            onMikrofon = {
                if (nida) state.dinliyor = !state.dinliyor
                gelecekUyarisi(context, Surum.V2_5)
            },
            mikrofonAcik = nida && state.dinliyor,
        )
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
private fun BenimMesajim(m: MimMesaj) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
            color = LocalMehazColors.current.selected,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(m.metin, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}

@Composable
private fun CevapMesaji(m: MimMesaj) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Rozet(m.kip, boyut = 26)
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Text(m.kip.gorunenAd, style = MaterialTheme.typography.labelLarge)
            if (m.kaynaklar.isNotEmpty() && m.asama == null) {
                Text(
                    " · ${m.kaynaklar.size} kaynaktan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (m.asama != null) {
            Text(m.asama, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        if (m.etiket != null) {
            Surface(shape = RoundedCornerShape(50), color = Color(0xFFF6EAD5)) {
                Text(m.etiket, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B4A12), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        Text(m.metin, style = MaterialTheme.typography.bodyLarge)
        if (m.kaynaklar.isNotEmpty()) {
            Text("Kaynaklar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            m.kaynaklar.forEach { KaynakKarti(it, ilkAcik = it.no == 1) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
            TextButton(onClick = { gelecekUyarisi(context, Surum.V2_0) }) { Text("Kopyala") }
            TextButton(onClick = { gelecekUyarisi(context, Surum.V2_0) }) { Text("Defterim'e kaydet") }
            TextButton(onClick = { gelecekUyarisi(context, Surum.V2_5) }) { Text("Sesli oku") }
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
@Composable
private fun SoruAlani(
    deger: String,
    onDeger: (String) -> Unit,
    ipucu: String,
    bekliyor: Boolean,
    onGonder: () -> Unit,
    onDurdur: () -> Unit,
    onMikrofon: () -> Unit,
    modifier: Modifier = Modifier,
    mikrofonAcik: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = MehazTokens.Space.L.dp, end = 4.dp)) {
            BasicTextField(
                value = deger,
                onValueChange = onDeger,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onGonder() }),
                modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (deger.isEmpty()) Text(ipucu, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        inner()
                    }
                },
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (mikrofonAcik) NIDA_ZEMIN else Color.Transparent,
                modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = "Bas ve konuş", onClick = onMikrofon),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(MehazIcons.mic), contentDescription = "Mikrofon", tint = if (mikrofonAcik) NIDA_YAZI else colors.onSurfaceVariant)
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.primary,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = if (bekliyor) "Durdur" else "Gönder" }
                    .clickable(role = Role.Button, onClick = if (bekliyor) onDurdur else onGonder),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (bekliyor) {
                        Surface(shape = RoundedCornerShape(3.dp), color = colors.onPrimary, modifier = Modifier.size(14.dp)) {}
                    } else {
                        Icon(painterResource(MehazIcons.arrowUp), contentDescription = "Gönder", tint = colors.onPrimary)
                    }
                }
            }
        }
    }
}

// ───────────────────────── Geçmiş ─────────────────────────

@Composable
private fun ColumnScope.GecmisSayfasi(state: MimState) {
    OnizlemeBasligi("Geçmiş", Surum.V2_0, onBack = { state.geri() }, ornek = true)
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        listOf("Hepsi", "MİM", "Nida").forEach { ad -> Hap(ad, secili = state.gecmisSuzgec == ad) { state.gecmisSuzgec = ad } }
    }
    MimOrnek.gecmisSuz(state.gecmisSuzgec).groupBy { it.grup }.forEach { (grup, ogeler) ->
        Text(grup, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CardColumn { ogeler.forEach { o -> GecmisSatiri(o) { gecmisiAc(state, o) } } }
    }
    Text(
        "v2.0'dan sonra sohbetler yalnız telefonda saklanacak ve yedeğe girecek. Bu örnek sohbetler kaydedilmez.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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

// ───────────────────────── MİM ayarları ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.MimAyarSayfasi(state: MimState) {
    val context = LocalContext.current
    OnizlemeBasligi("MİM ayarları", Surum.V2_0, onBack = { state.geri() })
    SectionTitle("Modeller")
    Text(
        "Modeller internetten inmez; dosyasını telefona sen koyarsın, buradan eklersin. Şu an hiçbiri yüklü değil.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
    SectionTitle("MİM")
    CardColumn {
        OnizlemeSatiri("Açılış kipi", "Tahkik", Surum.V2_0)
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
    }
    SectionTitle("Nida")
    CardColumn {
        AnahtarSatiri("Sesli cevap", "Nida cevaplarını okur", true, Surum.V2_5)
        OnizlemeSatiri("Konuşma hızı", "Normal", Surum.V2_5)
        OnizlemeSatiri("Sohbetleri sakla", "Saklanmaz (varsayılan)", Surum.V2_5)
        OnizlemeSatiri("Ezber defteri", null, null, onClick = { state.git(MimSayfa.DEFTER) })
        OnizlemeSatiri("Hatırlatmalar", null, null, onClick = { state.git(MimSayfa.HATIRLATMA) })
        OnizlemeSatiri("Hafızam", "Nida'nın hatırladıkları", null, onClick = { state.git(MimSayfa.HAFIZA) })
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
