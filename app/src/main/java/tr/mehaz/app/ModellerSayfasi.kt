package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import tr.mehaz.app.nuqta.Nuqta
import tr.mehaz.app.kutuphane.OcrAyarlari
import tr.mehaz.app.kutuphane.NuqtaMotoru
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Switch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.mim.AnlamDizinleyici
import tr.mehaz.app.mim.HizTesti
import tr.mehaz.app.mim.ModelKaydi
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.PilTasarrufu
import tr.mehaz.app.mim.SesKurulumu
import tr.mehaz.app.mim.TaramaDurumu
import tr.mehaz.app.ses.OkumaHizi
import tr.mehaz.app.ses.Seslendirici

/** Eklenecek dosya nereden iner; "Ekle"ye dokununca gösterilir. Uygulama internete çıkmaz, dosyayı kullanıcı indirir. */
private class Tarif(val ad: String, val boy: String, val adres: String, val dosyalar: List<String>)

private const val NEMOTRON = "sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-1120ms-int8-2026-06-11.tar.bz2"
private const val SUPERTONIC = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2"

private val TARIFLER = mapOf(
    ModelRolu.ANLAM to Tarif("EmbeddingGemma", "334 MB", "huggingface.co/ggml-org/embeddinggemma-300M-GGUF", listOf("embeddinggemma-300M-Q8_0.gguf")),
    ModelRolu.ELEYICI to Tarif("Multilingual Reranker", "157 MB", "huggingface.co/Q-P1NG/multilingual-reranker-small-GGUF", listOf("multilingual-reranker-small-v1.2-Q8_0.gguf")),
    ModelRolu.DIL to Tarif("Gemma 4 E4B", "3,2 GB", "huggingface.co/litert-community/gemma-4-E4B-it-litert-lm", listOf("gemma-4-E4B-it.litertlm")),
    ModelRolu.DINLEME to Tarif("mihu Türkçe", "71 MB", "huggingface.co/mihuai/turkish-stt-66m-v2/tree/main", listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")),
    ModelRolu.ARAPCA_DINLEME to Tarif("Nemotron", "475 MB", "github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/$NEMOTRON", listOf(NEMOTRON)),
    ModelRolu.EZBER to Tarif("Quran ASR", "36 MB", "huggingface.co/Abdou/quran-asr-small/tree/main", listOf("model.int8.onnx", "tokens.txt")),
    ModelRolu.SES to Tarif("Supertonic", "129 MB", "github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/$SUPERTONIC", listOf(SUPERTONIC)),
)
private val NUQTA_TARIFI = Tarif("Nuqta", "765 MB", "huggingface.co/SalahALHaismawi/Nuqta-Arabic-OCR-0.8B-GGUF", listOf(Nuqta.Dosya.Q4.ad, Nuqta.Dosya.MMPROJ.ad))

/**
 * Ayarlar › Modeller (3.1.0 K81; 3.3.1 K86): uygulamanın kullandığı bütün modeller tek yerde. Anahtar modeli çalıştırır
 * ya da durdurur; pasif model bellekten çıkar, dosyası kalır. Silme ayrıdır: satıra dokununca açılan menüde.
 */
@Composable
internal fun ModellerSayfasi(onKarsilastir: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Modeller.yukle(context) }
    DisposableEffect(Unit) { onDispose { Modeller.hatayiKapat() } }
    var kaldirilacak by remember { mutableStateOf<ModelKaydi?>(null) }
    var eklenenRol by rememberSaveable { mutableStateOf(ModelRolu.ANLAM) }
    var hizi by remember { mutableStateOf<ModelKaydi?>(null) }
    var tarif by rememberSaveable { mutableStateOf<ModelRolu?>(null) }
    var tarifModeli by rememberSaveable { mutableStateOf<String?>(null) }
    val modelSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uriler ->
        if (uriler.isNotEmpty()) Modeller.ekle(context, eklenenRol, uriler)
    }
    val tarifSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val k = Modeller.liste.orEmpty().firstOrNull { it.id == tarifModeli }
        if (uri != null && k != null) Modeller.tarifUygula(context, k, uri)
    }

    val bolum: @Composable (ModelRolu) -> Unit = { rol ->
        AyarBasligi(rol.ad)
        val ekleme = Modeller.ekleme
        val satirlar = Modeller.liste.orEmpty().filter { it.rol == rol }.map<ModelKaydi, @Composable () -> Unit> { k ->
            {
                ModelSatiri(
                    modelAdi(k.ad), Modeller.boyutYaz(k.bayt), aktif = Modeller.secili[rol] == k.id,
                    ek = Modeller.grafikte(context, k)?.let { if (it) "Grafik çipi" else "İşlemci" } ?: k.aciklama.takeIf { rol.sesli && it.isNotBlank() }, onDegis = { if (it) Modeller.sec(context, k) else Modeller.pasif(context, k) },
                    uyari = k.uyari,
                    menu = (if (rol == ModelRolu.DIL) listOf("Hız testi" to { hizi = k; HizTesti.baslat(context, k) }) else emptyList()) +
                        (if (rol.sesli) emptyList() else listOf("Ayar dosyası" to { tarifModeli = k.id; tarifSecici.launch(arrayOf("*/*")) })) + ("Kaldır" to { kaldirilacak = k }),
                )
            }
        } + listOf<@Composable () -> Unit> {
            if (ekleme?.rol == rol) Column {
                AyarSatiri(MehazIcons.plus, ekleme.adim, alt = ekleme.oran?.let { "%${(it * 100).toInt()}" })
                Cubuk(ekleme.oran)
            } else {
                AyarSatiri(MehazIcons.plus, "Ekle", onClick = if (ekleme == null) ({ tarif = rol }) else null)
            }
        }
        val aktif = Modeller.secili[rol]
        AyarGrubu(*satirlar.toTypedArray(), *(if (rol == ModelRolu.SES && aktif != null) sesSecimi(aktif) else emptyArray()))
        Modeller.eklemeHatasi?.takeIf { it.first == rol }?.let { Not(it.second, renk = MaterialTheme.colorScheme.error) }
    }

    bolum(ModelRolu.ANLAM)
    bolum(ModelRolu.ELEYICI)
    bolum(ModelRolu.DIL)
    OkumaModelleri()
    bolum(ModelRolu.DINLEME)
    bolum(ModelRolu.ARAPCA_DINLEME)
    bolum(ModelRolu.EZBER)
    bolum(ModelRolu.SES)
    var tasarruf by remember { mutableStateOf(PilTasarrufu.acik(context)) }
    AyarGrubu({
        AyarSatiri(
            MehazIcons.pulse, "Pil tasarrufu", alt = if (!tasarruf && PilTasarrufu.telefonda(context)) "Telefonunki açık, şimdi devrede" else null,
            onClick = { tasarruf = !tasarruf; PilTasarrufu.sec(context, tasarruf) }, sag = { Switch(checked = tasarruf, onCheckedChange = null) },
        )
    })
    // Karşılaştıracak iki model yoksa satır da yoktur (3.5.0, K92).
    if (listOf(ModelRolu.ANLAM, ModelRolu.DIL).any { r -> Modeller.liste.orEmpty().count { it.rol == r } > 1 }) {
        AyarGrubu({ AyarSatiri(MehazIcons.sliders, MenuSayfa.KARSILASTIR.title, onClick = onKarsilastir, ileri = true) })
    }

    tarif?.let { rol ->
        TarifPenceresi(TARIFLER.getValue(rol), onKapat = { tarif = null }) { eklenenRol = rol; tarif = null; modelSecici.launch(arrayOf("*/*")) }
    }
    hizi?.let { k -> HizPenceresi(k) { HizTesti.kapat(); hizi = null } }
    kaldirilacak?.let { k ->
        KaldirPenceresi(
            k.ad, Modeller.boyutYaz(k.bayt), if (k.rol == ModelRolu.ANLAM) "Bu modelin kitap taraması da silinir." else null,
            onKapat = { kaldirilacak = null },
        ) { Modeller.kaldir(context, k); kaldirilacak = null }
    }
}

