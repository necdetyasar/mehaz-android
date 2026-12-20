package tr.mehaz.app.okuyucu

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.AppearancePreferences
import tr.mehaz.app.core.database.kitap.SayfaDuzeltme
import tr.mehaz.app.core.designsystem.MehazTheme
import tr.mehaz.app.core.designsystem.resolve
import tr.mehaz.app.core.pdf.PdfBelgesi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.OzgunPdf

/**
 * Özgün sayfa ve OCR kontrolü (Paket B, K75; PLAN 8.4, 9.3). Okuyucudaki "Özgün sayfa" ya da "Kontrol et / Düzelt"
 * düğmesiyle açılır: üstte PDF'in özgün sayfası (iki parmakla büyütülür), OCR'lı sayfada altta sayfanın metni.
 * Kullanıcı metni düzeltip "Özgün sayfayla karşılaştırdım" işaretini koyunca sayfa "OCR · kontrol edildi" olur;
 * işaret konmadıkça metin "OCR – kontrol edilmedi" kalır. Kaydedilince okuyucu sayfayı yeniden çizer.
 */
class OzgunSayfaActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setRecentsScreenshotEnabled(false)
        val kitap = intent.getStringExtra(EK_KITAP)
        val no = intent.getIntExtra(EK_SAYFA, Int.MIN_VALUE)
        if (kitap == null || no == Int.MIN_VALUE) {
            finish()
            return
        }
        val duzelt = intent.getBooleanExtra(EK_DUZELT, false)
        val tema = AppearancePreferences(applicationContext).loadTheme()
        setContent {
            MehazTheme(tema.resolve(systemDark = isSystemInDarkTheme())) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    OzgunSayfaEkrani(
                        kitap = kitap,
                        no = no,
                        duzeltAcik = duzelt,
                        onKapat = { kaydedildi ->
                            if (kaydedildi) setResult(Activity.RESULT_OK)
                            finish()
                        },
                    )
                }
            }
        }
    }

    companion object {
        private const val EK_KITAP = "kitap"
        private const val EK_SAYFA = "sayfa"
        private const val EK_DUZELT = "duzelt"

        fun niyet(context: Context, kitap: String, no: Int, duzelt: Boolean): Intent =
            Intent(context, OzgunSayfaActivity::class.java)
                .putExtra(EK_KITAP, kitap).putExtra(EK_SAYFA, no).putExtra(EK_DUZELT, duzelt)
    }
}

private const val ETIKET = "MehazOzgunSayfa"

/** Ekranın açılışta okuduğu bilgi. */
private class Acilis(
    val baslik: String,
    val goruntu: Bitmap?,
    /** Özgün PDF bu cihazda yok (eski sürümle eklendi ya da yedekten döndü). */
    val pdfYok: Boolean,
    val ocr: SayfaDuzeltme.OcrSayfasi?,
)

