package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tr.mehaz.app.core.database.yedek.YedekKapsami
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.GeriYuklemeDurumu
import tr.mehaz.app.kutuphane.GeriYuklemeIsi
import tr.mehaz.app.kutuphane.YedekDurumu
import tr.mehaz.app.kutuphane.YedekIsi

private val TR = java.util.Locale.forLanguageTag("tr")
private fun mb(b: Long): String =
    if (b < 1024 * 1024) "${java.text.NumberFormat.getIntegerInstance(TR).format((b + 1023) / 1024)} KB"
    else java.text.DecimalFormat("#,##0.0", java.text.DecimalFormatSymbols(TR)).format(b / 1048576.0) + " MB"

/** Başarı bildirimi düğmenin yerinde bu kadar kalır, sonra düğme geri gelir. */
private const val SONUC_SURESI = 4_000L

/**
 * Menü › Yedek ve geri yükleme (Görev 4.2; sade düzen Görev 4.2c, K36). Kapsam seçimi, "Yedek al" ve "Geri yükle".
 * Süren iş düğmenin yerinde ilerlemeyle görünür; başarı birkaç saniye tik ile gösterilip düğmeler geri gelir,
 * hata kırmızı çarpıyla kalır. Geri yüklemenin deneme gösterimi aşağıdan açılan panelde.
 */
