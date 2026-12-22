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
import android.graphics.ImageDecoder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.AppearancePreferences
import tr.mehaz.app.core.database.kitap.SayfaDuzeltme
import tr.mehaz.app.core.designsystem.MehazTheme
import tr.mehaz.app.core.designsystem.resolve
import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.PdfBelgesi
import tr.mehaz.app.core.pdf.PdfParolali
import tr.mehaz.app.kutuphane.Durdurulabilir
import tr.mehaz.app.kutuphane.Gorsel
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.NuqtaMotoru
import tr.mehaz.app.kutuphane.OcrAyarlari
import tr.mehaz.app.kutuphane.OzgunDosya
import tr.mehaz.app.kutuphane.Sistem

/**
 * Özgün sayfa ve OCR kontrolü (Paket B, K75; PLAN 8.4, 9.3). Okuyucudaki "Özgün sayfa" ya da "Kontrol et / Düzelt"
 * düğmesiyle, kitap bilgilerinden de sıradaki kontrol edilmemiş sayfayla açılır: üstte PDF sayfası ya da fotoğraf (iki
 * parmakla büyütülür), OCR'lı sayfada altta sayfanın metni. 3.0.3 (K80): sayfa sayfa ilerleme, parolalı PDF (parola
 * yalnız bu ekran açıkken bellekte durur) ve isteğe bağlı "Nuqta ile yeniden oku" (yalnız bu sayfa; karşılaştırılır,
 * kullanıcı kaydetmeden hiçbir şey değişmez).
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
        val sira = if (intent.getStringExtra(EK_SIRA) == SayfaDuzeltme.Sira.GUVEN.name) SayfaDuzeltme.Sira.GUVEN else SayfaDuzeltme.Sira.SAYFA
        val tema = AppearancePreferences(applicationContext).loadTheme()
        setContent {
            MehazTheme(tema.resolve(systemDark = isSystemInDarkTheme())) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    OzgunSayfaEkrani(
                        kitap = kitap,
                        ilkNo = no,
                        duzeltAcik = duzelt,
                        ilkSira = sira,
                        // Ekran geri dışında bir yolla kapansa da okuyucu değişen metni yeniden okusun.
                        onKaydedildi = { setResult(Activity.RESULT_OK) },
                        onKapat = { finish() },
                    )
                }
            }
        }
    }

    companion object {
        private const val EK_KITAP = "kitap"
        private const val EK_SAYFA = "sayfa"
        private const val EK_DUZELT = "duzelt"
        private const val EK_SIRA = "sira"

        fun niyet(context: Context, kitap: String, no: Int, duzelt: Boolean, sira: SayfaDuzeltme.Sira = SayfaDuzeltme.Sira.SAYFA): Intent =
            Intent(context, OzgunSayfaActivity::class.java)
                .putExtra(EK_KITAP, kitap).putExtra(EK_SAYFA, no).putExtra(EK_DUZELT, duzelt).putExtra(EK_SIRA, sira.name)
    }
}

private const val ETIKET = "MehazOzgunSayfa"

/** Ekranın bir sayfa için okuduğu bilgi. */
private class Acilis(
    val no: Int,
    val baslik: String,
    val goruntu: Bitmap?,
    val ozgun: OzgunDosya.Oge?,
    /** PDF parola istiyor (verilen parola tutmadı ya da hiç verilmedi). */
    val parolaGerekli: Boolean,
    val ocr: SayfaDuzeltme.OcrSayfasi?,
    val ilerleme: SayfaDuzeltme.Ilerleme,
)

