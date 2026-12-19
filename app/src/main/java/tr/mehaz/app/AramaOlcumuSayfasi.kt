package tr.mehaz.app

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.mim.AramaAyari
import tr.mehaz.app.mim.AramaOlcumu
import tr.mehaz.app.mim.AramaOlcumu.Grup
import tr.mehaz.app.mim.AramaOlcumu.Yontem
import tr.mehaz.app.mim.AramaOlcumuIsi
import java.util.Locale

/**
 * Ayarlar › Arama ölçümü (1.24.1, K67; 1.25.0 iz zinciri, yöntem seçimi, dosya, geçmiş). Çalışan bir ölçüm aracıdır
 * (önizleme değil): kullanıcının soruları ve beklenen kitap/sayfaları; her soru seçilen yöntemlerle aranır, doğru
 * pasajın sırası, kanallardaki sırası ve ilk kayıp noktası gösterilir. Üstte Sor'un arama yöntemi.
 */
@Composable
fun ColumnScope.AramaOlcumuSayfasi() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { AramaOlcumuIsi.yukle(context) }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
    var secili by remember { mutableStateOf(AramaAyari.secili(context)) }

    val raf = Kitaplar.liste as? KitapListesi.Hazir
    val kitaplar = raf?.kitaplar.orEmpty()
    val hepsi = remember(raf) { raf?.kitaplar.orEmpty() + raf?.arsiv.orEmpty() }
    val adlar = remember(hepsi) { hepsi.associate { it.id to (it.baslik to it.muellif) } }
    val arapca = remember(hepsi) { hepsi.filter { it.dil == "ar" }.map { it.id }.toSet() }
    val sorular = AramaOlcumuIsi.sorular
    val sonuclar = AramaOlcumuIsi.sonuclar
    val ilerleme = AramaOlcumuIsi.ilerleme

    // Ölçüm sürerken ekran kapanmasın.
    val view = LocalView.current
    DisposableEffect(ilerleme != null) {
        view.keepScreenOn = ilerleme != null
        onDispose { view.keepScreenOn = false }
    }

    val sorulariKaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val metin = AramaOlcumu.tsvYaz(AramaOlcumuIsi.sorular) { adlar[it]?.first }
        dosyayaYaz(context, uri, metin, "Sorular kaydedildi.", "Sorular kaydedilemedi.")
    }
    val sonuclariKaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        dosyayaYaz(context, uri, AramaOlcumuIsi.csv(), "Sonuçlar kaydedildi.", "Sonuçlar kaydedilemedi.")
    }
    val sorulariAl = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val metin = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
        if (metin == null) {
            Toast.makeText(context, "Dosya okunamadı.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        val (yeni, atlanan) = AramaOlcumu.tsvOku(metin)
        // Aynı soru iki kez eklenmez.
        val var0 = AramaOlcumuIsi.sorular.map { it.soru }.toSet()
        val eklenen = yeni.filter { it.soru !in var0 }
        AramaOlcumuIsi.kaydet(context, AramaOlcumuIsi.sorular + eklenen)
        Toast.makeText(
            context,
            "${eklenen.size} soru eklendi" + (if (atlanan > 0) " · $atlanan satır anlaşılmadı" else "") +
                (if (yeni.size > eklenen.size) " · ${yeni.size - eklenen.size} soru zaten vardı" else "") + ".",
            Toast.LENGTH_LONG,
        ).show()
    }

    SectionTitle("Sor'un arama yöntemi")
    CardColumn {
        Yontem.entries.forEach { y ->
            SecimSatiri(y.ad, y.aciklama, secili == y) {
                secili = y
                AramaAyari.yaz(context, y)
            }
        }
        Not("Sözlük kaynak değildir: yalnız aramaya terim verir; kart her zaman kitaptaki pasajdır. Hangisinin iyi olduğunu aşağıdaki ölçümle gör.")
    }

    SectionTitle("Ölçüm soruları")
    Not("Sorunun cevabının hangi kitapta, hangi sayfada olduğunu yaz. Beklenen yer eklemezsen kontrol sorusu sayılır (kütüphanede cevabı yok: kart gelmemeli). Ayar grubundaki sorularla en iyi yöntem seçilir; rapor grubu yalnız sonucu doğrular. Sorular yalnız bu telefonda saklanır.")
    sorular.forEachIndexed { i, s ->
        CardColumn {
            Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
                Text("${i + 1}. ${s.soru}", style = MaterialTheme.typography.bodyLarge)
                Not("Grup: ${s.grup.ad}" + (if (s.ibare.isNotBlank()) " · Cevap ibaresi: ${s.ibare}" else ""), Modifier)
                if (s.kontrol) {
                    Not("Kontrol sorusu", Modifier)
                } else {
                    s.beklenen.forEach { b ->
                        Not("Beklenen: ${adlar[b.kitap]?.first ?: "Kütüphanede yok"} · s. ${AramaOlcumu.sayfaYazisi(b.sayfalar)}", Modifier)
                    }
                }
                sonuclar.forEach { (y, l) ->
                    val r = l.getOrNull(i) ?: return@forEach
                    val iyi = if (s.kontrol) r.secilen == 0 && r.hata == null else r.ilkBeste
                    Text(
                        "${if (iyi) "✓" else "✗"} ${y.ad}: ${r.kayip(s.kontrol)} · Arapça kart ${r.arapca} · ${"%.1f".format(r.sureMs / 1000.0)} sn" +
                            when (r.ibareVar) { true -> " · ibare kartta"; false -> " · ibare kartta yok"; null -> "" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (iyi) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                    if (!s.kontrol && r.kanalSirasi.isNotEmpty()) Not("Kanallarda sıra: ${r.kanalYazisi()}", Modifier.padding(start = MehazTokens.Space.M.dp))
                    if (r.iz.isNotEmpty()) Not(r.iz, Modifier.padding(start = MehazTokens.Space.M.dp))
                }
                Row {
                    TextButton(onClick = {
                        val g = if (s.grup == Grup.AYAR) Grup.RAPOR else Grup.AYAR
                        AramaOlcumuIsi.kaydet(context, sorular.mapIndexed { j, x -> if (j == i) x.copy(grup = g) else x })
                    }, enabled = ilerleme == null) { Text(if (s.grup == Grup.AYAR) "Rapor grubuna al" else "Ayar grubuna al") }
                    TextButton(onClick = { AramaOlcumuIsi.kaydet(context, sorular.filterIndexed { j, _ -> j != i }) }, enabled = ilerleme == null) { Text("Sil") }
                }
            }
        }
    }

    SoruEkle(kitaplar.map { it.id to it.baslik }, enabled = ilerleme == null) { yeniSoru ->
        AramaOlcumuIsi.kaydet(context, sorular + yeniSoru)
    }

    SectionTitle("Dosya")
    CardColumn {
        Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            OutlinedButton(onClick = { sorulariKaydet.launch("mehaz-olcum-sorulari.tsv") }, enabled = sorular.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Text("Soruları dosyaya kaydet")
            }
            OutlinedButton(onClick = { sorulariAl.launch(arrayOf("text/*", "application/octet-stream")) }, enabled = ilerleme == null, modifier = Modifier.fillMaxWidth()) {
                Text("Dosyadan soru ekle")
            }
            OutlinedButton(
                onClick = { sonuclariKaydet.launch("mehaz-olcum-sonuclari.csv") },
                enabled = ilerleme == null && sonuclar.values.any { l -> l.any { it != null } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Sonuçları dosyaya kaydet (tablo)") }
            Not("Dosya senin seçtiğin yere yazılır; uygulama ağa çıkmaz. Soru dosyası her sürümde aynı soru setiyle ölçmek içindir.", Modifier)
        }
    }

    SectionTitle("Ölç")
    CardColumn {
        Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text("Ölçülecek yöntemler", style = MaterialTheme.typography.labelLarge)
            Yontem.entries.forEach { y ->
                val acik = y in AramaOlcumuIsi.secilenler
                Row(
                    Modifier.fillMaxWidth().heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                        .toggleable(value = acik, enabled = ilerleme == null, role = Role.Checkbox) {
                            AramaOlcumuIsi.secilenler = if (it) AramaOlcumuIsi.secilenler + y else AramaOlcumuIsi.secilenler - y
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = acik, onCheckedChange = null, enabled = ilerleme == null)
                    Text(y.ad, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = MehazTokens.Space.S.dp))
                }
            }
            if (ilerleme != null) {
                Text(ilerleme, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { AramaOlcumuIsi.durdur() }) { Text("Durdur") }
            } else {
                Button(
                    onClick = { AramaOlcumuIsi.olc(context, adlar, arapca) },
                    enabled = sorular.isNotEmpty() && AramaOlcumuIsi.secilenler.isNotEmpty(),
                ) { Text("Ölç (${AramaOlcumuIsi.secilenler.size} yöntemle)") }
                Not("Her soru bütün kütüphanede (arşiv hariç) seçilen her yöntemle aranır. Anlam modeli ve dizin hazır olmalı. Uzun sürebilir; ekran açık kalır.", Modifier)
            }
            AramaOlcumuIsi.model?.let { Not("Anlam modeli: $it", Modifier) }
            if (AramaOlcumuIsi.model?.contains("qwen", ignoreCase = true) == true) {
                Not("Qwen3-Embedding'de anlam eşikleri EmbeddingGemma'ya göre ayarlı; iki modeli aynı sorularla ölçüp geçmişte karşılaştır.", Modifier)
            }
            val gruplar = sorular.map { it.grup }.toSet()
            val ayrik = gruplar.size > 1
            for (g in if (ayrik) listOf(Grup.AYAR, Grup.RAPOR) else listOf(null)) {
                if (g != null) Text("${g.ad} grubu", style = MaterialTheme.typography.labelLarge)
                sonuclar.forEach { (y, l) ->
                    val o = AramaOlcumu.ozet(sorular, l, { it in arapca }, g)
                    if (o.beklenenli + o.kontrol > 0) Text(ozetYazisi(y, o), style = MaterialTheme.typography.bodySmall)
                }
            }
            // En iyi yöntem ayar grubuna göre (ayar sorusu yoksa hepsine göre).
            val olculdu = ilerleme == null && sonuclar.isNotEmpty() && sonuclar.values.all { l -> l.all { it != null } }
            val enIyi = if (olculdu) {
                val g = if (Grup.AYAR in gruplar) Grup.AYAR else null
                AramaOlcumu.enIyi(sonuclar.mapValues { (_, l) -> AramaOlcumu.ozet(sorular, l, { it in arapca }, g) }.filterValues { it.beklenenli + it.kontrol > 0 })
            } else null
            if (enIyi != null) {
                Button(onClick = {
                    secili = enIyi
                    AramaAyari.yaz(context, enIyi)
                    Toast.makeText(context, "Sor artık \"${enIyi.ad}\" ile arar.", Toast.LENGTH_SHORT).show()
                }, enabled = secili != enIyi) { Text(if (secili == enIyi) "Sor zaten bunu kullanıyor: ${enIyi.ad}" else "En iyisini Sor'da kullan: ${enIyi.ad}") }
            }
        }
    }

    val gecmis = AramaOlcumuIsi.gecmis
    if (gecmis.isNotEmpty()) {
        SectionTitle("Ölçüm geçmişi")
        CardColumn {
            Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
                Not("Yalnız sayılar saklanır. Farklı anlam modellerini ya da sürümleri aynı soru setiyle karşılaştırmak için.", Modifier)
                gecmis.takeLast(GECMIS_GOSTER).reversed().forEach { g ->
                    val ad = Yontem.adla(g.yontem)?.ad ?: g.yontem
                    Text(
                        "${g.tarih} · ${g.surum} · ${g.model} · $ad: ilk 5'te ${g.ilkBes}/${g.beklenenli} · MRR ${"%.2f".format(TR, g.mrr)}" +
                            (if (g.kontrol > 0) " · kontrol ${g.kontrolDogru}/${g.kontrol}" else "") + " · ${g.soru} soru",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = { AramaOlcumuIsi.gecmisiSil(context) }, enabled = ilerleme == null) { Text("Geçmişi sil") }
            }
        }
    }
}

