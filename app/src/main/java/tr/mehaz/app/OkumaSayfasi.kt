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

/** Eklenecek dosya nereden iner; "Ekle"ye dokununca gösterilir. Model dosyasını uygulama indirmez, kullanıcı indirir. */
internal class Tarif(val ad: String, val boy: String, val adres: String, val dosyalar: List<String>)

private val NUQTA_TARIFI = Tarif("Nuqta", "765 MB", "huggingface.co/SalahALHaismawi/Nuqta-Arabic-OCR-0.8B-GGUF", listOf(Nuqta.Dosya.Q4.ad, Nuqta.Dosya.MMPROJ.ad))

/** Ayarlar › Okuma: taranmış sayfayı yazıya çevirenler; kitap eklerken çalışan yerleşik ikisi ve zor sayfa için isteğe bağlı Nuqta (K76, K80). */
@Composable
internal fun OkumaSayfasi() {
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
    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            { DegerSatiri("Tesseract", "Yerleşik") },
            { DegerSatiri("Waraqa", "Yerleşik") },
            {
                if (kurulu != null && ekleniyor == null) {
                    ModelSatiri(
                        "Nuqta", boyutYaz(NuqtaMotoru.boyut(context)), aktif,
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
    if (kaldir) KaldirPenceresi("Nuqta", boyutYaz(NuqtaMotoru.boyut(context)), onKapat = { kaldir = false }) { NuqtaMotoru.durdur(); NuqtaMotoru.kaldir(context); kaldir = false; yenile++ }
}

/** Dosyanın adresi ve adı; "Dosya seç" indirilen dosyayı seçtirir. */
@Composable
internal fun TarifPenceresi(t: Tarif, onKapat: () -> Unit, onSec: () -> Unit) {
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
internal fun KaldirPenceresi(ad: String, boy: String, onKapat: () -> Unit, onKaldir: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("“$ad” kaldırılsın mı?") },
        text = { Text("Model dosyası ($boy) silinir. Kitaplar ve notlar etkilenmez.") },
        confirmButton = { TextButton(onClick = onKaldir) { Text("Kaldır", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}

/** Model satırı: adı, boyu ve Aktif/Pasif anahtarı; satıra dokununca menü. */
@Composable
internal fun ModelSatiri(ad: String, boy: String, aktif: Boolean, onDegis: (Boolean) -> Unit, menu: List<Pair<String, () -> Unit>>) {
    var acik by remember { mutableStateOf(false) }
    Box {
        AyarSatiri(
            null, ad, alt = listOfNotNull(boy, if (aktif) null else "Pasif").joinToString(" · "), onClick = { acik = true },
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

internal fun boyutYaz(b: Long): String = if (b >= 1_000_000_000) String.format(java.util.Locale.forLanguageTag("tr"), "%.1f GB", b / 1e9) else "${b / 1_000_000} MB"