private fun ac(app: Context, kitap: String, no: Int, genislikPiksel: Int, parola: String?): Acilis {
    val vt = KutuphaneDeposu.vt(app)
    class Bilgi(val baslik: String, val sha: String?, val ocr: SayfaDuzeltme.OcrSayfasi?, val ilerleme: SayfaDuzeltme.Ilerleme)
    val b = KutuphaneDeposu.yazici.submit<Bilgi> {
        val (baslik, sha) = vt.tek("SELECT title, source_sha256 FROM book WHERE id=?", kitap) { (it.metin(0) ?: "") to it.metin(1) } ?: ("" to null)
        val d = SayfaDuzeltme(vt)
        Bilgi(baslik, sha, d.oku(kitap, no), d.ilerleme(kitap))
    }.get()
    val ozgun = OzgunDosya.bul(app, b.sha)?.takeIf { it.sayfali }
    var goruntu: Bitmap? = null
    var parolaGerekli = false
    if (ozgun != null) {
        try {
            goruntu = if (ozgun.fotograf) fotografCiz(ozgun, no, genislikPiksel) else pdfCiz(ozgun.dosyalar.first(), no, genislikPiksel, parola)
        } catch (e: PdfParolali) {
            parolaGerekli = true
        } catch (e: Exception) {
            Log.w(ETIKET, "Özgün sayfa çizilemedi", e)
        }
    }
    return Acilis(no, b.baslik, goruntu, ozgun, parolaGerekli, b.ocr, b.ilerleme)
}