/** Modelin bu telefondaki hızı: ölçüm bitince sayılar; kapatınca ölçüm bırakılır. */
@Composable
private fun HizPenceresi(k: ModelKaydi, onKapat: () -> Unit) {
    val context = LocalContext.current
    val d = HizTesti.durum?.takeIf { it.model == k.id }
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text(d?.saniyede?.let { "Saniyede ${HizTesti.sayi(it)} kelime" } ?: "Hız testi") },
        text = {
            if (d == null || d.suruyor) LinearProgressIndicator(Modifier.fillMaxWidth())
            else Text(d.hata ?: listOf("İlk kelime ${HizTesti.sayi(d.ilk!!)} sn", "Açılış ${HizTesti.sayi(d.acilis!!)} sn", if (d.grafik) "Grafik çipi" else "İşlemci", "Hızlı yazma ${if (d.hizli) "açık" else "kapalı"}").joinToString("\n"))
        },
        confirmButton = { if (d != null && !d.suruyor) TextButton(onClick = { HizTesti.baslat(context, k) }) { Text("Yeniden ölç") } },
        dismissButton = { TextButton(onClick = onKapat) { Text(if (d == null || d.suruyor) "Vazgeç" else "Kapat") } },
    )
}

/** Mim'in ve derslerin sesi (3.4.1, K91): seçince kısa bir selamla dinletir. Tek sesli modelde satır çıkmaz. */
@Composable
private fun sesSecimi(model: String): Array<@Composable () -> Unit> {
    val context = LocalContext.current
    val sesler = remember(model) { SesKurulumu.sesler(context, model) }
    val okumaHizi: @Composable () -> Unit = {
        var hiz by remember { mutableStateOf(OkumaHizi.secili(context)) }
        AcilirSecim("Okuma hızı", hiz, OkumaHizi.entries.map { Secenek(it, it.baslik) }, {
            hiz = it
            OkumaHizi.sec(context, it)
            Seslendirici.sus()
            Seslendirici.oku(context, SES_ORNEGI, "Selâmün aleyküm. Bugün nasılsın?")
        })
    }
    if (sesler.adlar.size < 2) return arrayOf(okumaHizi)
    return arrayOf(okumaHizi, {
        var secili by remember(model) { mutableIntStateOf(sesler.gecerli(SesKurulumu.kayitliSes(context))) }
        DisposableEffect(Unit) { onDispose { if (Seslendirici.okunan == SES_ORNEGI) Seslendirici.sus() } }
        AcilirSecim("Mim'in sesi", secili, sesler.adlar.mapIndexed { i, ad -> Secenek(i, ad) }, {
            secili = it
            SesKurulumu.sesSec(context, it)
            Seslendirici.sus()
            Seslendirici.oku(context, SES_ORNEGI, "Selâmün aleyküm. Bugün nasılsın?")
        })
    })
}

