package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.database.kitap.KitapMetni
import tr.mehaz.app.core.database.kitap.SayfaDuzeltme
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.OzgunDosya
import tr.mehaz.app.okuyucu.OzgunSayfaActivity

/** Cam panelde açılabilen içerikler. */
sealed interface Panel {
    val title: String

    data class Lisans(val index: Int) : Panel {
        override val title get() = Licenses.entries.getOrElse(index) { Licenses.entries.first() }.name
    }

    data object AraSecenekleri : Panel { override val title = "Arama seçenekleri" }
    data object KutuphaneFiltre : Panel { override val title = "Filtre" }
    /** Kütüphanedeki gerçek kitap (Görev 2.3). */
    data class Kitap(val id: String) : Panel {
        override val title get() = Kitaplar.kitap(id)?.baslik ?: "Kitap"
    }
}

@Composable
fun ColumnScope.PanelIcerigi(
    panel: Panel,
    ara: AraState,
    kutuphane: KutuphaneState,
    onClose: () -> Unit,
    onOku: (String) -> Unit = {},
) {
    when (panel) {
        is Panel.Lisans -> LisansMetni(Licenses.entries.getOrElse(panel.index) { Licenses.entries.first() })
        Panel.AraSecenekleri -> Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            AraSecenekleri(ara, onClose)
        }
        Panel.KutuphaneFiltre -> Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            val kitaplar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
            DalListesi(
                secili = kutuphane.dallar,
                kitaplar = kitaplar,
                tumAdi = "Tüm dallar",
                baslik = "İlim dalı",
                onGeri = null,
                onSec = {
                    kutuphane.dallar = it
                    onClose()
                },
            )
        }
        is Panel.Kitap -> {
            val baglam = LocalContext.current
            val k = Kitaplar.kitap(panel.id)
            if (k == null) {
                Text("Kitap bulunamadı.", style = MaterialTheme.typography.bodyLarge)
            } else {
                // Küçük ekranda ve büyük yazıda düğmeler taşmasın.
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
                ) {
                    KitapAyrintisi(
                        k,
                        onOku = {
                            onClose()
                            onOku(k.id)
                        },
                        onDuzenle = {
                            onClose()
                            kutuphane.duzenle = k.id
                        },
                        onSil = {
                            onClose()
                            tr.mehaz.app.kutuphane.KitapSilmeIsi.sor(baglam, k.id)
                        },
                        onArsivle = {
                            onClose()
                            Kitaplar.arsivle(baglam, k.id, arsivde = k.arsivlenme == null)
                        },
                    )
                }
            }
        }
    }
}

/** Araştır + panelinin alt sayfaları (K39). */
private enum class AraSayfasi { KAPSAM, MUELLIF, ESER }