/** PDF'ten ve fotoğraftan gelen kitapta sayfa numarası dosyadaki sırayla aynıdır (1'den başlar). */
private fun pdfCiz(dosya: File, no: Int, genislikPiksel: Int, parola: String?): Bitmap? = PdfBelgesi.ac(dosya, parola).use { b ->
    val sira = no - 1
    if (sira !in 0 until b.sayfaSayisi) return null
    val g = b.boyut(sira)?.first ?: 0f
    if (g <= 0f) return null
    // Ekran genişliğinin iki katı (büyütünce de okunur), en çok ~2400 piksel.
    val gri = b.goruntu(sira, (minOf(genislikPiksel * 2, 2400) / g).coerceIn(0.5f, 6f)) ?: return null
    val renk = IntArray(gri.genislik * gri.yukseklik)
    for (i in renk.indices) {
        val v = gri.piksel[i].toInt() and 0xFF
        renk[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    Bitmap.createBitmap(renk, gri.genislik, gri.yukseklik, Bitmap.Config.ARGB_8888)
}

private fun fotografCiz(o: OzgunDosya.Oge, no: Int, genislikPiksel: Int): Bitmap? {
    val f = o.dosyalar.getOrNull(no - 1) ?: return null
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val en = minOf(genislikPiksel * 2, 2400)
        if (info.size.width > en) d.setTargetSize(en, (info.size.height.toLong() * en / info.size.width).toInt().coerceAtLeast(1))
    }
}

/** Nuqta'nın okuyacağı görüntü: kitap eklerken OCR'a verilenle aynı ölçek (300 nokta/inç, uzun kenar en çok 4200). */
private fun nuqtaGoruntusu(o: OzgunDosya.Oge, no: Int, parola: String?): GriGoruntu? {
    if (o.fotograf) return o.dosyalar.getOrNull(no - 1)?.let { Gorsel.gri(it) }
    return PdfBelgesi.ac(o.dosyalar.first(), parola).use { b ->
        val (g, y) = b.boyut(no - 1) ?: return null
        val olcek = 300f / 72f
        val uzun = maxOf(g, y) * olcek
        b.goruntu(no - 1, if (uzun > 4200f) olcek * 4200f / uzun else olcek)
    }
}

/** "Nuqta ile yeniden oku" işi; ekran kapanınca ya da İptal'de kesilir. */
private class NuqtaIsi {
    @Volatile var kesildi = false
        private set
    private var motor: Durdurulabilir? = null

    @Synchronized fun motor(m: Durdurulabilir?) { motor = m }
    @Synchronized fun kes() {
        kesildi = true
        motor?.durdur()
    }
}

@Composable
private fun OzgunSayfaEkrani(
    kitap: String,
    ilkNo: Int,
    duzeltAcik: Boolean,
    ilkSira: SayfaDuzeltme.Sira,
    onKaydedildi: () -> Unit,
    onKapat: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext
    val kapsam = rememberCoroutineScope()
    val genislik = context.resources.displayMetrics.widthPixels
    var no by remember { mutableIntStateOf(ilkNo) }
    var surum by remember { mutableIntStateOf(0) }
    var sira by remember { mutableStateOf(ilkSira) }
    // Parola yalnız burada, ekran açıkken durur; hiçbir yere yazılmaz.
    var parola by remember { mutableStateOf<String?>(null) }
    var acilis by remember { mutableStateOf<Acilis?>(null) }
    var hata by remember { mutableStateOf(false) }
    var metinAcik by remember { mutableStateOf(duzeltAcik) }
    var degisti by remember { mutableStateOf(false) }
    var bitti by remember { mutableStateOf(false) }
    // Kaydedilmemiş değişiklik varken istenen iş (kapat ya da atla); onay sorulur.
    var bekleyen by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(kitap, no, surum) {
        acilis = null
        hata = false
        degisti = false
        val istenen = no
        withContext(Dispatchers.IO) { runCatching { ac(app, kitap, istenen, genislik, parola) } }
            .onSuccess { acilis = it }
            .onFailure {
                Log.e(ETIKET, "Sayfa açılamadı", it)
                hata = true
            }
    }
    val sor: (() -> Unit) -> Unit = { islem -> if (degisti) bekleyen = islem else islem() }
    val siradaki: () -> Unit = {
        val simdiki = no
        kapsam.launch {
            val sonraki = withContext(Dispatchers.IO) {
                runCatching {
                    KutuphaneDeposu.yazici.submit<Int?> { SayfaDuzeltme(KutuphaneDeposu.vt(app)).siradakiKontrolsuz(kitap, simdiki, sira) }.get()
                }.getOrNull()
            }
            if (sonraki != null) no = sonraki else {
                bitti = true
                surum++
            }
        }
    }
    BackHandler { sor(onKapat) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { sor(onKapat) }) { Text("‹ Geri") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text("Özgün sayfa · s. $no", style = MaterialTheme.typography.titleMedium)
                acilis?.let { a ->
                    Text(
                        listOfNotNull(
                            a.ilerleme.takeIf { it.ocr > 0 }?.let { "${it.kontrol}/${it.ocr} kontrol edildi" },
                            a.baslik.takeIf { it.isNotEmpty() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if ((acilis?.ilerleme?.kalan ?: 0) > 1) {
                TextButton(onClick = { sira = if (sira == SayfaDuzeltme.Sira.SAYFA) SayfaDuzeltme.Sira.GUVEN else SayfaDuzeltme.Sira.SAYFA }) {
                    Text(if (sira == SayfaDuzeltme.Sira.SAYFA) "Sırayla" else "Şüpheli önce")
                }
            }
        }
        if (bitti) {
            Text(
                "Kontrol edilecek başka sayfa kalmadı.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        val a = acilis
        when {
            hata -> Bilgi("Sayfa açılamadı.")
            a == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> key(a) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (a.parolaGerekli) {
                        ParolaSor(yanlis = parola != null) {
                            parola = it
                            surum++
                        }
                    } else {
                        SayfaGoruntusu(a)
                    }
                }
                if (a.ocr != null && !a.parolaGerekli) {
                    if (metinAcik || a.goruntu == null) {
                        Box(Modifier.fillMaxWidth().weight(1.2f)) {
                            Duzeltme(
                                kitap, a, a.ocr, parola,
                                onDegisti = { degisti = it },
                                onKaydedildi = { ileri ->
                                    degisti = false
                                    onKaydedildi()
                                    if (ileri) siradaki() else onKapat()
                                },
                                onAtla = { sor(siradaki) },
                            )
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

    bekleyen?.let { islem ->
        AlertDialog(
            onDismissRequest = { bekleyen = null },
            title = { Text("Değişiklik kaydedilmedi") },
            text = { Text("Bu sayfada yaptığın değişiklik kaydedilmeden bırakılsın mı?") },
            confirmButton = {
                TextButton(onClick = {
                    bekleyen = null
                    degisti = false
                    islem()
                }) { Text("Kaydetmeden devam et") }
            },
            dismissButton = { TextButton(onClick = { bekleyen = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun ParolaSor(yanlis: Boolean, onParola: (String) -> Unit) {
    var p by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        Text("Bu PDF parolalı. Özgün sayfayı görmek için parolasını yaz; parola saklanmaz.", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = p,
            onValueChange = { p = it },
            singleLine = true,
            label = { Text("Parola") },
            isError = yanlis,
            supportingText = if (yanlis) ({ Text("Parola tutmadı.") }) else null,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onParola(p) }, enabled = p.isNotEmpty()) { Text("Aç") }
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
            if (a.ozgun == null) {
                "Bu kitabın orijinal dosyası uygulamada yok (silinmiş, eski sürümle eklenmiş ya da yedekten dönmüş olabilir). " +
                    "Aynı dosyayı Kitap ekle'den yeniden seçersen özgün sayfa burada görünür; metin, notların ve yer imlerin korunur."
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
            contentDescription = "Özgün sayfa",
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
private fun Duzeltme(
    kitap: String,
    a: Acilis,
    sayfa: SayfaDuzeltme.OcrSayfasi,
    parola: String?,
    onDegisti: (Boolean) -> Unit,
    onKaydedildi: (ileri: Boolean) -> Unit,
    onAtla: () -> Unit,
) {
    val app = LocalContext.current.applicationContext
    val gorunum = LocalView.current
    val kapsam = rememberCoroutineScope()
    val no = a.no
    val ozgunVar = a.goruntu != null
    var metin by remember { mutableStateOf(sayfa.metin) }
    var kontrol by remember { mutableStateOf(sayfa.ocr == 2 && ozgunVar) }
    var mesaj by remember { mutableStateOf<String?>(null) }
    var yaziliyor by remember { mutableStateOf(false) }
    // Nuqta: süren iş, geçen saniye ve okuduğu metin (kullanıcı "Bunu kullan" demeden kutuya girmez).
    var nuqtaIsi by remember { mutableStateOf<NuqtaIsi?>(null) }
    var saniye by remember { mutableIntStateOf(0) }
    var nuqtaMetni by remember { mutableStateOf<String?>(null) }
    var nuqtaGoster by remember { mutableStateOf(false) }
    val nuqtaKurulu = remember { NuqtaMotoru.kurulu(app) != null }
    // Başka sayfa da kontrol bekliyor mu (açık sayfa hariç).
    val baskaVar = a.ilerleme.kalan - (if (sayfa.ocr == 1) 1 else 0) > 0
    val degisik = metin != sayfa.metin || (ozgunVar && kontrol != (sayfa.ocr == 2))
    LaunchedEffect(degisik) { onDegisti(degisik) }
    LaunchedEffect(nuqtaIsi) {
        saniye = 0
        while (nuqtaIsi != null) {
            delay(1000)
            saniye++
        }
    }
    DisposableEffect(nuqtaIsi) {
        val i = nuqtaIsi
        // Okuma dakikalar sürer: ekran kapanmasın.
        gorunum.keepScreenOn = i != null
        onDispose {
            gorunum.keepScreenOn = false
            i?.kes()
        }
    }

    fun nuqtaBaslat() {
        val o = a.ozgun ?: return
        if (IceAktarma.mesgul) {
            mesaj = "Kitap ekleme sürüyor; bitince dene."
            return
        }
        mesaj = null
        nuqtaMetni = null
        nuqtaGoster = false
        val i = NuqtaIsi()
        nuqtaIsi = i
        kapsam.launch {
            val sonuc = withContext(Dispatchers.IO) {
                try {
                    val g = nuqtaGoruntusu(o, no, parola) ?: throw java.io.IOException("görüntü yok")
                    Result.success(NuqtaMotoru.oku(app, g, OcrAyarlari.boy(app).piksel, { i.kesildi }, { i.motor(it) }))
                } catch (e: Throwable) {
                    Result.failure(e)
                }
            }
            if (nuqtaIsi !== i) return@launch
            nuqtaIsi = null
            if (i.kesildi) return@launch
            val okunan = sonuc.getOrNull()
            when {
                okunan == null || okunan.metin.isBlank() -> {
                    val e = sonuc.exceptionOrNull()
                    Log.e(ETIKET, "Nuqta okuyamadı", e)
                    Sistem.olay(app, "OCR_HATASI", mapOf("motor" to 2L, "bellek_yetersiz" to if (e is OutOfMemoryError) 1L else 0L), e)
                    mesaj = "Nuqta bu sayfayı okuyamadı; şimdiki metin değişmedi."
                }
                else -> {
                    nuqtaMetni = okunan.metin
                    nuqtaGoster = true
                    if (okunan.dongu) mesaj = "Nuqta sayfanın bir yerinde takıldı; sonu eksik olabilir."
                }
            }
        }
    }

    fun kaydet(ileri: Boolean) {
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
                SayfaDuzeltme.Sonuc.KAYDEDILDI -> onKaydedildi(ileri)
                SayfaDuzeltme.Sonuc.DEGISMEDI -> mesaj = if (ozgunVar && !kontrol) "Değişiklik yok. Karşılaştırdıysan kutuyu işaretle." else "Değişiklik yok."
                SayfaDuzeltme.Sonuc.BOS_METIN -> mesaj = "Sayfa metni boş olamaz."
                SayfaDuzeltme.Sonuc.SAYFA_YOK -> mesaj = "Sayfa bulunamadı."
                null -> mesaj = "Kaydedilemedi."
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val etiket = buildString {
                append(if (sayfa.ocr == 2) "OCR · kontrol edildi" else "OCR – kontrol edilmedi")
                sayfa.guven?.let { append(" · güven %").append(it) }
                if (sayfa.duzeltildi) append(" · düzeltildi")
            }
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f, fill = false)) {
                Text(etiket, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Spacer(Modifier.weight(0.01f))
            if (nuqtaKurulu && ozgunVar && nuqtaIsi == null && nuqtaMetni == null) {
                TextButton(onClick = { nuqtaBaslat() }, enabled = !yaziliyor) { Text("Nuqta ile yeniden oku") }
            }
        }
        val suren = nuqtaIsi
        if (suren != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Nuqta bu sayfayı okuyor · ${if (saniye >= 60) "${saniye / 60} dk " else ""}${saniye % 60} sn (dakikalar sürebilir)",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    suren.kes()
                    nuqtaIsi = null
                }) { Text("İptal") }
            }
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val yeni = nuqtaMetni
        if (yeni != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = !nuqtaGoster, onClick = { nuqtaGoster = false }, label = { Text("Şimdiki metin") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = nuqtaGoster, onClick = { nuqtaGoster = true }, label = { Text("Nuqta'nın okuduğu") })
            }
        } else {
            Spacer(Modifier.height(6.dp))
        }
        if (yeni != null && nuqtaGoster) {
            OutlinedTextField(
                value = yeni,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth().weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                supportingText = { Text("Henüz kaydedilmedi. Üstteki özgün sayfayla karşılaştır.") },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    nuqtaMetni = null
                    nuqtaGoster = false
                }) { Text("Vazgeç") }
                Button(onClick = {
                    metin = yeni
                    // Yeni metin eski onayı taşımaz; kullanıcı yeniden karşılaştırır.
                    kontrol = false
                    nuqtaMetni = null
                    nuqtaGoster = false
                }) { Text("Bunu kullan") }
            }
            return@Column
        }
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
                Modifier.fillMaxWidth().clickable { kontrol = !kontrol; mesaj = null },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = kontrol, onCheckedChange = { kontrol = it; mesaj = null })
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
        mesaj?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            val etkin = !yaziliyor && nuqtaIsi == null
            if (baskaVar) {
                TextButton(onClick = onAtla, enabled = !yaziliyor) { Text("Atla") }
                TextButton(onClick = { kaydet(false) }, enabled = etkin) { Text("Kaydet") }
                Button(onClick = { kaydet(true) }, enabled = etkin) { Text("Kaydet, sıradaki") }
            } else {
                Button(onClick = { kaydet(false) }, enabled = etkin) { Text("Kaydet") }
            }
        }
    }
}
