package tr.mehaz.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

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
            DalSecimi(kutuphane.dallar, sayac = { KutuphaneListesi.dalSayisi(kitaplar, it) }, onChange = { kutuphane.dallar = it })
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
                )
            }
        }
    }
}

@Composable
private fun SecimSatiri(label: String, aciklama: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (aciklama != null) {
                Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PanelBolumBasligi(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.XS.dp),
    )
}

/**
 * Ara kutusundaki + ve hap: arama türü, eşleşme, kapsam (kitaplar), ilim dalı, geçmiş.
 * Hibrit ve Nakil v2.0'da buraya eklenir (bu sürümde görünmez, URUN.md Görünürlük).
 */
@Composable
private fun AraSecenekleri(ara: AraState) {
    val context = LocalContext.current
    val kitaplar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    PanelBolumBasligi("Arama türü")
    Column(Modifier.selectableGroup()) {
        SecimSatiri("Lafız", "Kelimesi kelimesine arama", selected = true, onClick = {})
    }
    PanelBolumBasligi("Eşleşme")
    Column(Modifier.selectableGroup()) {
        LafizKipi.entries.forEach { kip ->
            SecimSatiri(
                kip.label,
                if (kip == LafizKipi.TAM) "İfade bir bütün olarak geçmeli" else "Her kelime aynı sayfada, sırası önemsiz",
                selected = ara.kip == kip,
                onClick = { ara.kip = kip },
            )
        }
    }
    // Kapsam = ilim dalı seçimi (K32): hiçbiri seçili değilse bütün kitaplar. Tek kitap kapsamı yalnız
    // okuyucudaki "Kitapta ara" ile gelir; burada gösterilir ve kaldırılabilir.
    DalSecimi(
        ara.dallar,
        baslik = "Kapsam",
        aciklama = "Hiçbiri seçili değilse bütün kitaplarda aranır.",
        sayac = { dalId -> KutuphaneListesi.dalSayisi(kitaplar, dalId) },
        onChange = {
            ara.dallar = it
            ara.kitaplar = emptySet()
        },
        ust = {
            val tek = kitaplar.filter { it.id in ara.kitaplar }
            if (tek.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)) {
                    Text(
                        "Yalnız şu kitapta: " + tek.joinToString(", ") { it.baslik },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { ara.kitaplar = emptySet() }) { Text("Kaldır") }
                }
            }
        },
    )
    SuzgecSecimi(ara, kitaplar)
    PanelBolumBasligi("Geçmiş")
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
}

