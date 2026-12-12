package tr.mehaz.app

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.model.DenemeRaporu
import tr.mehaz.app.model.DenemeSorulari
import tr.mehaz.app.model.ModelDenemesi
import tr.mehaz.app.model.ModelDenemesi.Durum
import java.io.File

/**
 * Mim › Modeller › Model denemesi (Görev 6.1). Çalışan bir ölçüm aracıdır, önizleme değildir.
 * Model cevapları kaynak değildir; ekranda ve raporda böyle yazar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColumnScope.ModelDenemeSayfasi(onBack: () -> Unit) {
    val context = LocalContext.current
    val d = ModelDenemesi
    val durum = d.durum
    val ozet = d.ozet
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    LaunchedEffect(Unit) { d.yenile(context) }
    // Ölçüm sürerken ekran kapanmasın.
    val view = LocalView.current
    val calisiyor = durum is Durum.Calisiyor || durum is Durum.Yukleniyor
    DisposableEffect(calisiyor) {
        view.keepScreenOn = calisiyor
        onDispose { view.keepScreenOn = false }
    }

    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) d.kopyala(context, uri)
    }
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val r = d.rapor(context)
        val ok = r != null && runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(r.toByteArray()) } != null }.getOrDefault(false)
        // Yazılamadıysa seçicinin oluşturduğu boş dosya bırakılmaz.
        if (!ok) runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
        Toast.makeText(context, if (ok) "Rapor kaydedildi." else "Rapor kaydedilemedi.", Toast.LENGTH_SHORT).show()
    }

    var yenidenYukleSor by remember { mutableStateOf(false) }
    if (yenidenYukleSor) {
        AlertDialog(
            onDismissRequest = { yenidenYukleSor = false },
            title = { Text("Sonuçlar silinsin mi?") },
            text = { Text("Yeniden yükleyince bu ekrandaki sonuçlar silinir. Saklamak istiyorsan önce raporu kopyala ya da kaydet.") },
            confirmButton = { TextButton(onClick = { yenidenYukleSor = false; d.yukle(context) }) { Text("Yükle") } },
            dismissButton = { TextButton(onClick = { yenidenYukleSor = false }) { Text("Vazgeç") } },
        )
    }

    SubpageHeader("Model denemesi", onBack)
    Text(
        "Telefonunda hangi dil modelinin daha iyi çalıştığını ölçer: hız, ilk cevap süresi, bellek, ısı. " +
            "Cevaplar modelin ürettiği metindir: Kütüphane kaynağı değil.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    when (durum) {
        is Durum.Hata -> SonucSatiri(durum.mesaj, basarili = false, modifier = Modifier.clickable { d.bilgiyiKapat() })
        is Durum.Bilgi -> SonucSatiri(durum.mesaj, basarili = true, modifier = Modifier.clickable { d.bilgiyiKapat() })
        else -> Unit
    }

    // ── Model dosyası ──
    SectionTitle("Model dosyası")
    CardColumn {
        if (d.dosyalar.isEmpty()) {
            Text("Henüz model yok. .gguf dosyasını seç; uygulamaya kopyalanır.", style = MaterialTheme.typography.bodyMedium, modifier = bosluk)
        }
        d.dosyalar.forEach { f -> DosyaSatiri(f, secili = d.secili == f, yuklu = ozet?.dosyaAdi == f.name, etkin = !d.mesgul) }
        Column(bosluk) {
            if (durum is Durum.Kopyalaniyor) {
                val t = durum.toplam
                IlerlemeDugmesi(
                    "Kopyalanıyor · ${DenemeRaporu.gb(durum.okunan)}" + (t?.let { " / ${DenemeRaporu.gb(it)}" } ?: ""),
                    if (t != null && t > 0) durum.okunan.toFloat() / t else null,
                    { d.iptal() },
                )
            } else {
                OutlinedButton(onClick = { secici.launch(arrayOf("application/octet-stream", "*/*")) }, enabled = !d.mesgul, modifier = Modifier.fillMaxWidth()) {
                    Text("Dosya seç (.gguf)")
                }
            }
        }
    }

    // ── Ayarlar ve yükleme ──
    SectionTitle("Ayarlar")
    CardColumn {
        Secim("Bağlam (belirteç)", listOf(2048, 4096), d.baglam, !d.mesgul) { d.baglam = it }
        Secim("İş parçacığı", listOf(2, 4, 6), d.isParcacigi, !d.mesgul) { d.isParcacigi = it }
        Column(bosluk) {
            if (durum is Durum.Yukleniyor) {
                IlerlemeDugmesi("Yükleniyor · ${durum.ad}", null, null)
            } else {
                Button(onClick = { if (d.sonuclar.isNotEmpty()) yenidenYukleSor = true else d.yukle(context) }, enabled = !d.mesgul && d.secili != null, modifier = Modifier.fillMaxWidth()) {
                    Text(if (ozet == null) "Yükle" else "Yeniden yükle")
                }
            }
        }
        if (ozet != null) {
            Text(
                "${ozet.ad.ifBlank { ozet.dosyaAdi }} · ${ozet.aciklama}\nYükleme ${"%.2f".format(d.yuklemeMs / 1000.0)} sn · bağlam ${ozet.baglam}" +
                    (if (!ozet.sablonVar) "\nUyarı: modelde sohbet şablonu yok; cevaplar bozuk olabilir." else ""),
                style = MaterialTheme.typography.bodySmall,
                modifier = bosluk,
            )
            TextButton(onClick = { d.bosalt() }, enabled = !d.mesgul, modifier = Modifier.padding(start = MehazTokens.Space.S.dp)) { Text("Modeli bellekten çıkar") }
        }
    }

    // ── Sorular ──
    if (ozet != null) {
        SectionTitle("Sorular")
        CardColumn {
            Column(bosluk) {
                if (durum is Durum.Calisiyor) {
                    IlerlemeDugmesi("${durum.sira}/${durum.toplam} · ${durum.soru.dil.ad}", durum.sira.toFloat() / durum.toplam, { d.iptal() })
                    Spacer(Modifier.heightIn(min = MehazTokens.Space.S.dp))
                    Text(durum.soru.metin, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth())
                    if (d.canliMetin.isNotEmpty()) {
                        Text(
                            d.canliMetin,
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(top = MehazTokens.Space.XS.dp),
                        )
                    }
                } else {
                    Button(onClick = { d.calistir(context, DenemeSorulari.hepsi) }, enabled = !d.mesgul, modifier = Modifier.fillMaxWidth()) {
                        Text("20 soruyu çalıştır")
                    }
                    Row(Modifier.fillMaxWidth().padding(top = MehazTokens.Space.XS.dp)) {
                        OutlinedButton(onClick = { d.calistir(context, DenemeSorulari.dil(DenemeSorulari.Dil.TURKCE)) }, enabled = !d.mesgul, modifier = Modifier.weight(1f)) {
                            Text("Türkçe 10")
                        }
                        Spacer(Modifier.width(MehazTokens.Space.S.dp))
                        OutlinedButton(onClick = { d.calistir(context, DenemeSorulari.dil(DenemeSorulari.Dil.ARAPCA)) }, enabled = !d.mesgul, modifier = Modifier.weight(1f)) {
                            Text("Arapça 10")
                        }
                    }
                }
            }
        }
    }

    // ── Sonuçlar ──
    if (d.sonuclar.isNotEmpty()) {
        SectionTitle("Sonuçlar")
        CardColumn {
            Text(
                "Türkçe: ${DenemeRaporu.ozetSatiri(d.sonuclar, DenemeSorulari.Dil.TURKCE)}\nArapça: ${DenemeRaporu.ozetSatiri(d.sonuclar, DenemeSorulari.Dil.ARAPCA)}",
                style = MaterialTheme.typography.bodySmall,
                modifier = bosluk,
            )
            Row(bosluk) {
                OutlinedButton(onClick = {
                    val r = d.rapor(context)
                    if (r != null) {
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Me'haz model denemesi", r))
                    }
                    Toast.makeText(context, if (r != null) "Rapor kopyalandı." else "Rapor oluşturulamadı.", Toast.LENGTH_SHORT).show()
                }, enabled = !d.mesgul, modifier = Modifier.weight(1f)) { Text("Raporu kopyala") }
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                OutlinedButton(onClick = { kaydet.launch("mehaz-model-denemesi.md") }, enabled = !d.mesgul, modifier = Modifier.weight(1f)) { Text("Kaydet") }
            }
        }
        Text("Cevaplar · Kütüphane kaynağı değil", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        d.sonuclar.forEach { r -> SonucKarti(r) }
    }

    d.bellekUyarisi?.let { u ->
        AlertDialog(
            onDismissRequest = { kapatUyari() },
            title = { Text("Bellek yetmeyebilir") },
            text = {
                Text(
                    "Gereken yaklaşık ${DenemeRaporu.gb(u.gereken)}, güvenle kullanılabilir boş bellek ${DenemeRaporu.gb(u.guvenliBos)}. " +
                        "Daha küçük bir bağlam seçebilir ya da açık uygulamaları kapatabilirsin. Yine de denersen uygulama kapanabilir; verilerin etkilenmez.",
                )
            },
            confirmButton = { TextButton(onClick = { d.yukle(context, yineDe = true) }) { Text("Yine de dene") } },
            dismissButton = { TextButton(onClick = { kapatUyari() }) { Text("Vazgeç") } },
        )
    }
}

