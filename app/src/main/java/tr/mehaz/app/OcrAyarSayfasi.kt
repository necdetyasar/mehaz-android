package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.NuqtaMotoru
import tr.mehaz.app.kutuphane.OcrAyarlari
import tr.mehaz.app.nuqta.Nuqta

/**
 * Ayarlar › Kütüphane › OCR (3.0.0, K76; 3.0.3, K80): yerleşik motorlar; en altta isteğe bağlı Nuqta ve dosyaları.
 * Hiçbir şey ağdan indirilmez; dosyaları kullanıcı ekler.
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

    AyarBasligi("Kitap eklerken")
    AyarGrubu(
        { DegerSatiri("Türkçe", "Tesseract · yerleşik") },
        { DegerSatiri("Arapça", "Waraqa · yerleşik") },
    )
    Not("Taranmış sayfalar ve fotoğraflar bu iki motorla okunur; karışık sayfada her satır kendi motoruyla okunur. Ayar gerekmez.")

    AyarBasligi("Zor sayfalar için: Nuqta (isteğe bağlı)")
    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            {
                AyarSatiri(
                    MehazIcons.research, "Nuqta 0.8B",
                    when {
                        ekleniyor != null -> ekleniyor
                        kurulu != null -> "Hazır · ${boyutYaz(NuqtaMotoru.boyut(context))}"
                        else -> "Eklenmedi · eksik: ${eksik.joinToString(", ")}"
                    },
                )
            },
            if (kurulu == null) null else ({
                AcilirSecim(
                    "Görüntü boyu", boy,
                    OcrAyarlari.Boy.entries.map { Secenek(it, it.ad, aciklama = it.aciklama) },
                    onSec = { boy = it; OcrAyarlari.boy(context, it) },
                    icon = MehazIcons.pulse,
                )
            }),
        ).toTypedArray(),
    )
    eklemeHatasi?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
    Row(Modifier.padding(horizontal = MehazTokens.Space.L.dp)) {
        OutlinedButton(
            onClick = { dosyaSecici.launch(arrayOf("*/*")) },
            enabled = ekleniyor == null,
        ) { Text(if (kurulu == null) "Dosya ekle" else "Dosyayı değiştir") }
        if (kurulu != null || eksik.size < 2) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            OutlinedButton(onClick = { NuqtaMotoru.kaldir(context); yenile++ }, enabled = ekleniyor == null) { Text("Kaldır") }
        }
    }
    Not(
        "Nuqta kitap eklerken çalışmaz. Bir Arapça sayfa kötü okunduysa okuyucuda \"Kontrol et\" › \"Nuqta ile yeniden oku\" ile yalnız " +
            "o sayfa yeniden okunur (dakikalar sürebilir); eski ve yeni metni özgün sayfayla karşılaştırıp beğendiğini kaydedersin. " +
            "Uygulama internete çıkmaz; dosyaları sen indirirsin: huggingface.co/SalahALHaismawi/Nuqta-Arabic-OCR-0.8B-GGUF " +
            "sayfasından ${Nuqta.Dosya.Q4.ad} (560 MB) ve ${Nuqta.Dosya.MMPROJ.ad} (205 MB). Sonra \"Dosya ekle\" ile " +
            "ikisini sırayla seç; dosyanın doğruluğu denetlenir.",
    )
}

private fun boyutYaz(bayt: Long): String = when {
    bayt >= 1L shl 30 -> "%.1f GB".format(bayt / (1L shl 30).toDouble())
    else -> "${bayt / (1L shl 20)} MB"
}