private val TR = Locale.forLanguageTag("tr")
private const val GECMIS_GOSTER = 21

private fun ozetYazisi(y: Yontem, o: AramaOlcumu.Ozet): String = buildString {
    append("${y.ad}: ilk 5'te ${o.ilkBes}/${o.beklenenli}")
    if (o.beklenenli > 0) {
        append(" · ilk 1 ${o.ilkBir} · ilk 3 ${o.ilkUc} · ilk 10 ${o.ilkOn} · MRR ${"%.2f".format(TR, o.mrr)}")
        append(" · doğru kart seçilmedi ${o.yanlisRet}")
    }
    if (o.arapcaBeklenen > 0) append(" · Arapça cevaplı ilk 5 ${o.arapcaIlkBes}/${o.arapcaBeklenen}")
    if (o.ibareli > 0) append(" · ibare kartta ${o.ibare}/${o.ibareli}")
    if (o.kontrol > 0) append(" · kontrol ${o.kontrolDogru}/${o.kontrol} (yanlış kabul ${o.yanlisKabul})")
    append(" · Arapça kart gelen ${o.arapcaGelen} soru")
    append(" · süre p50 ${"%.1f".format(TR, o.p50Ms / 1000.0)} sn, p95 ${"%.1f".format(TR, o.p95Ms / 1000.0)} sn")
}