private fun ac(app: Context, kitap: String, no: Int, genislikPiksel: Int): Acilis {
    val vt = KutuphaneDeposu.vt(app)
    val (baslik, sha) = KutuphaneDeposu.yazici.submit<Pair<String, String?>> {
        vt.tek("SELECT title, source_sha256 FROM book WHERE id=?", kitap) { (it.metin(0) ?: "") to it.metin(1) } ?: ("" to null)
    }.get()
    val ocr = KutuphaneDeposu.yazici.submit<SayfaDuzeltme.OcrSayfasi?> { SayfaDuzeltme(vt).oku(kitap, no) }.get()
    val dosya: File? = sha?.let { OzgunPdf.dosya(app, it) }
    var goruntu: Bitmap? = null
    if (dosya != null) {
        try {
            PdfBelgesi.ac(dosya).use { b ->
                // PDF'ten gelen kitapta sayfa numarası PDF'teki sırayla aynıdır (1'den başlar).
                val sira = no - 1
                if (sira in 0 until b.sayfaSayisi) {
                    val g = b.boyut(sira)?.first ?: 0f
                    if (g > 0f) {
                        // Ekran genişliğinin iki katı (büyütünce de okunur), en çok ~2400 piksel.
                        val olcek = (minOf(genislikPiksel * 2, 2400) / g).coerceIn(0.5f, 6f)
                        b.goruntu(sira, olcek)?.let { gri ->
                            val renk = IntArray(gri.genislik * gri.yukseklik)
                            for (i in renk.indices) {
                                val v = gri.piksel[i].toInt() and 0xFF
                                renk[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
                            }
                            goruntu = Bitmap.createBitmap(renk, gri.genislik, gri.yukseklik, Bitmap.Config.ARGB_8888)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(ETIKET, "Özgün sayfa çizilemedi", e)
        }
    }
    return Acilis(baslik, goruntu, dosya == null, ocr)
}

@Composable
private fun OzgunSayfaEkrani(kitap: String, no: Int, duzeltAcik: Boolean, onKapat: (Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext
    val genislik = context.resources.displayMetrics.widthPixels
    var acilis by remember { mutableStateOf<Acilis?>(null) }
    var hata by remember { mutableStateOf(false) }
    var kaydedildi by remember { mutableStateOf(false) }
    LaunchedEffect(kitap, no) {
        val a = withContext(Dispatchers.IO) { runCatching { ac(app, kitap, no, genislik) } }
        a.onSuccess { acilis = it }.onFailure {
            Log.e(ETIKET, "Sayfa açılamadı", it)
            hata = true
        }
    }
    androidx.activity.compose.BackHandler { onKapat(kaydedildi) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onKapat(kaydedildi) }) { Text("‹ Okuyucu") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text("Özgün sayfa · s. $no", style = MaterialTheme.typography.titleMedium)
                acilis?.baslik?.takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val a = acilis
        when {
            hata -> Bilgi("Sayfa açılamadı.")
            a == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> {
                var metinAcik by remember { mutableStateOf(duzeltAcik || a.goruntu == null) }
                Box(Modifier.fillMaxWidth().weight(1f)) { SayfaGoruntusu(a) }
                if (a.ocr != null) {
                    if (metinAcik) {
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            Duzeltme(kitap, no, a.ocr, ozgunVar = a.goruntu != null, onKaydedildi = { kaydedildi = true; onKapat(true) })
                        }
                    } else {
                        TextButton(onClick = { metinAcik = true }, modifier = Modifier.padding(8.dp)) {
                            Text(if (a.ocr.ocr == 2) "Düzelt" else "Kontrol et")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Bilgi(metin: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(metin, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SayfaGoruntusu(a: Acilis) {
    val g = a.goruntu
    if (g == null) {
        Bilgi(
            if (a.pdfYok) {
                "Bu kitabın özgün PDF'i cihazda yok (2.6.0'dan önce eklenmiş ya da yedekten dönmüş olabilir). " +
                    "PDF'i İçe aktarma'dan yeniden eklersen özgün sayfa burada görünür; notların ve yer imlerin korunur."
            } else {
                "Özgün sayfa çizilemedi."
            },
        )
        return
    }
    val bitmap = remember(g) { g.asImageBitmap() }
    var olcek by remember { mutableFloatStateOf(1f) }
    var kayma by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().clipToBounds().background(Color.White)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    olcek = (olcek * zoom).coerceIn(1f, 5f)
                    kayma = if (olcek == 1f) Offset.Zero else kayma + pan
                }
            },
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = "Özgün PDF sayfası",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = olcek
                scaleY = olcek
                translationX = kayma.x
                translationY = kayma.y
            },
        )
    }
}

@Composable
private fun Duzeltme(kitap: String, no: Int, sayfa: SayfaDuzeltme.OcrSayfasi, ozgunVar: Boolean, onKaydedildi: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext
    val kapsam = rememberCoroutineScope()
    var metin by remember { mutableStateOf(sayfa.metin) }
    var kontrol by remember { mutableStateOf(sayfa.ocr == 2 && ozgunVar) }
    var mesaj by remember { mutableStateOf<String?>(null) }
    var yaziliyor by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
        val etiket = buildString {
            append(if (sayfa.ocr == 2) "OCR · kontrol edildi" else "OCR – kontrol edilmedi")
            sayfa.guven?.let { append(" · güven %").append(it) }
            if (sayfa.duzeltildi) append(" · düzeltildi")
        }
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(etiket, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = metin,
            onValueChange = { metin = it; mesaj = null },
            modifier = Modifier.fillMaxWidth().weight(1f),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
            supportingText = { Text("Paragraflar boş satırla ayrılır; başlık satırı \"## \" ile başlar.") },
        )
        // "Kontrol edildi" yalnız özgün sayfa gerçekten görünürken işaretlenebilir (CLAUDE.md, BELGE_ISLEME "OCR").
        // Özgün sayfa yoksa metin yine düzeltilebilir; sayfa "kontrol edilmedi" kalır.
        if (ozgunVar) {
            Row(
                Modifier.fillMaxWidth().clickable { kontrol = !kontrol },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = kontrol, onCheckedChange = { kontrol = it })
                Text("Özgün sayfayla karşılaştırdım · kontrol edildi", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Text(
                "Özgün sayfa görünmediği için \"kontrol edildi\" işaretlenemez; düzeltme kaydedilir, sayfa \"OCR – kontrol edilmedi\" kalır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            mesaj?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.width(8.dp))
            Button(
                enabled = !yaziliyor,
                onClick = {
                    yaziliyor = true
                    kapsam.launch {
                        val sonuc = withContext(Dispatchers.IO) {
                            runCatching {
                                KutuphaneDeposu.yazici.submit<SayfaDuzeltme.Sonuc> {
                                    SayfaDuzeltme(KutuphaneDeposu.vt(app)).kaydet(kitap, no, metin.takeIf { it != sayfa.metin }, if (ozgunVar) kontrol else sayfa.ocr == 2 && metin == sayfa.metin)
                                }.get()
                            }
                        }
                        yaziliyor = false
                        sonuc.onFailure { Log.e(ETIKET, "Düzeltme kaydedilemedi", it) }
                        when (sonuc.getOrNull()) {
                            SayfaDuzeltme.Sonuc.KAYDEDILDI -> onKaydedildi()
                            SayfaDuzeltme.Sonuc.DEGISMEDI -> mesaj = "Değişiklik yok."
                            SayfaDuzeltme.Sonuc.BOS_METIN -> mesaj = "Sayfa metni boş olamaz."
                            SayfaDuzeltme.Sonuc.SAYFA_YOK -> mesaj = "Sayfa bulunamadı."
                            null -> mesaj = "Kaydedilemedi."
                        }
                    }
                },
            ) { Text("Kaydet") }
        }
    }
}