@Composable
fun YedekKarti() {
    val context = LocalContext.current
    val yedek = YedekIsi.durum
    val geri = GeriYuklemeIsi.durum
    var kapsamAdi by rememberSaveable { mutableStateOf(YedekKapsami.KISISEL.name) }
    val kapsam = YedekKapsami.valueOf(kapsamAdi)
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) YedekIsi.baslat(context, kapsam, uri)
    }
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) GeriYuklemeIsi.ac(context, uri)
    }
    LaunchedEffect(yedek) {
        if (yedek is YedekDurumu.Bitti) {
            delay(SONUC_SURESI)
            YedekIsi.sonucuKapat()
        }
    }
    LaunchedEffect(geri) {
        if (geri is GeriYuklemeDurumu.Bitti && !geri.ayarlarYazilamadi) {
            delay(SONUC_SURESI)
            GeriYuklemeIsi.kapat(context)
        }
    }
    // K71: kapsam iki seçim kartıyla; altında açıklama ve düğmeler.
    val kisiselBoyut = tr.mehaz.app.kutuphane.Sistem.ozet?.depolama?.dagilim?.kisisel
    LaunchedEffect(Unit) { tr.mehaz.app.kutuphane.Sistem.yenile(context) }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        val calisiyor = yedek is YedekDurumu.Calisiyor
        KapsamKarti(
            "Kişisel yedek",
            "Notlar, vurgular, yer imleri, pasajlar, son sayfalar ve ayarlar" + (kisiselBoyut?.let { " · yaklaşık ${mb(it)}" } ?: ""),
            secili = kapsam == YedekKapsami.KISISEL, etkin = !calisiyor,
        ) { kapsamAdi = YedekKapsami.KISISEL.name }
        KapsamKarti(
            "Tam yedek",
            "Bunlara ek olarak bütün kitaplar ve arama dizini · ${mb(YedekIsi.veritabaniBoyutu(context))}",
            secili = kapsam == YedekKapsami.TAM, etkin = !calisiyor,
        ) { kapsamAdi = YedekKapsami.TAM.name }
    }
    Text(
        "Yedek tek bir .zip dosyasıdır; telefonda veya bir bellek kartında saklayabilirsin. Geri yüklemeden önce ne değişeceği gösterilir.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MehazTokens.Space.XS.dp),
    )
    run {
        Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            when {
                yedek is YedekDurumu.Calisiyor -> IlerlemeDugmesi(
                    yedek.asama,
                    if (yedek.toplam > 0) yedek.islenen.toFloat() / yedek.toplam else null,
                    { YedekIsi.iptal() },
                )
                geri is GeriYuklemeDurumu.Calisiyor -> IlerlemeDugmesi(
                    geri.asama,
                    if (geri.toplam > 0) geri.islenen.toFloat() / geri.toplam else null,
                    // İptal yalnız dosya kopyalanırken ve doğrulanırken; uygulama tek işlemdir, yarıda kesilmez.
                    if (geri.asama == "Dosya kopyalanıyor" || geri.asama == "Yedek doğrulanıyor") ({ GeriYuklemeIsi.iptal() }) else null,
                )
                yedek is YedekDurumu.Bitti -> SonucSatiri("Yedek alındı ve denetlendi · ${mb(yedek.boyut)}", basarili = true)
                geri is GeriYuklemeDurumu.Bitti -> SonucSatiri("Yedek geri yüklendi", basarili = true)
                else -> Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    Button(
                        onClick = {
                            YedekIsi.sonucuKapat()
                            kaydet.launch(YedekIsi.dosyaAdi(kapsam))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Yedek al") }
                    OutlinedButton(
                        onClick = {
                            YedekIsi.sonucuKapat()
                            GeriYuklemeIsi.kapat(context)
                            sec.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Geri yükle") }
                }
            }
            // Hatalar kalır (bir sonraki işe kadar).
            when (yedek) {
                is YedekDurumu.Hata -> SonucSatiri(yedek.mesaj, basarili = false)
                YedekDurumu.Iptal -> SonucSatiri("Yedek iptal edildi; dosya oluşturulmadı.", basarili = false)
                else -> Unit
            }
            when (geri) {
                is GeriYuklemeDurumu.Hata -> SonucSatiri(geri.mesaj, basarili = false)
                GeriYuklemeDurumu.Iptal -> SonucSatiri("Geri yükleme iptal edildi; hiçbir şey değişmedi.", basarili = false)
                is GeriYuklemeDurumu.Bitti -> if (geri.ayarlarYazilamadi) {
                    SonucSatiri("Görünüm ve arama ayarları geri yüklenemedi; kütüphane geri geldi.", basarili = false)
                }
                else -> Unit
            }
        }
    }
    if (geri is GeriYuklemeDurumu.Onizleme) DenemeGosterimiPaneli(geri)
}

/** Kapsam seçim kartı: solda radyo, başlık ve açıklama; seçili kart çerçeveli. */
@Composable
private fun KapsamKarti(baslik: String, aciklama: String, secili: Boolean, etkin: Boolean, onSec: () -> Unit) {
    val renk = if (secili) MaterialTheme.colorScheme.primary else tr.mehaz.app.core.designsystem.LocalMehazColors.current.border
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(MehazTokens.Radius.CARD.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(if (secili) 2.dp else 1.dp, renk),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = secili, enabled = etkin, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onSec),
    ) {
        Row(
            Modifier.padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.M.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.material3.RadioButton(selected = secili, onClick = null, enabled = etkin)
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Column(Modifier.weight(1f)) {
                Text(baslik, style = MaterialTheme.typography.bodyLarge)
                Text(aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Deneme gösterimi: henüz hiçbir şey değişmedi; "Geri yükle" ayrı onay ister. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DenemeGosterimiPaneli(d: GeriYuklemeDurumu.Onizleme) {
    val context = LocalContext.current
    var onaySor by rememberSaveable { mutableStateOf(false) }
    val durum = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { GeriYuklemeIsi.kapat(context) }, sheetState = durum) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MehazTokens.Space.L.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        ) {
            Text("Deneme gösterimi", style = MaterialTheme.typography.titleLarge)
            Text(GeriYuklemeMetni.baslik(d.manifest), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (d.degisti) {
                SonucSatiri("Bu arada verin değişti; aşağıdaki güncel duruma yeniden bak.", basarili = false)
            }
            GeriYuklemeMetni.satirlar(d.plan, d.ayarDegisecek).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            GeriYuklemeMetni.uyarilar(d.plan).forEach { SonucSatiri(it, basarili = false) }
            Text(
                "Henüz hiçbir şey değişmedi. Geri yüklersen önce şimdiki verinin kopyası saklanır. " + GeriYuklemeMetni.yer(d.plan),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(MehazTokens.Space.S.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                OutlinedButton(onClick = { GeriYuklemeIsi.kapat(context) }, modifier = Modifier.weight(1f)) { Text("Vazgeç") }
                Button(
                    onClick = { onaySor = true },
                    enabled = !(d.plan.degisiklikYok && !d.ayarDegisecek),
                    modifier = Modifier.weight(1f),
                ) { Text("Geri yükle") }
            }
            Spacer(Modifier.height(MehazTokens.Space.L.dp))
        }
    }
    if (onaySor) {
        val uyarilar = GeriYuklemeMetni.uyarilar(d.plan)
        AlertDialog(
            onDismissRequest = { onaySor = false },
            title = { Text("Yedek geri yüklensin mi?") },
            text = {
                Text(
                    (if (d.manifest.kapsam == YedekKapsami.TAM) "Kütüphanenin tamamı yedektekiyle değiştirilecek. " else "Yedekteki kayıtlar şimdiki verine eklenecek; aynı kayıtlarda yedektekiler geçerli olacak. ") +
                        (if (uyarilar.isEmpty()) "" else uyarilar.joinToString(" ") + " ") +
                        "Öncesinde şimdiki verinin kopyası saklanır.",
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