private const val SES_ORNEGI = "ses-ornegi"

/** Okuma modelleri: kitap eklerken çalışan yerleşik ikisi ve zor sayfa için isteğe bağlı Nuqta (K76, K80). */
@Composable
private fun OkumaModelleri() {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var yenile by remember { mutableIntStateOf(0) }
    val kurulu = remember(yenile) { NuqtaMotoru.kurulu(context) }
    val eksik = remember(yenile) { NuqtaMotoru.eksikler(context) }
    var aktif by remember { mutableStateOf(OcrAyarlari.aktif(context)) }
    var boy by remember { mutableStateOf(OcrAyarlari.boy(context)) }
    var ekleniyor by remember { mutableStateOf<String?>(null) }
    var hata by remember { mutableStateOf<String?>(null) }
    var tarif by rememberSaveable { mutableStateOf(false) }
    var kaldir by remember { mutableStateOf(false) }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uriler ->
        if (uriler.isEmpty()) return@rememberLauncherForActivityResult
        hata = null
        ekleniyor = "Denetleniyor"
        kapsam.launch {
            for (u in uriler) {
                val sonuc = withContext(Dispatchers.IO) {
                    runCatching { NuqtaMotoru.ekle(context, u) { k, t -> if (t > 0) ekleniyor = "%${k * 100 / t}" } }
                }
                sonuc.exceptionOrNull()?.let { hata = it.message ?: "Eklenemedi" }
            }
            ekleniyor = null
            yenile++
        }
    }
    AyarBasligi("Okuma")
    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            { DegerSatiri("Tesseract", "Yerleşik") },
            { DegerSatiri("Waraqa", "Yerleşik") },
            {
                if (kurulu != null && ekleniyor == null) {
                    ModelSatiri(
                        "Nuqta", Modeller.boyutYaz(NuqtaMotoru.boyut(context)), aktif,
                        onDegis = { aktif = it; OcrAyarlari.aktif(context, it) },
                        menu = listOf("Değiştir" to { tarif = true }, "Kaldır" to { kaldir = true }),
                    )
                } else {
                    // İki dosyadan biri eklendiyse öbürü beklenir.
                    AyarSatiri(
                        MehazIcons.plus, "Nuqta ekle",
                        alt = ekleniyor ?: if (eksik.size == 1) "Eksik: ${eksik[0]}" else null,
                        onClick = if (ekleniyor == null) ({ tarif = true }) else null,
                    )
                }
            },
            if (kurulu == null || !aktif) null else ({
                AcilirSecim("Nuqta hızı", boy, OcrAyarlari.Boy.entries.map { Secenek(it, it.ad, aciklama = it.aciklama) }, onSec = { boy = it; OcrAyarlari.boy(context, it) })
            }),
        ).toTypedArray(),
    )
    hata?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
    if (tarif) TarifPenceresi(NUQTA_TARIFI, onKapat = { tarif = false }) { tarif = false; secici.launch(arrayOf("*/*")) }
    if (kaldir) KaldirPenceresi("Nuqta", Modeller.boyutYaz(NuqtaMotoru.boyut(context)), null, onKapat = { kaldir = false }) { NuqtaMotoru.durdur(); NuqtaMotoru.kaldir(context); kaldir = false; yenile++ }
}

