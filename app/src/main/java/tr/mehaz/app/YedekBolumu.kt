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
import tr.mehaz.app.kutuphane.OtomatikYedek
import tr.mehaz.app.kutuphane.YedekDurumu
import tr.mehaz.app.kutuphane.YedekHatirlatma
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
    val hafiza = OtomatikYedek.hafiza(context)
    val klasorSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) OtomatikYedek.sec(context, uri)
    }
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) YedekIsi.baslat(context, kapsam, uri, hafiza)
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
    // K72: kapsam Claude tipi açılır menüyle; altında açıklama ve düğmeler.
    val kisiselBoyut = tr.mehaz.app.kutuphane.Sistem.ozet?.depolama?.dagilim?.kisisel
    LaunchedEffect(Unit) { tr.mehaz.app.kutuphane.Sistem.yenile(context) }
    AyarGrubu({
        AcilirSecim(
            "Yedek türü",
            kapsam,
            listOf(
                Secenek(YedekKapsami.KISISEL, "Kişisel" + (kisiselBoyut?.let { " · yaklaşık ${mb(it)}" } ?: "")),
                Secenek(YedekKapsami.TAM, "Tam · ${mb(YedekIsi.veritabaniBoyutu(context))}"),
            ),
            { kapsamAdi = it.name },
            icon = tr.mehaz.app.core.designsystem.MehazIcons.refresh,
            etkin = yedek !is YedekDurumu.Calisiyor,
        )
    }, {
        // 3.3.0 (K84): Mim'in hafızası yedeğe yalnız kullanıcı seçerse girer.
        AyarSatiri(
            tr.mehaz.app.core.designsystem.MehazIcons.mimHarf, "Hafızam da",
            onClick = if (yedek is YedekDurumu.Calisiyor) null else ({ OtomatikYedek.hafizaSec(context, !hafiza) }),
            sag = { androidx.compose.material3.Switch(checked = hafiza, onCheckedChange = null) },
        )
    })
    // Haftalık yedek (3.5.0, K92): kişisel tür, seçilen klasöre.
    val klasor = OtomatikYedek.klasorAdi(context)
    val otoHata = OtomatikYedek.hata(context)
    AyarGrubu(*buildList<@Composable () -> Unit> {
        add {
            AyarSatiri(
                tr.mehaz.app.core.designsystem.MehazIcons.history, "Haftalık yedek", alt = if (klasor == null) null else otoHata ?: "Kişisel, son dördü kalır",
                altRenk = if (otoHata != null) MaterialTheme.colorScheme.error else null,
                onClick = { if (klasor == null) klasorSec.launch(null) else OtomatikYedek.kapat(context) },
                sag = { androidx.compose.material3.Switch(checked = klasor != null, onCheckedChange = null) },
            )
        }
        if (klasor != null) add { AyarSatiri(null, "Klasör", deger = klasor, onClick = { klasorSec.launch(null) }, ileri = true) }
    }.toTypedArray())
    Text(
        if (kapsam == YedekKapsami.KISISEL) "Notlar, vurgular, yer imleri, pasajlar, Mim konuşmaları, ezber defteri, düzelttiğin sayfalar ve ayarlar."
        else "Hepsi, kitaplarla birlikte.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp),
    )
    Text(
        YedekHatirlatma.ozet(context) + ". Orijinal dosyalar ve modeller yedeğe girmez.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp),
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

/** Defterim'in üstünde: 30 gündür yedek alınmadı (3.0.3, K80). */
@Composable
internal fun YedekHatirlatmaKarti(onYedek: () -> Unit) {
    val context = LocalContext.current
    if (!YedekHatirlatma.kartGoster(context)) return
    CardColumn {
        Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
            Text("30 gündür yedek almadın", style = MaterialTheme.typography.titleMedium)
            Text(
                "Notların yalnız bu telefonda.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row {
                TextButton(onClick = onYedek) { Text("Yedek al") }
                TextButton(onClick = { YedekHatirlatma.ertele(context) }) { Text("Sonra") }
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
