package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.mim.AnlamDizinleyici
import tr.mehaz.app.mim.ModelKaydi
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.SonucIsaretleri
import tr.mehaz.app.mim.TaramaDurumu

/**
 * Ayarlar › Mim (3.1.0, K81): dört model yeri, kitap taraması ve karşılaştırma. Modelleri kullanıcı ekler;
 * uygulama hiçbir şey indirmez.
 */
@Composable
internal fun MimAyarSayfasi(onDeneme: () -> Unit, onBildirim: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Modeller.yukle(context)
        SonucIsaretleri.yukle(context)
        AnlamDizinleyici.baslat(context)
    }
    var kitapSecimi by rememberSaveable { mutableStateOf(false) }
    if (kitapSecimi) {
        BackHandler { kitapSecimi = false }
        var secili by remember { mutableStateOf(AnlamDizinleyici.kapsam(context).orEmpty().toSet()) }
        KitapSecimi("Taranacak kitaplar", secili, { secili = it }, tumu = true) {
            AnlamDizinleyici.kapsamSec(context, secili)
            kitapSecimi = false
        }
        return
    }
    var kaldirilacak by remember { mutableStateOf<ModelKaydi?>(null) }
    var eklenenRol by rememberSaveable { mutableStateOf(ModelRolu.ANLAM) }
    var tarifModeli by rememberSaveable { mutableStateOf<String?>(null) }
    val modelSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Modeller.ekle(context, eklenenRol, uri)
    }
    val tarifSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val k = Modeller.liste.orEmpty().firstOrNull { it.id == tarifModeli }
        if (uri != null && k != null) Modeller.tarifUygula(context, k, uri)
    }

    for (rol in listOf(ModelRolu.ANLAM, ModelRolu.DIL)) {
        AyarBasligi(rol.ad)
        Not(rol.aciklama + if (rol == ModelRolu.ANLAM) " (Sor için gerekli)" else " (Konuş ve Mana için gerekli; Sor'da isteğe bağlı)")
        val modeller = Modeller.liste.orEmpty().filter { it.rol == rol }
        val ekleme = Modeller.ekleme
        val satirlar = modeller.map<ModelKaydi, @Composable () -> Unit> { k ->
            {
                ModelSatiri(
                    k, secili = Modeller.secili[rol] == k.id,
                    onSec = { Modeller.sec(context, k) },
                    onTarif = { tarifModeli = k.id; tarifSecici.launch(arrayOf("*/*")) },
                    onKaldir = { kaldirilacak = k },
                )
            }
        } + listOf<@Composable () -> Unit> {
            if (ekleme?.rol == rol) {
                AyarSatiri(MehazIcons.plus, ekleme.adim, alt = ekleme.oran?.let { "%${(it * 100).toInt()}" } ?: "Biraz sürebilir")
                Cubuk(ekleme.oran)
            } else {
                AyarSatiri(MehazIcons.plus, "Model ekle", onClick = if (ekleme == null) ({ eklenenRol = rol; modelSecici.launch(arrayOf("*/*")) }) else null)
            }
        }
        AyarGrubu(*satirlar.toTypedArray())
        Modeller.eklemeHatasi?.takeIf { it.first == rol }?.let { Not(it.second, renk = MaterialTheme.colorScheme.error) }
        Not(
            if (rol == ModelRolu.ANLAM) {
                "Önerilen: EmbeddingGemma (334 MB). Tarayıcıda huggingface.co/ggml-org/embeddinggemma-300M-GGUF sayfasından " +
                    "embeddinggemma-300M-Q8_0.gguf dosyasını indir, sonra \"Model ekle\" ile seç."
            } else {
                "Önerilen: Gemma 4 E4B (4,6 GB). huggingface.co/ggml-org/gemma-4-E4B-it-GGUF sayfasından gemma-4-E4B-it-Q4_0.gguf " +
                    "dosyasını indir. Eklenen model uygulamaya kopyalanır; indirdiğin dosyayı sonra silebilirsin."
            },
        )
    }

    AyarBasligi("Ses")
    AyarGrubu(
        { OnizlemeSatiri(ModelRolu.DINLEME.ad, ModelRolu.DINLEME.aciklama, Surum.V3_4) },
        { OnizlemeSatiri(ModelRolu.SES.ad, ModelRolu.SES.aciklama, Surum.V3_4) },
    )

    if (ModelRolu.ANLAM in Modeller.secili) {
        AyarBasligi("Kitap taraması")
        val hepsi = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
        val d = AnlamDizinleyici.durum
        // Durum değişince (seçim yapılınca tarama yeniden başlar) okunur.
        val kapsam = remember(d) { AnlamDizinleyici.kapsam(context) }
        AyarGrubu(
            { TaramaSatiri(d) },
            {
                AyarSatiri(
                    MehazIcons.library, "Taranacak kitaplar",
                    deger = if (kapsam == null) "Hepsi" else "${kapsam.count { id -> hepsi.any { it.id == id } }} kitap",
                    onClick = { kitapSecimi = true },
                )
            },
        )
        Not("Tarama arka planda sürer, kesilirse kaldığı yerden devam eder. Önce birkaç kitap seçersen Sor'u hemen deneyebilirsin.")
    }

    AyarBasligi("Deneme")
    val (iyi, kotu) = SonucIsaretleri.isaretler.values.let { l -> l.count { it } to l.count { !it } }
    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            { AyarSatiri(MehazIcons.sliders, "Modelleri karşılaştır", alt = "Aynı soruyu iki modele sor, sonuçları yan yana gör", onClick = onDeneme) },
            { AyarSatiri(MehazIcons.history, "Bildirim denemesi", alt = "Hatırlatmalar bu telefonda vaktinde geliyor mu", onClick = onBildirim) },
            if (iyi + kotu == 0) null else ({
                AyarSatiri(MehazIcons.check, "İşaretlerin", alt = "$iyi ilgili · $kotu ilgisiz", sag = {
                    TextButton(onClick = { SonucIsaretleri.hepsiniSil(context) }) { Text("Sil") }
                })
            }),
        ).toTypedArray(),
    )
    Not("Modeller telefonda çalışır; uygulama internete çıkmaz. Sor cevap yazmaz, yalnız kitaplarındaki yerleri gösterir. Konuş'un söyledikleri kaynak değildir.")

    kaldirilacak?.let { k ->
        AlertDialog(
            onDismissRequest = { kaldirilacak = null },
            title = { Text("“${k.ad}” kaldırılsın mı?") },
            text = {
                Text(
                    "Uygulamadaki model dosyası (${Modeller.boyutYaz(k.bayt)})" + (if (k.rol == ModelRolu.ANLAM) " ve bu modelin kitap taraması" else "") +
                        " silinir. Kitapların ve notların etkilenmez.",
                )
            },
            confirmButton = { TextButton(onClick = { Modeller.kaldir(context, k); kaldirilacak = null }) { Text("Kaldır", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { kaldirilacak = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun Cubuk(oran: Float?) {
    val m = Modifier.fillMaxWidth().padding(start = MehazTokens.Space.XL.dp, end = MehazTokens.Space.XL.dp, bottom = MehazTokens.Space.M.dp)
    if (oran == null) LinearProgressIndicator(m) else LinearProgressIndicator(progress = { oran }, modifier = m)
}

/** Dosya adı satır sonunda kelimenin ortasından bölünmesin: "-" ve "_" boşluk olur. Kayıttaki ad değişmez. */
internal fun modelAdi(ad: String): String = ad.replace('_', ' ').replace(Regex("(?<=[\\p{L}\\d])-(?=[\\p{L}\\d])"), " ")

/** Modelin durumu (3.2.1, K83): etkin yeşil, etkin değil kırmızı; açık renk, yuvarlak zemin. */
@Composable
private fun EtkinRozeti(etkin: Boolean) {
    val renk = if (etkin) LocalMehazColors.current.success else MaterialTheme.colorScheme.error
    Text(
        if (etkin) "Etkin" else "Etkin değil",
        style = MaterialTheme.typography.labelLarge, color = renk, maxLines = 1, softWrap = false,
        modifier = Modifier.background(renk.copy(alpha = 0.14f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun ModelSatiri(k: ModelKaydi, secili: Boolean, onSec: () -> Unit, onTarif: () -> Unit, onKaldir: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        AyarSatiri(
            MehazIcons.mim, modelAdi(k.ad),
            alt = listOfNotNull(Modeller.boyutYaz(k.bayt), k.aciklama.ifBlank { k.mimari }, k.uyari).joinToString(" · "),
            onClick = { menu = true },
            sag = { EtkinRozeti(secili) },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (!secili) DropdownMenuItem(text = { Text("Bunu kullan") }, onClick = { menu = false; onSec() })
            DropdownMenuItem(text = { Text("Model ayar dosyası yükle") }, onClick = { menu = false; onTarif() })
            DropdownMenuItem(text = { Text("Kaldır") }, onClick = { menu = false; onKaldir() })
        }
    }
}

/** Sor taramasının satırı; [ad] verilirse (Ayarlar › Kütüphane) başlık odur, durum altta yazar. */
@Composable
internal fun TaramaSatiri(d: TaramaDurumu, ad: String? = null) {
    val context = LocalContext.current
    fun sayfa(h: Int, t: Int) = "${sayiYaz(h)} / ${sayiYaz(t)} sayfa · %${yuzde(h, t)}"
    val durdur: @Composable () -> Unit = { TextButton(onClick = { AnlamDizinleyici.durdur(context) }) { Text("Durdur") } }
    val devam: @Composable () -> Unit = { TextButton(onClick = { AnlamDizinleyici.surdur(context) }) { Text("Devam") } }
    @Composable fun satir(durum: String, alt: String?, sag: (@Composable () -> Unit)? = null, simge: Int = MehazIcons.pulse) =
        AyarSatiri(simge, ad ?: durum, alt = if (ad == null) alt else listOfNotNull(durum, alt).joinToString(" · "), sag = sag)
    when (d) {
        TaramaDurumu.Yok -> satir("Hazırlanıyor…", null)
        is TaramaDurumu.Suruyor -> satir("Taranıyor", sayfa(d.hazir, d.toplam) + (d.kalanDakika?.let { " · yaklaşık ${sureYaz(it)}" } ?: "") + "\n${d.model}", durdur)
        is TaramaDurumu.Bekliyor -> satir(d.sebep, sayfa(d.hazir, d.toplam), durdur)
        is TaramaDurumu.Durduruldu -> satir("Durduruldu", sayfa(d.hazir, d.toplam), devam)
        is TaramaDurumu.Hazir -> satir("Hazır", "${sayiYaz(d.kitap)} kitap · ${sayiYaz(d.sayfa)} sayfa tarandı", simge = MehazIcons.check)
        is TaramaDurumu.Hata -> satir("Tarama durdu", d.mesaj, devam)
    }
}

internal fun sureYaz(dakika: Int): String = if (dakika < 60) "$dakika dk" else "${dakika / 60} sa ${dakika % 60} dk"

/** Kitap seçimi (taranacaklar, karşılaştırma): Kütüphane'deki kitaplar, çoklu. */
@Composable
internal fun KitapSecimi(baslik: String, secili: Set<String>, onChange: (Set<String>) -> Unit, tumu: Boolean, onTamam: () -> Unit) {
    val kitaplar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
    CokluListe(
        baslik = baslik, ipucu = "Kitap ara…",
        ogeler = kitaplar.map { Triple(it.id, listOfNotNull(it.baslik, it.cilt).joinToString(" · "), null) },
        secili = secili, onChange = onChange, onGeri = onTamam, tumu = tumu,
        aciklama = { id -> kitaplar.firstOrNull { it.id == id }?.muellif },
    )
}
