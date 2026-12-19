package tr.mehaz.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.mim.AramaAyari
import tr.mehaz.app.mim.AramaOlcumu
import tr.mehaz.app.mim.AramaOlcumu.Yontem
import tr.mehaz.app.mim.AramaOlcumuIsi

/**
 * Ayarlar › Arama ölçümü (1.24.1, K67). Çalışan bir ölçüm aracıdır (önizleme değil): kullanıcının soruları ve beklenen
 * kitap/sayfaları; her soru üç yöntemle aranır, doğru pasajın sırası, Arapça kart ve ilk kayıp noktası gösterilir.
 * Üstte Sor'un yöntem ayarları (yeni sıralama, Arapça arama sözlüğü).
 */
@Composable
fun ColumnScope.AramaOlcumuSayfasi() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { AramaOlcumuIsi.yukle(context) }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
    var yeni by remember { mutableStateOf(AramaAyari.yeni(context)) }
    var sozluk by remember { mutableStateOf(AramaAyari.sozluk(context)) }

    SectionTitle("Sor'un arama yöntemi")
    CardColumn {
        AyarAnahtari("Yeni sıralama", "Türkçe ve Arapça ayrı sıralanır; Arapça pasaj varsa ilk üçte en az bir tane.", yeni) {
            yeni = it
            if (!it) sozluk = false
            AramaAyari.yaz(context, yeni, sozluk)
        }
        AyarAnahtari("Arapça arama sözlüğü", "Sorudaki Türkçe terimler Arapçaya çevrilip Arapça kitaplarda aranır. Sözlük kaynak değildir; kart kitaptaki pasajdır. Yeni sıralamayla çalışır.", sozluk, enabled = yeni) {
            sozluk = it
            AramaAyari.yaz(context, yeni, sozluk)
        }
    }

    val raf = Kitaplar.liste as? KitapListesi.Hazir
    val kitaplar = raf?.kitaplar.orEmpty()
    val adlar = remember(raf) { (raf?.kitaplar.orEmpty() + raf?.arsiv.orEmpty()).associate { it.id to (it.baslik to it.muellif) } }
    val sorular = AramaOlcumuIsi.sorular
    val sonuclar = AramaOlcumuIsi.sonuclar
    val ilerleme = AramaOlcumuIsi.ilerleme

    SectionTitle("Ölçüm soruları")
    Not("Sorunun cevabının hangi kitapta, hangi sayfada olduğunu yaz. Beklenen yer eklemezsen kontrol sorusu sayılır (kütüphanede cevabı yok: kart gelmemeli). Sorular yalnız bu telefonda saklanır.")
    sorular.forEachIndexed { i, s ->
        CardColumn {
            Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
                Text("${i + 1}. ${s.soru}", style = MaterialTheme.typography.bodyLarge)
                if (s.beklenen.isEmpty()) {
                    Not("Kontrol sorusu", Modifier)
                } else {
                    s.beklenen.forEach { b ->
                        Not("Beklenen: ${adlar[b.kitap]?.first ?: "Kütüphanede yok"} · s. ${AramaOlcumu.sayfaYazisi(b.sayfalar)}", Modifier)
                    }
                }
                Yontem.entries.forEach { y ->
                    val r = sonuclar[y]?.getOrNull(i) ?: return@forEach
                    val kontrol = s.beklenen.isEmpty()
                    val iyi = if (kontrol) r.secilen == 0 && r.hata == null else r.ilkBeste
                    Text(
                        "${if (iyi) "✓" else "✗"} ${y.ad}: ${r.kayip(kontrol)} · Arapça kart ${r.arapca} · ${"%.1f".format(r.sureMs / 1000.0)} sn",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (iyi) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                    if (r.iz.isNotEmpty()) Not(r.iz, Modifier.padding(start = MehazTokens.Space.M.dp))
                }
                TextButton(onClick = { AramaOlcumuIsi.kaydet(context, sorular.filterIndexed { j, _ -> j != i }) }, enabled = ilerleme == null) { Text("Sil") }
            }
        }
    }

    SoruEkle(kitaplar.map { it.id to it.baslik }, enabled = ilerleme == null) { yeniSoru ->
        AramaOlcumuIsi.kaydet(context, sorular + yeniSoru)
    }

    SectionTitle("Ölç")
    CardColumn {
        Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            if (ilerleme != null) {
                Text(ilerleme, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { AramaOlcumuIsi.durdur() }) { Text("Durdur") }
            } else {
                Button(onClick = { AramaOlcumuIsi.olc(context, adlar) }, enabled = sorular.isNotEmpty()) { Text("Ölç (üç yöntemle)") }
                Not("Her soru bütün kütüphanede (arşiv hariç) üç kez aranır: eski sıralama, yeni sıralama, yeni + sözlük. Anlam modeli ve dizin hazır olmalı.", Modifier)
            }
            val ozetler = sonuclar.mapValues { (_, l) -> AramaOlcumu.ozet(sorular, l) }.filterValues { o -> o.beklenenli + o.kontrol > 0 }
            ozetler.forEach { (y, o) ->
                Text(
                    "${y.ad}: ilk 5'te ${o.ilkBes}/${o.beklenenli} · Arapça kart gelen ${o.arapcaGelen} soru" +
                        (if (o.kontrol > 0) " · kontrol ${o.kontrolDogru}/${o.kontrol}" else ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val enIyi = if (ilerleme == null && sonuclar.values.all { l -> l.all { it != null } }) AramaOlcumu.enIyi(ozetler) else null
            if (enIyi != null) {
                Button(onClick = {
                    yeni = enIyi.yeni
                    sozluk = enIyi.sozluk
                    AramaAyari.yaz(context, yeni, sozluk)
                }) { Text("En iyisini Sor'da kullan: ${enIyi.ad}") }
            }
        }
    }
}

@Composable
private fun AyarAnahtari(baslik: String, aciklama: String, acik: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .toggleable(value = acik, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge)
            Not(aciklama, Modifier)
        }
        Switch(checked = acik, onCheckedChange = null, enabled = enabled)
    }
}

/** Yeni ölçüm sorusu: soru, beklenen kitap ve sayfalar (birden çok yer eklenebilir). */
@Composable
private fun SoruEkle(kitaplar: List<Pair<String, String>>, enabled: Boolean, onEkle: (AramaOlcumu.Soru) -> Unit) {
    var soru by remember { mutableStateOf("") }
    var kitap by remember { mutableStateOf<String?>(null) }
    var sayfa by remember { mutableStateOf("") }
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
                    onEkle(AramaOlcumu.Soru(soru.trim(), yerler))
                    soru = ""; sayfa = ""; yerler = emptyList(); kitap = null; hata = null
                }, enabled = enabled) { Text("Soruyu kaydet") }
            }
        }
    }
}