private fun kapatUyari() = ModelDenemesi.uyariyiKapat()

@Composable
private fun DosyaSatiri(f: File, secili: Boolean, yuklu: Boolean, etkin: Boolean) {
    val context = LocalContext.current
    var silinsinMi by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .clickable(enabled = etkin, role = Role.RadioButton) { ModelDenemesi.secili = f }
            .padding(horizontal = MehazTokens.Space.S.dp),
    ) {
        RadioButton(selected = secili, onClick = null, enabled = etkin)
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                DenemeRaporu.gb(f.length()) + if (yuklu) " · yüklü" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { silinsinMi = true }, enabled = etkin) { Text("Sil") }
    }
    if (silinsinMi) {
        AlertDialog(
            onDismissRequest = { silinsinMi = false },
            title = { Text("Model silinsin mi?") },
            text = { Text("${f.name} (${DenemeRaporu.gb(f.length())}) uygulamadan silinir. Telefondaki asıl dosyana dokunulmaz.") },
            confirmButton = { TextButton(onClick = { silinsinMi = false; ModelDenemesi.sil(context, f) }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { silinsinMi = false }) { Text("Vazgeç") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Secim(baslik: String, secenekler: List<Int>, secili: Int, etkin: Boolean, onSec: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
        Text(baslik, style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = MehazTokens.Space.S.dp)) {
            secenekler.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = s == secili,
                    onClick = { onSec(s) },
                    enabled = etkin,
                    shape = SegmentedButtonDefaults.itemShape(i, secenekler.size),
                ) { Text(s.toString(), maxLines = 1) }
            }
        }
    }
}

