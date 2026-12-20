package tr.mehaz.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrDuzeni
import tr.mehaz.app.kutuphane.NuqtaMotoru
import tr.mehaz.app.kutuphane.OcrAyarlari
import tr.mehaz.app.kutuphane.OcrOkuyucu
import tr.mehaz.app.nuqta.Nuqta

/** Örnek sayfa denemesinde motor. */
private enum class DenemeMotoru(val ad: String, val aciklama: String) {
    WARAQA("Arapça · Waraqa", "Hızlı, varsayılan"),
    NUQTA("Arapça · Nuqta (hassas)", "Yavaş; model dosyaları eklendiyse"),
    TESSERACT("Türkçe · Tesseract", "Türkçe sayfalar"),
}

/**
 * Ayarlar › Kütüphane › OCR (3.0.0, K76): motorların durumu, Nuqta dosyalarını ekleme, hassas okuma ayarları,
 * örnek sayfa denemesi. Hiçbir şey ağdan indirilmez; dosyaları kullanıcı ekler.
 */
@Composable
internal fun OcrAyarSayfasi() {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var yenile by remember { mutableIntStateOf(0) }
    val kurulu = remember(yenile) { NuqtaMotoru.kurulu(context) }
    val eksik = remember(yenile) { NuqtaMotoru.eksikler(context) }
    var ekleniyor by remember { mutableStateOf<String?>(null) }
    var eklemeHatasi by remember { mutableStateOf<String?>(null) }
    var kip by remember { mutableStateOf(OcrAyarlari.hassasKip(context)) }
    var boy by remember { mutableStateOf(OcrAyarlari.boy(context)) }

    val dosyaSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        eklemeHatasi = null
        ekleniyor = "Denetleniyor…"
        kapsam.launch {
            val sonuc = withContext(Dispatchers.IO) {
                runCatching {
                    NuqtaMotoru.ekle(context, uri) { k, t ->
                        if (t > 0) ekleniyor = "Ekleniyor · %${(k * 100 / t)}"
                    }
                }
            }
            ekleniyor = null
            sonuc.exceptionOrNull()?.let { eklemeHatasi = it.message ?: "Eklenemedi" }
            yenile++
        }
    }

    AyarBasligi("Okuma motorları")
    AyarGrubu(
        { DegerSatiri("Türkçe", "Tesseract · yerleşik") },
        { DegerSatiri("Arapça", "Waraqa · yerleşik") },
        {
            AyarSatiri(
                MehazIcons.research, "Hassas okuma (Nuqta 0.8B)",
                when {
                    ekleniyor != null -> ekleniyor
                    kurulu != null -> "Hazır · ${boyutYaz(NuqtaMotoru.boyut(context))}"
                    else -> "Eklenmedi · eksik: ${eksik.joinToString(", ")}"
                },
                altRenk = if (eklemeHatasi != null) MaterialTheme.colorScheme.error else null,
            )
        },
    )
    eklemeHatasi?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
    Row(Modifier.padding(horizontal = MehazTokens.Space.L.dp)) {
        OutlinedButton(
            onClick = { dosyaSecici.launch(arrayOf("*/*")) },
            enabled = ekleniyor == null,
        ) { Text(if (kurulu == null) "Dosya ekle" else "Dosyayı değiştir") }
        if (kurulu != null || eksik.size < 2) {
            androidx.compose.foundation.layout.Spacer(Modifier.padding(start = MehazTokens.Space.S.dp))
            OutlinedButton(onClick = { NuqtaMotoru.kaldir(context); yenile++ }, enabled = ekleniyor == null) { Text("Kaldır") }
        }
    }
    Not(
        "Nuqta, Waraqa'nın zorlandığı eski baskı, harekeli ve fotoğraf sayfaları için ikinci okuyucudur. Uygulama " +
            "internete çıkmaz; dosyaları siz indirirsiniz: huggingface.co/SalahALHaismawi/Nuqta-Arabic-OCR-0.8B-GGUF " +
            "sayfasından ${Nuqta.Dosya.Q4.ad} (560 MB) ve ${Nuqta.Dosya.MMPROJ.ad} (205 MB). Sonra \"Dosya ekle\" ile " +
            "ikisini sırayla seçin; dosyanın doğruluğu özetle denetlenir.",
    )

    AyarBasligi("Hassas okuma")
    AyarGrubu(
        {
            AcilirSecim(
                "Ne zaman", kip,
                OcrAyarlari.HassasKip.entries.map { Secenek(it, it.ad, aciklama = it.aciklama) },
                onSec = { kip = it; OcrAyarlari.hassasKip(context, it) },
                icon = MehazIcons.sliders,
                etkin = kurulu != null,
            )
        },
        {
            AcilirSecim(
                "Görüntü boyu", boy,
                OcrAyarlari.Boy.entries.map { Secenek(it, it.ad, aciklama = it.aciklama) },
                onSec = { boy = it; OcrAyarlari.boy(context, it) },
                icon = MehazIcons.pulse,
                etkin = kurulu != null,
            )
        },
    )
    if (kurulu == null) Not("Nuqta dosyaları eklenince bu ayarlar açılır.")

    OrnekSayfaDene(kurulu != null)
}