/**
 * Ara kutusundaki + ve hap (K39): açılır satırlar. Her satır seçili değeri gösterir;
 * dokununca aynı panelde aramalı liste açılır. Henüz gelmemiş seçenekler soluk ve sürüm etiketli, seçilemez.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AraSecenekleri(ara: AraState, onKapat: () -> Unit) {
    // 3.0.0 (K76): Arapça kitaplar yeniden aramada; Dil satırı süzgeçte.
    val kitaplar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    var sayfa by rememberSaveable { mutableStateOf<AraSayfasi?>(null) }
    BackHandler(enabled = sayfa != null) { sayfa = null }
    val geri = { sayfa = null }

    when (sayfa) {
        AraSayfasi.KAPSAM -> {
            DalListesi(
                secili = ara.dallar,
                kitaplar = kitaplar,
                tumAdi = "Tüm kütüphane",
                baslik = "Kapsam",
                onGeri = geri,
                tekKitap = kitaplar.filter { it.id in ara.kitaplar }.joinToString(", ") { it.baslik }.ifEmpty { null },
                onTekKitapKaldir = { ara.kitaplar = emptySet() },
                onSec = {
                    ara.dallar = it
                    ara.kitaplar = emptySet()
                    sayfa = null
                },
            )
            return
        }
        AraSayfasi.MUELLIF -> {
            val s = ara.suzgec
            CokluListe(
                baslik = "Müellif",
                ipucu = "Müellif ara…",
                ogeler = AramaSuzgeci.muellifler(kitaplar).map { (m, n) -> Triple(m, AramaSuzgeci.muellifAdi(m), n) },
                secili = s.muellifler,
                onChange = { ara.suzgec = ara.suzgec.copy(muellifler = it) },
                onGeri = geri,
            )
            return
        }
        AraSayfasi.ESER -> {
            val s = ara.suzgec
            // Eser listesi diğer seçimlere (kapsam, müellif, dil) uyan kitapları gösterir; seçili olanlar hep görünür.
            val dalKapsami = SonucDuzeni.kapsam(kitaplar, ara.kitaplar, ara.dallar) ?: kitaplar
            val adaylar = s.copy(eserler = emptySet()).uygula(dalKapsami)
            val gorunen = kitaplar.filter { it in adaylar || it.id in s.eserler }
            CokluListe(
                baslik = "Eser",
                ipucu = "Eser ara…",
                ogeler = gorunen.map { Triple(it.id, listOfNotNull(it.baslik, it.cilt).joinToString(" · "), null) },
                secili = s.eserler,
                onChange = { ara.suzgec = ara.suzgec.copy(eserler = it) },
                onGeri = geri,
                bosMetin = if (kitaplar.isEmpty()) "Kütüphanede kitap yok." else "Kapsamda bu seçime uyan eser yok.",
                aciklama = { k -> kitaplar.firstOrNull { it.id == k }?.muellif },
            )
            return
        }
        null -> Unit
    }

    val s = ara.suzgec
    val baglam = LocalContext.current
    // 3.1.0 (K81): kipler. Konuş 3.3.0'da gelir; şimdi yalnız önizleme etiketi.
    Column(Modifier.selectableGroup()) {
        KipSatiri(tr.mehaz.app.core.designsystem.MehazIcons.search, AraModu.BUL.ad, AraModu.BUL.aciklama, ara.mod == AraModu.BUL) { ara.modSec(baglam, AraModu.BUL); onKapat() }
        KipSatiri(tr.mehaz.app.core.designsystem.MehazIcons.mim, AraModu.SOR.ad, AraModu.SOR.aciklama, ara.mod == AraModu.SOR) { ara.modSec(baglam, AraModu.SOR); onKapat() }
        KipSatiri(tr.mehaz.app.core.designsystem.MehazIcons.mim, "Konuş", "Seni tanıyan, dertleşip yol gösteren arkadaş", false, Surum.V3_3) { gelecekUyarisi(baglam, Surum.V3_3) }
    }
    SecenekGrubu("Arama")
    // K72: Eşleşme Claude tipi açılır menüyle (ayrı sayfa değil). Sor anlamca aradığı için onda yok.
    if (ara.mod == AraModu.BUL) androidx.compose.foundation.layout.Box {
        var eslesmeAcik by remember { mutableStateOf(false) }
        SecenekSatiri("Eşleşme", ara.kip.label, onClick = { eslesmeAcik = true })
        // Menü satırın sağ kenarına hizalı açılır.
        androidx.compose.foundation.layout.Box(Modifier.align(Alignment.TopEnd)) {
            SecimMenusu(
                eslesmeAcik,
                { eslesmeAcik = false },
                LafizKipi.entries.map {
                    Secenek(it, it.label, aciklama = if (it == LafizKipi.TAM) "İfade bir bütün olarak geçmeli" else "Her kelime aynı sayfada, sırası önemsiz")
                },
                ara.kip,
                { ara.kip = it },
            )
        }
    }
    if (ara.mod == AraModu.BUL) SecenekAyraci()
    // 3.0.0 (K76): Dil — Hepsi · Türkçe · Arapça (kitabın dili; Karma kitap ikisinde de aranır).
    androidx.compose.foundation.layout.Box {
        var dilAcik by remember { mutableStateOf(false) }
        val dilSecimi = DilSecimi.of(s.diller)
        SecenekSatiri("Dil", dilSecimi.ad, onClick = { dilAcik = true })
        androidx.compose.foundation.layout.Box(Modifier.align(Alignment.TopEnd)) {
            SecimMenusu(
                dilAcik,
                { dilAcik = false },
                DilSecimi.entries.map { Secenek(it, it.ad, aciklama = it.aciklama) },
                dilSecimi,
                { ara.suzgec = ara.suzgec.copy(diller = it.diller) },
            )
        }
    }
    SecenekAyraci()
    val tek = kitaplar.filter { it.id in ara.kitaplar }
    SecenekSatiri(
        "Kapsam",
        if (tek.isNotEmpty()) "Yalnız: " + tek.joinToString(", ") { it.baslik } else KapsamSecimi.ozet(ara.dallar),
        onClick = { sayfa = AraSayfasi.KAPSAM },
    )

    SecenekGrubu("Süzgeç")
    SecenekSatiri(
        "Müellif",
        when (s.muellifler.size) {
            0 -> "Tümü"
            1 -> AramaSuzgeci.muellifAdi(s.muellifler.single())
            else -> "${s.muellifler.size} müellif"
        },
        onClick = { sayfa = AraSayfasi.MUELLIF },
    )
    SecenekAyraci()
    SecenekSatiri(
        "Eser",
        when (s.eserler.size) {
            0 -> "Tümü"
            1 -> kitaplar.firstOrNull { it.id in s.eserler }?.baslik ?: "1 eser"
            else -> "${s.eserler.size} eser"
        },
        onClick = { sayfa = AraSayfasi.ESER },
    )
    val varsayilan = ara.kip == LafizKipi.TAM && ara.dallar.isEmpty() && ara.kitaplar.isEmpty() && s.bos
    OutlinedButton(
        onClick = {
            ara.kip = LafizKipi.TAM
            ara.dallar = emptySet()
            ara.kitaplar = emptySet()
            ara.suzgec = AramaSuzgeci()
        },
        enabled = !varsayilan,
        modifier = Modifier.fillMaxWidth().padding(top = MehazTokens.Space.L.dp),
    ) { Text("Tümünü sıfırla") }
}

/** + panelinin kip satırı: simge, ad, tek cümle; seçili olan ✓ ile, gelmemiş olan önizleme etiketiyle. */
@Composable
private fun KipSatiri(@androidx.annotation.DrawableRes simge: Int, ad: String, aciklama: String, secili: Boolean, surum: Surum? = null, onSec: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .selectable(selected = secili, role = Role.RadioButton, onClick = onSec)
            .padding(vertical = MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val renk = if (secili) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(simge), contentDescription = null, tint = renk, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Column(Modifier.weight(1f)) {
            Text(ad, style = MaterialTheme.typography.bodyLarge, color = renk)
            Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (surum != null) OnizlemeEtiketi(surum)
        if (secili) {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(tr.mehaz.app.core.designsystem.MehazIcons.check), contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Çoklu seçim listesi: arama kutusu, "Tümü", kutucuklu satırlar. [ogeler]: (anahtar, ad, sayı). */
@Composable
internal fun CokluListe(
    baslik: String,
    ipucu: String,
    ogeler: List<Triple<String, String, Int?>>,
    secili: Set<String>,
    onChange: (Set<String>) -> Unit,
    onGeri: () -> Unit,
    bosMetin: String = "Kütüphanede kitap yok.",
    aciklama: (String) -> String? = { null },
    /** "Tümü" satırı (boş seçim = hepsi). */
    tumu: Boolean = true,
) {
    var sorgu by rememberSaveable { mutableStateOf("") }
    AltSayfaBasligi(baslik, onGeri = onGeri, eylem = "Tamam", onEylem = onGeri)
    if (ogeler.size > 6) ListeAramaKutusu(sorgu, { sorgu = it }, ipucu)
    if (ogeler.isEmpty()) {
        BosListe(bosMetin)
        return
    }
    if (sorgu.isBlank() && tumu) {
        TekSecimSatiri("Tümü", secili = secili.isEmpty(), onClick = { onChange(emptySet()) })
    }
    val gorunen = ListeArama.suz(ogeler, sorgu) { it.second }
    if (gorunen.isEmpty()) BosListe("“$sorgu” ile eşleşen yok.")
    gorunen.forEach { (anahtar, ad, sayi) ->
        CokluSecimSatiri(
            ad,
            secili = anahtar in secili,
            onChange = { onChange(if (it) secili + anahtar else secili - anahtar) },
            sayi = sayi,
            aciklama = aciklama(anahtar),
        )
    }
}

/**
 * İlim dalı tek seçim listesi (Araştır Kapsam ve Kütüphane filtre, K39): "tümü", ana dallar (› ile alt dallar),
 * arama kutusu. Seçim [KapsamSecimi] kümesi olarak [onSec] ile döner. [onGeri] null ise üst başlık geri oku taşımaz.
 */
@Composable
internal fun DalListesi(
    secili: Set<String>,
    kitaplar: List<KitapKaydi>,
    tumAdi: String,
    baslik: String,
    onGeri: (() -> Unit)?,
    onSec: (Set<String>) -> Unit,
    tekKitap: String? = null,
    onTekKitapKaldir: () -> Unit = {},
) {
    var acikAna by rememberSaveable { mutableStateOf<String?>(null) }
    var sorgu by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = acikAna != null) { acikAna = null }
    val durum = KapsamSecimi.durum(secili)
    val altSayi = { id: String -> kitaplar.count { it.dal == id } }

    val ana = acikAna?.let { id -> IlimDallari.all.firstOrNull { it.id == id } }
    if (ana != null) {
        AltSayfaBasligi(ana.title, onGeri = { acikAna = null })
        Column(Modifier.selectableGroup()) {
            TekSecimSatiri(
                "${ana.title} (tamamı)",
                secili = tekKitap == null && durum == KapsamSecimi.Durum.Ana(ana),
                sayi = KutuphaneListesi.dalSayisi(kitaplar, ana.id),
                onClick = { onSec(KapsamSecimi.anaDal(ana)) },
            )
            ana.children.forEach { alt ->
                TekSecimSatiri(
                    alt.title,
                    secili = tekKitap == null && durum == KapsamSecimi.Durum.Alt(ana, alt),
                    sayi = altSayi(alt.id),
                    onClick = { onSec(KapsamSecimi.altDal(alt)) },
                )
            }
        }
        return
    }

    if (onGeri != null) AltSayfaBasligi(baslik, onGeri = onGeri)
    if (tekKitap != null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)) {
            RadioButton(selected = true, onClick = null)
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Text("Yalnız şu kitapta: $tekKitap", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onTekKitapKaldir) { Text("Kaldır") }
        }
    }
    ListeAramaKutusu(sorgu, { sorgu = it }, "Dal ara…")
    Column(Modifier.selectableGroup()) {
        if (sorgu.isBlank()) {
            TekSecimSatiri(tumAdi, secili = tekKitap == null && durum == KapsamSecimi.Durum.Tum, sayi = kitaplar.size, onClick = { onSec(emptySet()) })
            if (durum is KapsamSecimi.Durum.Karisik) {
                TekSecimSatiri(IlimDallari.ozet(secili), secili = true, onClick = {}, aciklama = "Önceki çoklu seçim; yenisini seçince kalkar")
            }
        }
        val (analar, altlar) = KapsamSecimi.ara(sorgu)
        analar.forEach { d ->
            val altSecili = (durum as? KapsamSecimi.Durum.Alt)?.takeIf { it.ana == d }?.alt
            TekSecimSatiri(
                d.title,
                secili = tekKitap == null && durum == KapsamSecimi.Durum.Ana(d),
                sayi = KutuphaneListesi.dalSayisi(kitaplar, d.id),
                aciklama = altSecili?.let { "Seçili: ${it.title}" },
                onClick = { onSec(KapsamSecimi.anaDal(d)) },
                ileri = { acikAna = d.id },
            )
        }
        altlar.forEach { (d, alt) ->
            TekSecimSatiri(
                alt.title,
                secili = tekKitap == null && durum == KapsamSecimi.Durum.Alt(d, alt),
                sayi = altSayi(alt.id),
                aciklama = d.title,
                onClick = { onSec(KapsamSecimi.altDal(alt)) },
            )
        }
        if (sorgu.isNotBlank() && analar.isEmpty() && altlar.isEmpty()) BosListe("“$sorgu” ile eşleşen dal yok.")
    }
}

/** Kitap ayrıntısı: kapak, bilgi, ilerleme; Oku ve Bilgileri düzenle (Görev 2.3). */
@Composable
private fun KitapAyrintisi(k: KitapKaydi, onOku: () -> Unit, onDuzenle: () -> Unit, onSil: () -> Unit, onArsivle: () -> Unit) {
    Row {
        KitapKapagi(k, Modifier.width(96.dp))
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
            k.arapcaBaslik?.takeIf { it != k.baslik }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
            }
            Text(k.muellif ?: "Müellif belirtilmemiş", style = MaterialTheme.typography.bodyLarge)
            Text(
                KutuphaneListesi.dalAdi(k),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                listOfNotNull(k.cilt, boyutYazisi(k)).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val no = k.konum
            if (no != null) {
                Text(
                    "Son okunan: ${konumYazisi(k, no)}" + (k.yuzde?.let { " · %$it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
    Spacer(Modifier.height(MehazTokens.Space.L.dp))
    Button(onClick = onOku, modifier = Modifier.fillMaxWidth()) {
        Text(if (k.konum != null) "Kaldığın yerden devam et" else "Oku")
    }
    if (k.ocrSayfa > 0) KontrolBolumu(k)
    OutlinedButton(onClick = onDuzenle, modifier = Modifier.fillMaxWidth()) { Text("Bilgileri düzenle") }
    DosyaIslemleri(k)
    // Arşiv (Görev 4.5): kitap raftan ve aramadan kalkar; kitap ve notlar silinmez.
    OutlinedButton(onClick = onArsivle, modifier = Modifier.fillMaxWidth()) {
        Text(if (k.arsivlenme == null) "Arşivle" else "Arşivden çıkar")
    }
    if (k.arsivlenme == null) {
        Text(
            "Arşivdeki kitap raflarda ve aramada görünmez; notları, vurguları ve yer imleri kalır. Kütüphane › Arşiv'den geri alınır.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    TextButton(onClick = onSil, modifier = Modifier.fillMaxWidth()) { Text("Kitabı sil", color = MaterialTheme.colorScheme.error) }
}

/** OCR'lı kitapta kontrol sayısı ve sıradaki sayfa (3.0.3, K80). */
@Composable
private fun KontrolBolumu(k: KitapKaydi) {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    Text("${sayiYaz(k.kontrolSayfa)}/${sayiYaz(k.ocrSayfa)} sayfa kontrol edildi", style = MaterialTheme.typography.bodyMedium)
    DuzCubuk(k.kontrolSayfa.toFloat() / k.ocrSayfa)
    if (k.kontrolSayfa >= k.ocrSayfa) return
    val ac: (SayfaDuzeltme.Sira) -> Unit = { sira ->
        val app = context.applicationContext
        kapsam.launch {
            // Baştan ilk kontrol edilmemiş sayfa ya da güveni en düşük olan.
            val no = withContext(Dispatchers.IO) {
                runCatching {
                    KutuphaneDeposu.yazici.submit<Int?> {
                        SayfaDuzeltme(KutuphaneDeposu.vt(app)).siradakiKontrolsuz(k.id, Int.MIN_VALUE, sira)
                    }.get()
                }.getOrNull()
            }
            if (no != null) context.startActivity(OzgunSayfaActivity.niyet(context, k.id, no, duzelt = true, sira = sira))
        }
    }
    OutlinedButton(onClick = { ac(SayfaDuzeltme.Sira.SAYFA) }, modifier = Modifier.fillMaxWidth()) { Text("Sıradaki kontrol edilmemiş sayfa") }
    TextButton(onClick = { ac(SayfaDuzeltme.Sira.GUVEN) }, modifier = Modifier.fillMaxWidth()) { Text("En şüpheli sayfadan başla") }
}

/** Özgün dosyayı başka uygulamada açma ve kitabı metin dosyası olarak kaydetme (3.0.3, K80). */
@Composable
private fun DosyaIslemleri(k: KitapKaydi) {
    val context = LocalContext.current
    val app = context.applicationContext
    val kapsam = rememberCoroutineScope()
    var mesaj by remember(k.id) { mutableStateOf<String?>(null) }
    var hata by remember(k.id) { mutableStateOf(false) }
    var yaziliyor by remember(k.id) { mutableStateOf(false) }
    val ozgun by produceState<OzgunDosya.Oge?>(null, k.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val sha = KutuphaneDeposu.yazici.submit<String?> { KutuphaneDeposu.vt(app).tek("SELECT source_sha256 FROM book WHERE id=?", k.id) { it.metin(0) } }.get()
                OzgunDosya.bul(app, sha)
            }.getOrNull()
        }
    }
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        yaziliyor = true
        kapsam.launch {
            val sonuc = withContext(Dispatchers.IO) {
                runCatching {
                    val cikis = app.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("dosya açılamadı")
                    cikis.bufferedWriter(Charsets.UTF_8).use { y -> KitapMetni.yaz(KutuphaneDeposu.okuma(app), k.id, y) } ?: throw java.io.IOException("kitap yok")
                }.onFailure {
                    android.util.Log.e("MehazKitapMetni", "Metin kaydedilemedi", it)
                    // Yarım dosya kalmasın.
                    runCatching { android.provider.DocumentsContract.deleteDocument(app.contentResolver, uri) }
                }
            }
            yaziliyor = false
            hata = sonuc.isFailure
            mesaj = sonuc.fold({ "${sayiYaz(it)} sayfa kaydedildi." }, { "Kaydedilemedi; telefonda yer kalmamış olabilir." })
        }
    }
    ozgun?.takeIf { !it.fotograf }?.let { o ->
        OutlinedButton(
            onClick = {
                val m = OzgunDosya.baskaUygulamadaAc(context, o, k.baslik)
                hata = m != null
                mesaj = m
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Özgün dosyayı aç") }
    }
    OutlinedButton(
        onClick = { kaydet.launch(k.baslik.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").trim().take(80).ifEmpty { "kitap" } + ".txt") },
        enabled = !yaziliyor,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (yaziliyor) "Kaydediliyor…" else "Metin dosyası olarak kaydet") }
    mesaj?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = if (hata) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ColumnScope.LisansMetni(entry: LicenseEntry) {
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