/** Dosyanın adresi ve adı; "Dosya seç" indirilen dosyayı seçtirir. */
@Composable
private fun TarifPenceresi(t: Tarif, onKapat: () -> Unit, onSec: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("${t.ad} · ${t.boy}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                Text(if (t.dosyalar.size > 1) "Tarayıcıda indir, sonra ${t.dosyalar.size} dosyayı birlikte seç:" else "Tarayıcıda indir, sonra seç:")
                androidx.compose.foundation.text.selection.SelectionContainer { Text(t.adres) }
                t.dosyalar.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        confirmButton = { TextButton(onClick = onSec) { Text("Dosya seç") } },
        dismissButton = {
            TextButton(onClick = {
                panoyaKopyala(context, "Adres", "https://${t.adres}")
                android.widget.Toast.makeText(context, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("Adresi kopyala") }
        },
    )
}

@Composable
private fun KaldirPenceresi(ad: String, boy: String, ek: String?, onKapat: () -> Unit, onKaldir: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("“$ad” kaldırılsın mı?") },
        text = { Text(listOfNotNull("Model dosyası ($boy) silinir.", ek, "Kitaplar ve notlar etkilenmez.").joinToString(" ")) },
        confirmButton = { TextButton(onClick = onKaldir) { Text("Kaldır", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}

@Composable
private fun Cubuk(oran: Float?) {
    val m = Modifier.fillMaxWidth().padding(start = MehazTokens.Space.XL.dp, end = MehazTokens.Space.XL.dp, bottom = MehazTokens.Space.M.dp)
    if (oran == null) LinearProgressIndicator(m) else LinearProgressIndicator(progress = { oran }, modifier = m)
}

/** Dosya adı satır sonunda kelimenin ortasından bölünmesin: "-" ve "_" boşluk olur. Kayıttaki ad değişmez. */
internal fun modelAdi(ad: String): String = ad.replace('_', ' ').replace(Regex("(?<=[\\p{L}\\d])-(?=[\\p{L}\\d])"), " ")

/** Model satırı: adı, boyu ve Aktif/Pasif anahtarı; satıra dokununca menü. */
@Composable
private fun ModelSatiri(ad: String, boy: String, aktif: Boolean, onDegis: (Boolean) -> Unit, menu: List<Pair<String, () -> Unit>>, uyari: String? = null, ek: String? = null) {
    var acik by remember { mutableStateOf(false) }
    Box {
        AyarSatiri(
            null, ad, alt = listOfNotNull(boy, ek, if (aktif) null else "Pasif", uyari).joinToString(" · "), onClick = { acik = true },
            sag = {
                Switch(
                    checked = aktif, onCheckedChange = onDegis,
                    modifier = Modifier.semantics { contentDescription = ad; stateDescription = if (aktif) "Aktif" else "Pasif" },
                )
            },
        )
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            menu.forEach { (yazi, is_) -> DropdownMenuItem(text = { Text(yazi) }, onClick = { acik = false; is_() }) }
        }
    }
}

/** Sor taramasının satırı (Ayarlar › Arama): yüzde, kalan süre, sürerken pil ısısı ve Durdur / Devam. */
@Composable
internal fun TaramaSatiri(d: TaramaDurumu) {
    val context = LocalContext.current
    val durdur: @Composable () -> Unit = { TextButton(onClick = { AnlamDizinleyici.durdur(context) }) { Text("Durdur") } }
    val devam: @Composable () -> Unit = { TextButton(onClick = { AnlamDizinleyici.surdur(context) }) { Text("Devam") } }
    @Composable fun satir(alt: String?, hata: Boolean = false, sag: (@Composable () -> Unit)? = null) =
        AyarSatiri(MehazIcons.pulse, "Kitap taraması", alt = alt, altRenk = if (hata) MaterialTheme.colorScheme.error else null, sag = sag)
    when (d) {
        TaramaDurumu.Yok -> satir(null)
        is TaramaDurumu.Suruyor -> satir(listOfNotNull("%${yuzde(d.hazir, d.toplam)}", d.kalanDakika?.let(::sureYaz)).joinToString(" · ")) {
            Row(verticalAlignment = Alignment.CenterVertically) { PilIsisi(); durdur() }
        }
        is TaramaDurumu.Bekliyor -> satir("%${yuzde(d.hazir, d.toplam)} · ${d.sebep}", sag = durdur)
        is TaramaDurumu.Durduruldu -> satir("%${yuzde(d.hazir, d.toplam)} · Durdu", sag = devam)
        is TaramaDurumu.Hazir -> satir("${sayiYaz(d.kitap)} kitap · ${sayiYaz(d.sayfa)} sayfa") {
            Icon(painterResource(MehazIcons.check), contentDescription = "Hazır", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
        is TaramaDurumu.Hata -> satir(d.mesaj, hata = true, sag = devam)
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
