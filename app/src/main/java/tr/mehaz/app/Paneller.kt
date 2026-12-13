package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar

/** Cam panelde açılabilen içerikler. */
sealed interface Panel {
    val title: String

    data class Lisans(val index: Int) : Panel {
        override val title get() = Licenses.entries.getOrElse(index) { Licenses.entries.first() }.name
    }

    data object AraSecenekleri : Panel { override val title = "Arama seçenekleri" }
    data object KutuphaneFiltre : Panel { override val title = "Filtre" }
    data object KutuphaneSira : Panel { override val title = "Sırala" }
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
            AraSecenekleri(ara)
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
        Panel.KutuphaneSira -> Column(Modifier.selectableGroup()) {
            KutuphaneSirasi.entries.forEach { sira ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .selectable(selected = kutuphane.sira == sira, role = Role.RadioButton, onClick = {
                            kutuphane.sira = sira
                            onClose()
                        }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = kutuphane.sira == sira, onClick = null)
                    Spacer(Modifier.width(MehazTokens.Space.M.dp))
                    Text(sira.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        is Panel.Kitap -> {
            val baglam = LocalContext.current
            val k = Kitaplar.kitap(panel.id)
            if (k == null) {
                Text("Kitap bulunamadı.", style = MaterialTheme.typography.bodyLarge)
            } else {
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

/** Araştır + panelinin alt sayfaları (K39). */
private enum class AraSayfasi { TUR, ESLESME, KAPSAM, MUELLIF, ESER, DIL, KALITE, ARACLAR }

/**
 * Ara kutusundaki + ve hap (K39): üstte Arama | MİM, altında açılır satırlar. Her satır seçili değeri gösterir;
 * dokununca aynı panelde aramalı liste açılır. Henüz gelmemiş seçenekler soluk ve sürüm etiketli, seçilemez.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AraSecenekleri(ara: AraState) {
    val context = LocalContext.current
    val kitaplar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    var sayfa by rememberSaveable { mutableStateOf<AraSayfasi?>(null) }
    BackHandler(enabled = sayfa != null) { sayfa = null }
    val geri = { sayfa = null }

    when (sayfa) {
        AraSayfasi.TUR -> {
            AltSayfaBasligi("Arama türü", onGeri = geri)
            // Görev 6.3: Hibrit yalnız anlam modeli etkinse seçilir; açılışta her zaman Lafız (K27).
            val anlam = tr.mehaz.app.anlam.AnlamDizinleyici.durum
            val hibritVar = anlam !is tr.mehaz.app.anlam.AnlamDurumu.ModelYok &&
                remember(anlam) { tr.mehaz.app.anlam.AnlamMotoru.kimlik(context) != null }
            Column(Modifier.selectableGroup()) {
                TekSecimSatiri("Lafız", secili = ara.tur == AramaTuru.LAFIZ, onClick = {
                    ara.tur = AramaTuru.LAFIZ
                    sayfa = null
                }, aciklama = "Kelimesi kelimesine arama; bütün geçtiği yerler")
                TekSecimSatiri(
                    "Hibrit",
                    secili = ara.tur == AramaTuru.HIBRIT,
                    onClick = {
                        if (hibritVar) {
                            ara.tur = AramaTuru.HIBRIT
                            sayfa = null
                        } else {
                            // K42: düğme sessiz kalmaz.
                            android.widget.Toast.makeText(context, "Önce Müzakere › Ayarlar › Anlam modeli ekle ve etkinleştir.", android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                    aciklama = if (hibritVar) "Kelime + anlam: aynı kelime geçmese de yakın anlamlı pasajlar · " + anlamDurumMetni(anlam)
                    else "Anlam araması için model gerekli (Müzakere › Ayarlar › Anlam modeli)",
                )
                // Görev 6.4: Nakil modelsiz de çalışır (adaylar Lafız'dan); model etkinse anlam adayları da kapıya girer.
                TekSecimSatiri(
                    "Nakil",
                    secili = ara.tur == AramaTuru.NAKIL,
                    onClick = {
                        ara.tur = AramaTuru.NAKIL
                        sayfa = null
                    },
                    aciklama = "Yalnız kitaptan, kontrolden geçen özgün pasajlar; eser başına en çok 3, yorum yok" +
                        if (hibritVar) " · kelime + anlam" else " · kelime eşleşmesiyle (anlam modeli yok)",
                )
            }
            return
        }
        AraSayfasi.ESLESME -> {
            AltSayfaBasligi("Eşleşme", onGeri = geri)
            Column(Modifier.selectableGroup()) {
                LafizKipi.entries.forEach { kip ->
                    TekSecimSatiri(
                        kip.label,
                        secili = ara.kip == kip,
                        onClick = {
                            ara.kip = kip
                            sayfa = null
                        },
                        aciklama = if (kip == LafizKipi.TAM) "İfade bir bütün olarak geçmeli" else "Her kelime aynı sayfada, sırası önemsiz",
                    )
                }
            }
            return
        }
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
        AraSayfasi.DIL -> {
            val s = ara.suzgec
            AltSayfaBasligi("Dil", onGeri = geri)
            Column(Modifier.selectableGroup()) {
                TekSecimSatiri("Tümü", secili = s.diller.isEmpty(), sayi = kitaplar.size, onClick = {
                    ara.suzgec = s.copy(diller = emptySet())
                    sayfa = null
                })
                AramaSuzgeci.DILLER.forEach { (kod, ad) ->
                    TekSecimSatiri(ad, secili = s.diller == setOf(kod), sayi = kitaplar.count { it.dil == kod }, onClick = {
                        ara.suzgec = s.copy(diller = setOf(kod))
                        sayfa = null
                    })
                }
            }
            return
        }
        AraSayfasi.KALITE -> {
            AltSayfaBasligi("Kaynak kalitesi", onGeri = geri)
            GelecekNotu(GelecekSecenekler.V3)
            Column(Modifier.selectableGroup()) {
                GelecekSecenekler.kaynakKalitesi.forEach {
                    TekSecimSatiri(it.ad, secili = false, onClick = {}, aciklama = it.aciklama, etiket = it.etiket)
                }
            }
            return
        }
        AraSayfasi.ARACLAR -> {
            AltSayfaBasligi("İlmî araçlar", onGeri = geri)
            GelecekNotu(GelecekSecenekler.SONRA)
            GelecekSecenekler.ilmiAraclar.forEach {
                TekSecimSatiri(it.ad, secili = false, onClick = {}, aciklama = it.aciklama, etiket = it.etiket)
            }
            return
        }
        null -> Unit
    }

    val s = ara.suzgec
    SecenekGrubu("Arama")
    SecenekSatiri("Arama türü", ara.tur.label, onClick = { sayfa = AraSayfasi.TUR })
    SecenekAyraci()
    SecenekSatiri("Eşleşme", ara.kip.label, onClick = { sayfa = AraSayfasi.ESLESME })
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
    SecenekAyraci()
    SecenekSatiri(
        "Dil",
        if (s.diller.isEmpty()) "Tümü" else AramaSuzgeci.DILLER.filter { it.first in s.diller }.joinToString(", ") { it.second },
        onClick = { sayfa = AraSayfasi.DIL },
    )
    SecenekAyraci()
    SecenekSatiri("Kaynak kalitesi", "Tümü", onClick = { sayfa = AraSayfasi.KALITE }, etiket = GelecekSecenekler.V3)

    SecenekGrubu("Daha sonra")
    SecenekSatiri(
        "İlmî araçlar",
        GelecekSecenekler.ilmiAraclar.joinToString(" · ") { it.ad },
        onClick = { sayfa = AraSayfasi.ARACLAR },
        etiket = GelecekSecenekler.SONRA,
    )

    SecenekGrubu("Geçmiş")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .toggleable(value = AramaGecmisi.acik, role = Role.Switch, onValueChange = { AramaGecmisi.acikYap(context, it) }),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Son aramaları hatırla", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Yalnız bu telefonda tutulur. Kapatınca liste silinir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = AramaGecmisi.acik, onCheckedChange = null)
    }
    if (AramaGecmisi.liste.isNotEmpty()) {
        TextButton(onClick = { AramaGecmisi.temizle(context) }) { Text("Geçmişi sil (${AramaGecmisi.liste.size})") }
    }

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
    /** "Tümü" satırı (boş seçim = hepsi). Mim Mütalaa'da yok: boş seçim "kitap seçilmedi" demektir. */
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
    OutlinedButton(onClick = onDuzenle, modifier = Modifier.fillMaxWidth()) { Text("Bilgileri düzenle") }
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