@Composable
private fun SonucKarti(r: tr.mehaz.app.model.SoruSonucu) {
    var acik by remember { mutableStateOf(false) }
    val u = r.olcum
    CardColumn(Modifier.clickable(role = Role.Button, onClickLabel = if (acik) "Cevabı kısalt" else "Cevabın tamamı") { acik = !acik }) {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Text("${r.soru.no}. ${r.soru.metin}", style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
            val olcum = when {
                r.hata != null -> r.hata
                u == null -> "—"
                else -> buildString {
                    append("ilk belirteç ${u.ilkBelirtecMs?.let { "%.2f sn".format(it / 1000.0) } ?: "?"}")
                    append(" · ${u.belirtecSaniye?.let { "%.1f".format(it) } ?: "?"} belirteç/sn")
                    append(" · ${u.uretilenBelirtec} belirteç")
                    if (u.iptal) append(" · durduruldu")
                    if (u.uretilenBelirtec >= ModelDenemesi.EN_COK) append(" · sınırda kesildi")
                }
            }
            Text(olcum, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = MehazTokens.Space.XS.dp))
            if (u != null) {
                Text(
                    u.metin.trim().ifBlank { "(boş)" },
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    maxLines = if (acik) Int.MAX_VALUE else 4,
                )
            }
        }
    }
}