private fun dosyayaYaz(context: android.content.Context, uri: android.net.Uri, metin: String, iyi: String, kotu: String) {
    val ok = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(metin.toByteArray(Charsets.UTF_8)) } != null }.getOrDefault(false)
    // Yazılamadıysa seçicinin oluşturduğu boş dosya bırakılmaz.
    if (!ok) runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
    Toast.makeText(context, if (ok) iyi else kotu, Toast.LENGTH_SHORT).show()
}

@Composable
private fun SecimSatiri(baslik: String, aciklama: String, secili: Boolean, onSec: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .selectable(selected = secili, role = Role.RadioButton, onClick = onSec)
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = secili, onClick = null)
        Column(Modifier.weight(1f).padding(start = MehazTokens.Space.S.dp)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge)
            Not(aciklama, Modifier)
        }
    }
}

/** Yeni ölçüm sorusu: soru, beklenen kitap ve sayfalar (birden çok yer eklenebilir), cevap ibaresi ve grup. */
@Composable
private fun SoruEkle(kitaplar: List<Pair<String, String>>, enabled: Boolean, onEkle: (AramaOlcumu.Soru) -> Unit) {
    var soru by remember { mutableStateOf("") }
    var kitap by remember { mutableStateOf<String?>(null) }
    var sayfa by remember { mutableStateOf("") }
    var ibare by remember { mutableStateOf("") }
    var rapor by remember { mutableStateOf(false) }
    var yerler by remember { mutableStateOf(listOf<AramaOlcumu.Beklenen>()) }
    var secim by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf<String?>(null) }
    CardColumn {
        Column(
            Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        ) {
            Text("Soru ekle", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = soru, onValueChange = { soru = it.replace('\n', ' ') }, label = { Text("Soru") },
                singleLine = true, modifier = Modifier.fillMaxWidth().klavyeAlani(),
            )
            Box {
                OutlinedButton(onClick = { secim = true }, enabled = kitaplar.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                    Text(kitap?.let { id -> kitaplar.firstOrNull { it.first == id }?.second } ?: "Beklenen kitap", maxLines = 1)
                }
                DropdownMenu(expanded = secim, onDismissRequest = { secim = false }) {
                    kitaplar.forEach { (id, ad) -> DropdownMenuItem(text = { Text(ad, maxLines = 2) }, onClick = { kitap = id; secim = false }) }
                }
            }
            OutlinedTextField(
                value = sayfa, onValueChange = { sayfa = it.replace('\n', ' ') }, label = { Text("Sayfa (ör. 85 · 111-112 · 73, 75)") },
                singleLine = true, modifier = Modifier.fillMaxWidth().klavyeAlani(),
            )
            yerler.forEach { b -> Not("Beklenen: ${kitaplar.firstOrNull { it.first == b.kitap }?.second ?: b.kitap} · s. ${AramaOlcumu.sayfaYazisi(b.sayfalar)}", Modifier) }
            OutlinedTextField(
                value = ibare, onValueChange = { ibare = it.replace('\n', ' ') }, label = { Text("Cevap ibaresi (isteğe bağlı, ör. يوما وليلة)") },
                singleLine = true, modifier = Modifier.fillMaxWidth().klavyeAlani(),
            )
            Row(
                Modifier.fillMaxWidth().toggleable(value = rapor, role = Role.Checkbox) { rapor = it },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = rapor, onCheckedChange = null)
                Text("Rapor grubunda (ayar için kullanılmaz)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = MehazTokens.Space.S.dp))
            }
            hata?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                OutlinedButton(onClick = {
                    val s = AramaOlcumu.sayfalar(sayfa)
                    val k = kitap
                    when {
                        k == null -> hata = "Önce kitabı seç."
                        s == null -> hata = "Sayfa anlaşılmadı: 85 · 111-112 · 73, 75 gibi yaz."
                        else -> { yerler = yerler + AramaOlcumu.Beklenen(k, s); sayfa = ""; hata = null }
                    }
                }, enabled = enabled) { Text("Yer ekle") }
                Button(onClick = {
                    if (soru.isBlank()) { hata = "Soruyu yaz."; return@Button }
                    onEkle(AramaOlcumu.Soru(soru.trim(), yerler, ibare.trim(), if (rapor) Grup.RAPOR else Grup.AYAR))
                    soru = ""; sayfa = ""; ibare = ""; yerler = emptyList(); kitap = null; hata = null
                }, enabled = enabled) { Text("Soruyu kaydet") }
            }
        }
    }
}