@Composable
private fun OrnekSayfaDene(nuqtaVar: Boolean) {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var motor by remember { mutableStateOf(DenemeMotoru.WARAQA) }
    var calisiyor by remember { mutableStateOf(false) }
    var sonuc by remember { mutableStateOf<String?>(null) }
    var bilgi by remember { mutableStateOf<String?>(null) }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        calisiyor = true
        sonuc = null
        bilgi = null
        val m = motor
        val px = OcrAyarlari.boy(context).piksel
        kapsam.launch {
            val r = withContext(Dispatchers.Default) { runCatching { dene(context, uri, m, px) } }
            calisiyor = false
            r.onSuccess { (metin, ek) -> sonuc = metin; bilgi = ek }
            r.onFailure { bilgi = it.message ?: "Okunamadı" }
        }
    }

    AyarBasligi("Örnek sayfa dene")
    AyarGrubu(
        {
            AcilirSecim(
                "Motor", motor,
                DenemeMotoru.entries.filter { it != DenemeMotoru.NUQTA || nuqtaVar }.map { Secenek(it, it.ad, aciklama = it.aciklama) },
                onSec = { motor = it },
                icon = MehazIcons.research,
                etkin = !calisiyor,
            )
        },
        {
            AyarSatiri(
                MehazIcons.plus, if (calisiyor) "Okunuyor…" else "Sayfa fotoğrafı seç",
                "Bir kitap sayfasının fotoğrafını ya da görüntüsünü seçin; sonuç kaydedilmez.",
                onClick = if (calisiyor) null else ({ secici.launch(arrayOf("image/*")) }),
            )
        },
    )
    bilgi?.let { Not(it) }
    sonuc?.let { metin ->
        Column(Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
            Text("OCR – kontrol edilmedi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            SelectionContainer {
                Text(
                    metin.ifBlank { "(metin bulunamadı)" },
                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                    modifier = Modifier.padding(top = MehazTokens.Space.XS.dp),
                )
            }
        }
    }
}

/** Görüntüyü okur; döner: metin ve "süre · motor · güven" bilgisi. */
private fun dene(context: Context, uri: Uri, motor: DenemeMotoru, piksel: Int): Pair<String, String> {
    val g = griOku(context, uri)
    val bas = SystemClock.elapsedRealtime()
    val (metin, ek) = when (motor) {
        DenemeMotoru.NUQTA -> {
            val nq = NuqtaMotoru.ac(context) ?: error("Nuqta açılamadı")
            nq.use { val r = it.oku(g, piksel); r.metin to (if (r.dongu) " · tekrar kesildi" else "") }
        }
        else -> {
            val dil = if (motor == DenemeMotoru.TESSERACT) OcrDuzeni.TURKCE else OcrDuzeni.ARAPCA
            val ok = OcrOkuyucu.ac(context, dil) ?: error("OCR motoru açılamadı")
            ok.use {
                val d = OcrDuzeni.duzenle(it.oku(g))
                d.satirlar.joinToString("\n") { s -> s.metin } to " · güven %${d.guven}"
            }
        }
    }
    val sn = (SystemClock.elapsedRealtime() - bas) / 100 / 10.0
    return metin to "${motor.ad} · ${sn} sn$ek"
}

/** Görüntüyü gri tonlamaya çevirir; çok büyükse uzun kenarı 4200 piksele indirilir. */
private fun griOku(context: Context, uri: Uri): GriGoruntu {
    val kaynak = ImageDecoder.createSource(context.contentResolver, uri)
    val bmp = ImageDecoder.decodeBitmap(kaynak) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val uzun = maxOf(info.size.width, info.size.height)
        if (uzun > 4200) {
            val o = 4200f / uzun
            d.setTargetSize((info.size.width * o).toInt(), (info.size.height * o).toInt())
        }
    }.copy(Bitmap.Config.ARGB_8888, false)
    val w = bmp.width
    val h = bmp.height
    val p = IntArray(w * h)
    bmp.getPixels(p, 0, w, 0, 0, w, h)
    bmp.recycle()
    val out = ByteArray(w * h)
    for (i in p.indices) {
        val c = p[i]
        out[i] = ((((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000).toByte()
    }
    return GriGoruntu(out, w, h)
}

private fun boyutYaz(bayt: Long): String = when {
    bayt >= 1L shl 30 -> "%.1f GB".format(bayt / (1L shl 30).toDouble())
    else -> "${bayt / (1L shl 20)} MB"
}
