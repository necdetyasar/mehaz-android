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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.yedek.YedekKapsami
import tr.mehaz.app.core.database.yedek.YedekManifesti
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.GeriYuklemeDurumu
import tr.mehaz.app.kutuphane.GeriYuklemeIsi
import tr.mehaz.app.kutuphane.YedekDurumu
import tr.mehaz.app.kutuphane.YedekIsi

private val TR = java.util.Locale.forLanguageTag("tr")
private fun sayi(n: Number): String = java.text.NumberFormat.getIntegerInstance(TR).format(n)
private fun mb(b: Long): String =
    if (b < 1024 * 1024) "${sayi((b + 1023) / 1024)} KB" else java.text.DecimalFormat("#,##0.0", java.text.DecimalFormatSymbols(TR)).format(b / 1048576.0) + " MB"

/** Menü › Yönetim › Depolama ve Yedek › Yedek al (Görev 4.2a, VERI.md "Yedek"). */
@Composable
fun YedekAlBolumu() {
    val context = LocalContext.current
    val durum = YedekIsi.durum
    var kapsamAdi by rememberSaveable { mutableStateOf(YedekKapsami.KISISEL.name) }
    val kapsam = YedekKapsami.valueOf(kapsamAdi)
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) YedekIsi.baslat(context, kapsam, uri)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    Column(bosluk) {
        Text("Yedek al", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Yedek tek bir .zip dosyasıdır; telefonda seçtiğin klasöre kaydedilir, hiçbir yere gönderilmez. Kaydedildikten sonra baştan sona denetlenir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (durum is YedekDurumu.Calisiyor) {
        Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            val oran = if (durum.toplam > 0) durum.islenen.toFloat() / durum.toplam else null
            Text(
                durum.asama + if (durum.toplam > 0) "… ${mb(durum.islenen)} / ${mb(durum.toplam)}" else "…",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (oran != null) LinearProgressIndicator(progress = { oran.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { YedekIsi.iptal() }, modifier = Modifier.fillMaxWidth()) { Text("İptal") }
        }
        return
    }
    Column(Modifier.selectableGroup()) {
        KapsamSatiri(
            "Kişisel veri ve katalog",
            "Notlar, vurgular, yer imleri, pasajlar, son sayfalar, ayarlar ve kitap bilgileri. Kitap sayfaları girmez; küçüktür.",
            secili = kapsam == YedekKapsami.KISISEL,
        ) { kapsamAdi = YedekKapsami.KISISEL.name }
        KapsamSatiri(
            "Tam kütüphane",
            "Yukarıdakilere ek olarak bütün kitaplar ve arama dizini (yaklaşık ${mb(YedekIsi.veritabaniBoyutu(context))}).",
            secili = kapsam == YedekKapsami.TAM,
        ) { kapsamAdi = YedekKapsami.TAM.name }
    }
    Button(
        onClick = {
            YedekIsi.sonucuKapat()
            kaydet.launch(YedekIsi.dosyaAdi(kapsam))
        },
        modifier = bosluk.fillMaxWidth(),
    ) { Text("Yedek al") }
    when (durum) {
        is YedekDurumu.Bitti -> YedekSonucu(durum.manifest, durum.boyut)
        is YedekDurumu.Hata -> Text(durum.mesaj, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = bosluk)
        YedekDurumu.Iptal -> Text("İptal edildi; yedek dosyası oluşturulmadı. Hiçbir veri değişmedi.", style = MaterialTheme.typography.bodyMedium, modifier = bosluk)
        else -> Unit
    }
}

@Composable
private fun KapsamSatiri(baslik: String, aciklama: String, secili: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .selectable(selected = secili, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = MehazTokens.Space.S.dp, vertical = MehazTokens.Space.XS.dp),
    ) {
        RadioButton(selected = secili, onClick = null)
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyMedium)
            Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun YedekSonucu(m: YedekManifesti, boyut: Long) {
    val extra = LocalMehazColors.current
    val s = m.sayilar
    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
        Text(
            "✓ Yedek alındı ve denetlendi · ${mb(boyut)}",
            style = MaterialTheme.typography.titleSmall,
            color = extra.success,
        )
        Text(
            listOf(
                if (m.kapsam == YedekKapsami.TAM) "${sayi(s.kitap)} kitap (${sayi(s.sayfa)} sayfa)" else "${sayi(s.kitap)} kitabın bilgisi",
                "${sayi(s.konum)} son sayfa",
                "${sayi(s.yerImi)} yer imi",
                "${sayi(s.vurgu)} vurgu (${sayi(s.not)} not)",
                "${sayi(s.pasaj)} pasaj",
                "ayarlar",
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Menü › Yönetim › Depolama ve Yedek › Yedekten geri yükle (Görev 4.2b): doğrula → deneme gösterimi → onay → uygula. */
@Composable
fun GeriYukleBolumu() {
    val context = LocalContext.current
    val durum = GeriYuklemeIsi.durum
    var onaySor by rememberSaveable { mutableStateOf(false) }
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) GeriYuklemeIsi.ac(context, uri)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    Column(bosluk) {
        Text("Yedekten geri yükle", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Önce dosya denetlenir ve neyin değişeceği gösterilir; sen onaylamadan hiçbir şey değişmez. Onaylarsan şimdiki verinin bir kopyası telefonda saklanır.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when (durum) {
        is GeriYuklemeDurumu.Calisiyor -> {
            Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                val oran = if (durum.toplam > 0) durum.islenen.toFloat() / durum.toplam else null
                Text(
                    durum.asama + if (durum.toplam > 0) "… ${mb(durum.islenen)} / ${mb(durum.toplam)}" else "…",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (oran != null) LinearProgressIndicator(progress = { oran.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                // İptal yalnız dosya kopyalanırken ve doğrulanırken; uygulama tek işlemdir, yarıda kesilmez.
                if (durum.asama == "Dosya kopyalanıyor" || durum.asama == "Yedek doğrulanıyor") {
                    OutlinedButton(onClick = { GeriYuklemeIsi.iptal() }, modifier = Modifier.fillMaxWidth()) { Text("İptal") }
                }
            }
        }
        is GeriYuklemeDurumu.Onizleme -> {
            DenemeGosterimi(durum)
            Row(bosluk.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                OutlinedButton(onClick = { GeriYuklemeIsi.kapat(context) }, modifier = Modifier.weight(1f)) { Text("Vazgeç") }
                Button(
                    onClick = { onaySor = true },
                    enabled = !(durum.plan.degisiklikYok && !durum.ayarDegisecek),
                    modifier = Modifier.weight(1f),
                ) { Text("Geri yükle") }
            }
            if (onaySor) {
                val uyarilar = GeriYuklemeMetni.uyarilar(durum.plan)
                AlertDialog(
                    onDismissRequest = { onaySor = false },
                    title = { Text("Yedek geri yüklensin mi?") },
                    text = {
                        Text(
                            (if (durum.manifest.kapsam == YedekKapsami.TAM) "Kütüphanenin tamamı yedektekiyle değiştirilecek. " else "Yedekteki kayıtlar şimdiki verine eklenecek; aynı kayıtlarda yedektekiler geçerli olacak. ") +
                                (if (uyarilar.isEmpty()) "" else uyarilar.joinToString(" ") + " ") +
                                "Öncesinde şimdiki verinin kopyası telefonda saklanır.",
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            onaySor = false
                            GeriYuklemeIsi.uygula(context)
                        }) { Text("Geri yükle") }
                    },
                    dismissButton = { TextButton(onClick = { onaySor = false }) { Text("Vazgeç") } },
                )
            }
        }
        else -> {
            Button(
                onClick = {
                    GeriYuklemeIsi.kapat(context)
                    sec.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
                },
                enabled = !YedekIsi.calisiyor,
                modifier = bosluk.fillMaxWidth(),
            ) { Text("Yedek dosyası seç") }
            when (durum) {
                is GeriYuklemeDurumu.Bitti -> GeriYuklemeSonucu(durum)
                is GeriYuklemeDurumu.Hata -> Text(durum.mesaj, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = bosluk)
                GeriYuklemeDurumu.Iptal -> Text("İptal edildi. Hiçbir veri değişmedi.", style = MaterialTheme.typography.bodyMedium, modifier = bosluk)
                else -> Unit
            }
        }
    }
}

@Composable
private fun DenemeGosterimi(d: GeriYuklemeDurumu.Onizleme) {
    Column(
        Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp),
    ) {
        if (d.degisti) {
            Text(
                "Bu arada verin değişti; geri yükleme yapılmadı. Aşağıdaki güncel duruma yeniden bak.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text("Deneme gösterimi — henüz hiçbir şey değişmedi", style = MaterialTheme.typography.titleSmall)
        Text(GeriYuklemeMetni.baslik(d.manifest), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GeriYuklemeMetni.satirlar(d.plan, d.ayarDegisecek).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        GeriYuklemeMetni.uyarilar(d.plan).forEach { Text("! $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        Text(GeriYuklemeMetni.yer(d.plan), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GeriYuklemeSonucu(d: GeriYuklemeDurumu.Bitti) {
    val extra = LocalMehazColors.current
    val s = d.sayilar
    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
        Text("✓ Yedek geri yüklendi", style = MaterialTheme.typography.titleSmall, color = extra.success)
        Text(
            "Şimdi: ${sayi(s.kitap)} kitap · ${sayi(s.konum)} son sayfa · ${sayi(s.yerImi)} yer imi · ${sayi(s.vurgu)} vurgu (${sayi(s.not)} not) · ${sayi(s.pasaj)} pasaj",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Önceki verinin kopyası uygulamanın içinde saklandı (${d.oncekiKopya}).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (d.ayarlarYazilamadi) {
            Text("Görünüm ve arama ayarları geri yüklenemedi; kütüphane geri geldi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
