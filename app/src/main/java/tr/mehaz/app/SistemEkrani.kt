package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tr.mehaz.app.core.database.sistem.GuvenliIslem
import tr.mehaz.app.core.database.sistem.KayitTuru
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.kutuphane.Sistem.mb

private val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

/** Etiket solda, ölçülen değer sağda. */
@Composable
private fun DegerSatiri(etiket: String, deger: String) {
    Row(bosluk.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(etiket, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(deger, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Kucuk(metin: String, modifier: Modifier = bosluk) {
    Not(metin, modifier)
}

/** Menü › Sistem (Görev 4.3): sağlık, cihaz, veritabanı, temizlik, kayıtlar. Bütün değerler ölçülür. */
@Composable
fun SistemSayfasi(onModelDenemesi: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val islem = Sistem.islem
    LaunchedEffect(islem) {
        if (islem is Sistem.Islem.Bitti && islem.basarili) {
            delay(4_000)
            Sistem.islemiKapat()
        }
    }
    var dizinOnayi by rememberSaveable { mutableStateOf(false) }

    // Süren veya biten işlem: en üstte.
    when (islem) {
        is Sistem.Islem.Suruyor -> IlerlemeDugmesi(islem.yazi, null, null)
        is Sistem.Islem.Bitti -> SonucSatiri(islem.yazi, islem.basarili)
        Sistem.Islem.Bos -> Unit
    }

    if (ozet == null) {
        Kucuk("Ölçülüyor…", Modifier)
        return
    }

    SectionTitle("Sağlık")
    CardColumn {
        if (ozet.sorunlar.isEmpty()) {
            SonucSatiri("Sorun görünmüyor", basarili = true, modifier = bosluk)
            Kucuk("Boş yer, arama dizini, son denetim ve son 7 günün çökmeleri denetlendi.")
        }
        ozet.sorunlar.forEach { s ->
            Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
                SonucSatiri(s.kod.baslik, basarili = false)
                Kucuk(s.kanit, Modifier)
                Kucuk(s.kod.aciklama, Modifier)
                s.kod.islemler.forEach { i ->
                    when (i) {
                        GuvenliIslem.DIZINI_YENIDEN_KUR ->
                            OutlinedButton(onClick = { dizinOnayi = true }, enabled = islem !is Sistem.Islem.Suruyor) { Text(i.ad) }
                        GuvenliIslem.VERITABANINI_DENETLE ->
                            OutlinedButton(onClick = { Sistem.denetle(context) }, enabled = islem !is Sistem.Islem.Suruyor) { Text("Yeniden denetle") }
                        GuvenliIslem.TEMIZLIK -> Kucuk("Yer açmak için aşağıdaki Temizlik bölümünü kullan.", Modifier)
                        GuvenliIslem.YEDEK_AL -> Kucuk("Yedek: Ayarlar › Yedek ve gizlilik.", Modifier)
                    }
                }
            }
        }
    }

    // 1.23.0 (K64): telefon bilgisi yalnız burada (model sayfalarındaki tekrarı kalktı).
    SectionTitle("Telefon")
    CardColumn {
        val c = ozet.cihaz
        DegerSatiri("Cihaz", c.model)
        DegerSatiri("Sürüm", c.android)
        DegerSatiri("Bellek", "${mb(c.ramBos)} boş / ${mb(c.ramToplam)}")
        DegerSatiri("Depolama", "${mb(c.diskBos)} boş / ${mb(c.diskToplam)}")
        if (c.pil != null) DegerSatiri("Pil", "%${c.pil}" + (c.pilIsisi?.let { " · " + String.format(java.util.Locale.forLanguageTag("tr"), "%.1f °C", it) } ?: ""))
    }

    SectionTitle("Veritabanı")
    CardColumn {
        DegerSatiri("Motor", "${ozet.motor} · şema ${ozet.semaSurumu}")
        ozet.depolama.dagilim?.let { DegerSatiri("Boyut", mb(it.toplam + ozet.depolama.bekleyen)) }
        Row(bosluk) {
            OutlinedButton(onClick = { Sistem.denetle(context) }, enabled = islem !is Sistem.Islem.Suruyor, modifier = Modifier.fillMaxWidth()) {
                Text("Veritabanını ve dizini denetle")
            }
        }
    }

    DepolamaKarti()
    TemizlikKarti(ozet, islem)
    KayitlarKarti(ozet)

    SectionTitle("Araçlar")
    CardColumn {
        // Görev 6.1: çalışan ölçüm aracı (önizleme değil); 1.23.0'da Mim'den buraya taşındı.
        OnizlemeSatiri("Model denemesi", "Hız, bellek ve ısı ölçümü", null, onClick = onModelDenemesi)
    }

    if (dizinOnayi) {
        AlertDialog(
            onDismissRequest = { dizinOnayi = false },
            title = { Text("Arama dizini yeniden kurulsun mu?") },
            text = {
                Text(
                    "Dizin silinir ve kitaplardan baştan hazırlanır; bu birkaç dakika sürer ve o sırada arama eksik sonuç verebilir. Kitaplara, notlara ve ayarlara dokunulmaz.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dizinOnayi = false
                    Sistem.dizinYenidenKur(context)
                }) { Text("Yeniden kur") }
            },
            dismissButton = { TextButton(onClick = { dizinOnayi = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun TemizlikKarti(ozet: Sistem.Ozet, islem: Sistem.Islem) {
    val context = LocalContext.current
    // Seçim: kategori kimliği → seçili. Yoksa kategorinin varsayılanı.
    var secim by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var onay by rememberSaveable { mutableStateOf(false) }
    val secilen = ozet.kategoriler.filter { secim[it.kimlik] ?: it.varsayilan }
    val toplam = secilen.sumOf { it.bayt }

    SectionTitle("Temizlik")
    CardColumn {
        if (ozet.kategoriler.isEmpty()) {
            SonucSatiri("Temizlenecek dosya yok", basarili = true, modifier = bosluk)
        }
        ozet.kategoriler.forEach { k ->
            val secili = secim[k.kimlik] ?: k.varsayilan
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .toggleable(value = secili, role = Role.Checkbox, onValueChange = { secim = secim + (k.kimlik to it) })
                    .padding(horizontal = MehazTokens.Space.S.dp, vertical = MehazTokens.Space.XS.dp),
            ) {
                Checkbox(checked = secili, onCheckedChange = null)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(k.ad, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(mb(k.bayt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(k.aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (ozet.isSuruyor) Kucuk("Bir iş sürdüğü için geçici dosyalar şimdi gösterilmiyor.")
        if (ozet.kategoriler.isNotEmpty()) {
            Row(bosluk) {
                OutlinedButton(
                    onClick = { onay = true },
                    enabled = secilen.isNotEmpty() && islem !is Sistem.Islem.Suruyor,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (secilen.isEmpty()) "Temizle" else "Temizle · ${mb(toplam)}") }
            }
        }
        Kucuk("Kitaplar, notlar, ayarlar ve her türün en yeni güvenlik kopyası korunur.")
    }

    if (onay) {
        AlertDialog(
            onDismissRequest = { onay = false },
            title = { Text("Temizlensin mi?") },
            text = {
                Text(
                    secilen.joinToString("\n") { "• ${it.ad}: ${it.dosyalar.size} dosya, ${mb(it.bayt)}" } +
                        "\n\nKitapların, notların ve ayarların etkilenmez.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onay = false
                    Sistem.temizle(context, secilen.map { it.kimlik }.toSet())
                    secim = emptyMap()
                }) { Text("Temizle") }
            },
            dismissButton = { TextButton(onClick = { onay = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun KayitlarKarti(ozet: Sistem.Ozet) {
    val context = LocalContext.current
    var hepsi by rememberSaveable { mutableStateOf(false) }
    val disari = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) Sistem.disaAktar(context, uri)
    }
    val bicim = remember { java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale.forLanguageTag("tr")) }

    SectionTitle("Kayıtlar")
    CardColumn {
        if (ozet.kayitlar.isEmpty()) Kucuk("Henüz kayıt yok.")
        val gorunen = if (hepsi) ozet.kayitlar else ozet.kayitlar.take(8)
        gorunen.forEach { o ->
            val t = o.tanim ?: return@forEach
            Row(bosluk.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SonucSatiri(t.baslik, basarili = t.tur == KayitTuru.ISLEM, modifier = Modifier.weight(1f))
                Text(bicim.format(java.util.Date(o.zaman)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (ozet.kayitlar.size > 8) {
            TextButton(onClick = { hepsi = !hepsi }, modifier = Modifier.padding(horizontal = MehazTokens.Space.S.dp)) {
                Text(if (hepsi) "Daha az göster" else "Tümünü göster (${ozet.kayitlar.size})")
            }
        }
        if (ozet.kayitlar.isNotEmpty()) {
            Row(bosluk) {
                OutlinedButton(onClick = {
                    val gun = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(java.util.Date())
                    disari.launch("mehaz-sistem-kaydi-$gun.txt")
                }, modifier = Modifier.fillMaxWidth()) { Text("Kaydı dışa aktar") }
            }
        }
        Kucuk("14 gün saklanır. Kitap adı, not, arama ve dosya yolu yazılmaz.")
    }
}

/** Kütüphane ⚙ › Depolama (Görev 4.3): veritabanının içindeki gerçek dağılım ve dosya boyutları. */
@Composable
fun DepolamaKarti() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val o = Sistem.ozet?.depolama

    SectionTitle("Depolama")
    CardColumn {
        if (o == null) {
            Kucuk("Ölçülüyor…")
            return@CardColumn
        }
        val d = o.dagilim
        if (d != null) {
            DegerSatiri("Kitaplar", mb(d.kitaplar))
            DegerSatiri("Arama dizini", mb(d.aramaDizini))
            DegerSatiri("Notlar ve ayarlar", mb(d.kisisel))
            if (d.bos + d.diger + o.bekleyen > 1L shl 20) DegerSatiri("Veritabanında diğer", mb(d.bos + d.diger + o.bekleyen))
        }
        if (o.guvenlikKopyalari > 0) DegerSatiri("Güvenlik kopyaları", mb(o.guvenlikKopyalari))
        if (o.gecici > 0) DegerSatiri("Geçici dosyalar", mb(o.gecici))
        DegerSatiri("Telefonda boş yer", mb(o.bosYer))
    }
}