/**
 * Kapsam'ın altında süzgeç (Görev 4.4, ARAMA.md 4): dil, müellif, eser. Başlık içinde "veya", başlıklar arası "ve".
 * Eser listesi diğer seçimlere (kapsam, müellif, dil) uyan kitapları gösterir; seçili olanlar hep görünür.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuzgecSecimi(ara: AraState, kitaplar: List<tr.mehaz.app.core.database.kitap.KitapKaydi>) {
    if (kitaplar.isEmpty()) return
    val s = ara.suzgec
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { PanelBolumBasligi("Süzgeç") }
        TextButton(onClick = { ara.suzgec = AramaSuzgeci() }, enabled = !s.bos) { Text("Temizle") }
    }
    Text(
        "Müellif, eser veya dil seç; hiçbiri seçili değilse süzülmez.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val bosluk = Modifier.padding(vertical = MehazTokens.Space.XS.dp)
    val diller = AramaSuzgeci.DILLER.filter { (kod, _) -> kitaplar.any { it.dil == kod } }
    if (diller.size > 1 || s.diller.isNotEmpty()) {
        Text("Dil", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = MehazTokens.Space.S.dp))
        FlowRow(bosluk, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            diller.forEach { (kod, ad) ->
                val on = kod in s.diller
                FilterChip(
                    selected = on,
                    onClick = { ara.suzgec = s.copy(diller = if (on) s.diller - kod else s.diller + kod) },
                    label = { Text("$ad (${kitaplar.count { it.dil == kod }})") },
                )
            }
        }
    }
    Text("Müellif", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = MehazTokens.Space.S.dp))
    FlowRow(bosluk, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        AramaSuzgeci.muellifler(kitaplar).forEach { (m, sayi) ->
            val on = m in s.muellifler
            FilterChip(
                selected = on,
                onClick = { ara.suzgec = s.copy(muellifler = if (on) s.muellifler - m else s.muellifler + m) },
                label = { Text("${AramaSuzgeci.muellifAdi(m)} ($sayi)") },
            )
        }
    }
    val dalKapsami = SonucDuzeni.kapsam(kitaplar, ara.kitaplar, ara.dallar) ?: kitaplar
    val adaylar = s.copy(eserler = emptySet()).uygula(dalKapsami)
    val gorunen = kitaplar.filter { it in adaylar || it.id in s.eserler }
    Text("Eser", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = MehazTokens.Space.S.dp))
    if (gorunen.isEmpty()) {
        Text(
            "Kapsamda bu seçime uyan eser yok.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    FlowRow(bosluk, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        gorunen.forEach { k ->
            val on = k.id in s.eserler
            FilterChip(
                selected = on,
                onClick = { ara.suzgec = s.copy(eserler = if (on) s.eserler - k.id else s.eserler + k.id) },
                label = { Text(listOfNotNull(k.baslik, k.cilt).joinToString(" · ")) },
            )
        }
    }
}

/** Açılır ilim dalı listesi: ana dal kutusu (tamamı / kısmen / hiç) + ok ile alt dallar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DalSecimi(
    secili: Set<String>,
    sayac: (String) -> Int,
    onChange: (Set<String>) -> Unit,
    baslik: String = "İlim dalı",
    aciklama: String? = null,
    ust: @Composable () -> Unit = {},
) {
    var acik by remember { mutableStateOf(setOf<String>()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { PanelBolumBasligi(baslik) }
        TextButton(onClick = { onChange(emptySet()) }, enabled = secili.isNotEmpty()) { Text("Temizle") }
    }
    if (aciklama != null) {
        Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ust()
    IlimDallari.all.forEach { dal ->
        val durum = IlimDallari.secim(dal, secili)
        val genis = dal.id in acik
        val eserSayisi = sayac(dal.id)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .toggleable(
                        value = durum == IlimDallari.Secim.TAMAMI,
                        role = Role.Checkbox,
                        onValueChange = { onChange(IlimDallari.anaDalDegistir(dal, secili)) },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TriStateCheckbox(
                    state = when (durum) {
                        IlimDallari.Secim.YOK -> ToggleableState.Off
                        IlimDallari.Secim.KISMEN -> ToggleableState.Indeterminate
                        IlimDallari.Secim.TAMAMI -> ToggleableState.On
                    },
                    onClick = null,
                )
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Text(dal.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (eserSayisi > 0) {
                    Text(
                        "$eserSayisi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = { acik = if (genis) acik - dal.id else acik + dal.id }) {
                Icon(
                    painterResource(MehazIcons.chevronRight),
                    contentDescription = if (genis) "${dal.title} alt dallarını gizle" else "${dal.title} alt dallarını göster",
                    modifier = Modifier.size(20.dp).rotate(if (genis) -90f else 90f),
                )
            }
        }
        if (genis) {
            FlowRow(
                modifier = Modifier.padding(start = 40.dp, bottom = MehazTokens.Space.S.dp),
                horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
            ) {
                dal.children.forEach { alt ->
                    val on = alt.id in secili
                    FilterChip(
                        selected = on,
                        onClick = { onChange(if (on) secili - alt.id else secili + alt.id) },
                        label = { Text(alt.title) },
                    )
                }
            }
        }
    }
}

/** Kitap ayrıntısı: kapak, bilgi, ilerleme; Oku ve Bilgileri düzenle (Görev 2.3). */
@Composable
private fun KitapAyrintisi(k: KitapKaydi, onOku: () -> Unit, onDuzenle: () -> Unit, onSil: () -> Unit) {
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
