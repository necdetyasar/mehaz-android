package tr.mehaz.app

import tr.mehaz.app.kutuphane.KlasorOkuyucu
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import tr.mehaz.app.kutuphane.Kamera
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import tr.mehaz.app.core.database.kitap.KitapSonucu
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.Adim
import tr.mehaz.app.kutuphane.AdimDurumu
import tr.mehaz.app.kutuphane.EklenenBelge
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.IceAktarmaDurumu
import tr.mehaz.app.kutuphane.Kitaplar

/** Dosya seçicide gösterilen türler (K73): PDF, TXT, MD, Me'haz kütüphanesi (HTML); tanınmayan uzantılar için hepsi. */
internal val KITAP_TURLERI = arrayOf(
    "application/pdf", "application/epub+zip", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/plain", "text/markdown", "text/html", "image/*", "application/octet-stream", "*/*",
)

/** Kitap eklemenin üç yolu (3.3.1, K86): Kütüphane'deki + menüsü ve ayrıntı sayfası aynı seçicileri kullanır. */
internal class KitapEkleme(
    val dosya: () -> Unit,
    val klasor: () -> Unit,
    val fotograf: () -> Unit,
    val kamera: () -> Unit,
    /** Kamerayla çekilip henüz eklenmemiş sayfa sayısı. */
    val cekilen: Int,
    val cekileniEkle: () -> Unit,
    val cekileniBirak: () -> Unit,
)

@Composable
internal fun rememberKitapEkleme(): KitapEkleme {
    val context = LocalContext.current
    // 3.0.3 (K80): birden çok dosya seçilebilir; her biri sırayla ayrı kitap olarak eklenir.
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uriler ->
        IceAktarma.ekle(context, uriler)
    }
    // K97: klasördeki (alt klasörler dahil) bütün kitaplar sıraya girer.
    val kapsam = androidx.compose.runtime.rememberCoroutineScope()
    val klasorSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { agac ->
        if (agac != null) kapsam.launch {
            val l = withContext(Dispatchers.IO) { runCatching { KlasorOkuyucu.kitaplar(context, agac) }.getOrNull() }
            if (l.isNullOrEmpty()) android.widget.Toast.makeText(context, if (l == null) "Klasör okunamadı" else "Klasörde eklenebilir dosya yok", android.widget.Toast.LENGTH_LONG).show()
            else IceAktarma.klasorEkle(context, l)
        }
    }
    // Görev 11.5: galeriden fotoğraflar (sistem fotoğraf seçicisi; izin gerekmez) ve kamera (sistemin kamera uygulaması;
    // uygulama CAMERA izni istemez). Her fotoğraf bir sayfa olur, OCR ile okunur.
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(200)) { uriler ->
        IceAktarma.ekle(context, uriler)
    }
    var cekilenler by rememberSaveable { mutableStateOf(listOf<String>()) }
    var bekleyenCekim by rememberSaveable { mutableStateOf<String?>(null) }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tamam ->
        val u = bekleyenCekim
        bekleyenCekim = null
        if (tamam && u != null) cekilenler = cekilenler + u
    }
    BildirimIzni()
    return KitapEkleme(
        dosya = { secici.launch(KITAP_TURLERI) },
        klasor = { klasorSecici.launch(null) },
        fotograf = { galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        kamera = {
            val u = Kamera.yeniDosya(context, ilk = cekilenler.isEmpty())
            bekleyenCekim = u.toString()
            runCatching { kamera.launch(u) }.onFailure { bekleyenCekim = null }
        },
        cekilen = cekilenler.size,
        cekileniEkle = {
            val l = cekilenler.map { android.net.Uri.parse(it) }
            cekilenler = emptyList()
            IceAktarma.ekle(context, l)
        },
        cekileniBirak = { cekilenler = emptyList(); Kamera.temizle(context) },
    )
}

/** Süren adımın satırdaki kısa hâli: "120/300 · 3 dk" → "120 / 300 sayfa · 3 dk". Saf: testte denenir. */
internal fun eklemeYazisi(baslik: String?, ayrinti: String?): String {
    if (ayrinti?.startsWith("Soğuyor") == true) return ayrinti
    val m = ayrinti?.let { Regex("^([\\d.]+)/([\\d.]+)( fotoğraf)?").find(it) } ?: return baslik ?: "Ekleniyor"
    val birim = m.groupValues[3].ifEmpty { " sayfa" }
    return "${m.groupValues[1]} / ${m.groupValues[2]}$birim" + ayrinti.substring(m.range.last + 1)
}

/**
 * Kütüphane'nin üstündeki tek ekleme satırı (3.3.1, K86): sürerken ad, sayfa, çubuk ve pil ısısı; eklenemezse sebebi.
 * Kitap rafa girince satır kaybolur.
 */
@Composable
internal fun EklemeSatiri(ekleme: KitapEkleme, onAyrinti: () -> Unit) {
    val context = LocalContext.current
    val durum = IceAktarma.durum
    val suruyor = IceAktarma.calisiyor
    LaunchedEffect(suruyor, durum, IceAktarma.sonuclar) {
        if (suruyor || IceAktarma.duraklatildi) return@LaunchedEffect
        // Zaten kütüphanede olan ya da yenilenen kitap da sessizce kaybolmasın.
        val tamam = IceAktarma.sonuclar.filter { it.tamam }
        val yazi = when {
            tamam.isEmpty() -> null
            tamam.size > 1 -> "${sayiYaz(tamam.size)} dosya tamam"
            tamam[0].aciklama.endsWith("eklendi") -> "Kitap eklendi"
            else -> tamam[0].aciklama
        }
        yazi?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show() }
        IceAktarma.basarililariKaldir()
    }
    if (ekleme.cekilen > 0) KameraKarti(ekleme)
    if (suruyor || IceAktarma.duraklatildi) {
        val adim = IceAktarma.adimlar.firstOrNull { it.durum == AdimDurumu.SURUYOR }
        val sira = IceAktarma.kuyruk.size.takeIf { it > 0 }?.let { " · ${sayiYaz(it)} sırada" } ?: ""
        AyarGrubu({
            Column {
                AyarSatiri(
                    null, IceAktarma.dosyaAdi ?: "Dosya",
                    alt = (if (suruyor) eklemeYazisi(adim?.baslik, adim?.ayrinti) else IceAktarma.duraklamaSebebi ?: "Duraklatıldı") + sira,
                    onClick = onAyrinti, ileri = true, sag = if (suruyor) ({ PilIsisi() }) else null,
                )
                if (suruyor) DuzCubuk(ilerlemeOrani(durum), Modifier.padding(start = MehazTokens.Space.XL.dp, end = MehazTokens.Space.XL.dp, bottom = MehazTokens.Space.M.dp))
            }
        })
        return
    }
    val (ad, sebep) = eklenemeyen(durum) ?: return
    AyarGrubu({
        AyarSatiri(
            null, ad, alt = sebep, altRenk = MaterialTheme.colorScheme.error, onClick = onAyrinti,
            sag = { MehazIconButton(MehazIcons.close, "Kapat") { IceAktarma.sonucuKapat() } },
        )
    })
}

/** Eklenemeyen dosyanın adı ve sebebi; birden çoksa sayısı. Hata yoksa null. */
private fun eklenemeyen(durum: IceAktarmaDurumu): Pair<String, String>? {
    if (IceAktarma.parolaGerekli) return (IceAktarma.dosyaAdi ?: "PDF") to "Parola gerekli"
    val l = IceAktarma.sonuclar.filter { !it.tamam }
    if (l.size > 1) return "${sayiYaz(l.size)} dosya" to "Eklenemedi"
    if (durum is IceAktarmaDurumu.Hata) return (IceAktarma.dosyaAdi ?: "Dosya") to durum.mesaj
    if (durum is IceAktarmaDurumu.Bitti) {
        val k = durum.rapor.kitaplar.filter { it.durum == KitapSonucu.Durum.HATA || it.durum == KitapSonucu.Durum.ATLANDI }
        if (k.size == 1) return k[0].baslik to (k[0].aciklama ?: "Eklenemedi")
        if (k.size > 1) return (IceAktarma.dosyaAdi ?: "Dosya") to "${sayiYaz(k.size)} kitap eklenemedi"
    }
    return l.singleOrNull()?.let { it.ad to it.aciklama }
}

private fun ilerlemeOrani(durum: IceAktarmaDurumu): Float? = when (durum) {
    is IceAktarmaDurumu.Kopyalaniyor -> durum.toplamBayt?.takeIf { it > 0 }?.let { durum.okunanBayt.toFloat() / it }
    is IceAktarmaDurumu.Aktariliyor -> if (durum.toplamSayfa > 0) durum.sayfa.toFloat() / durum.toplamSayfa else null
    is IceAktarmaDurumu.Bitti -> 1f
    else -> null
}

/** Kamerayla sayfa sayfa çekim: çekilenler kitap olarak eklenene dek Kütüphane'nin üstünde durur. */
@Composable
private fun KameraKarti(e: KitapEkleme) {
    AyarGrubu({
        Column(Modifier.padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.M.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text("${sayiYaz(e.cekilen)} sayfa çekildi", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                Button(onClick = e.cekileniEkle) { Text("Ekle") }
                OutlinedButton(onClick = e.kamera) { Text("Sayfa çek") }
                TextButton(onClick = e.cekileniBirak) { Text("Vazgeç") }
            }
        }
    })
}

/**
 * Eklemenin ayrıntısı (2.4.0, K73; 3.3.1 K86): ekleme satırına dokununca açılır; adım listesi, Duraklat, İptal, sonunda
 * künye. Sayfadan çıkılsa da iş sürer.
 */
@Composable
internal fun ColumnScope.KitapEkleSayfasi(ekleme: KitapEkleme, onBack: () -> Unit, onOku: (String) -> Unit) {
    val context = LocalContext.current
    val durum = IceAktarma.durum
    var duzenle by rememberSaveable { mutableStateOf(false) }
    val eklenen = IceAktarma.eklenen

    // Bilgileri düzenle: aynı sayfada kitap düzenleme (Kütüphane'dekiyle aynı).
    val duzenlenecek = eklenen?.let { e -> Kitaplar.kitap(e.id) }
    if (duzenle && duzenlenecek != null) {
        androidx.activity.compose.BackHandler { duzenle = false }
        KitapDuzenleme(duzenlenecek, onBitti = { duzenle = false })
        return
    }

    val suruyor = IceAktarma.calisiyor
    SubpageHeader(
        when {
            suruyor -> "Kitap ekleniyor"
            durum is IceAktarmaDurumu.Bitti && durum.rapor.eklenenKitap > 0 -> "Kitap eklendi"
            durum is IceAktarmaDurumu.Bitti && durum.rapor.yenilenenKitap > 0 -> "Kitap yenilendi"
            IceAktarma.duraklatildi -> "Duraklatıldı"
            else -> "Kitap ekle"
        },
        onBack,
    )

    if (durum == IceAktarmaDurumu.Bos) {
        // Kapatılmış ya da bitip temizlenmiş iş: gösterilecek bir şey yoksa Kütüphane'ye dönülür.
        if (IceAktarma.sonuclar.isEmpty()) LaunchedEffect(Unit) { onBack() }
        SonucListesi(onOku)
        return
    }

    IlerlemeKarti(durum, IceAktarma.dosyaAdi)
    IsDugmeleri(suruyor)
    val adimlar = IceAktarma.adimlar
    if (adimlar.isNotEmpty()) AdimListesi(adimlar)
    Kuyruk()
    if (IceAktarma.sonuclar.size > 1 || (suruyor && IceAktarma.sonuclar.isNotEmpty())) SonucListesi(onOku)

    if (eklenen != null && durum is IceAktarmaDurumu.Bitti) {
        // Düzenlemeden sonra güncel bilgi görünsün: kitap kaydı varsa oradan.
        KunyeKarti(
            duzenlenecek?.let { k -> eklenen.copy(baslik = k.baslik, muellif = k.muellif, dal = k.dal, dalOtomatik = k.dalOtomatik, dalOnerisi = if (k.dal != null) null else eklenen.dalOnerisi) }
                ?: eklenen,
        )
        Button(onClick = { onOku(eklenen.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Kitabı aç") }
        OutlinedButton(
            onClick = { duzenle = true },
            enabled = duzenlenecek != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Bilgileri düzenle") }
    } else if (durum is IceAktarmaDurumu.Bitti && IceAktarma.adimlar.none { it.anahtar == "kunye" }) {
        // Me'haz kütüphanesi (çok kitap): kitap kitap rapor.
        KitapRaporu(durum.rapor)
    }

    when {
        suruyor -> {
            // Düğmeler yukarıda, dosya kartının altında ([IsDugmeleri]).
        }
        durum is IceAktarmaDurumu.Hata && IceAktarma.parolaGerekli -> {
            // Parolalı PDF: parola yalnız bu ekleme için kullanılır; hiçbir yere yazılmaz.
            var parola by remember { mutableStateOf("") }
            OutlinedTextField(
                value = parola,
                onValueChange = { parola = it },
                label = { Text("PDF parolası") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { val p = parola; parola = ""; IceAktarma.parolayla(context, p) },
                enabled = parola.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Aç") }
            Not("Parola saklanmaz.", Modifier.padding(horizontal = MehazTokens.Space.XS.dp))
            OutlinedButton(onClick = { ekleme.dosya() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Başka dosya seç") }
        }
        IceAktarma.duraklatildi -> Unit
        durum is IceAktarmaDurumu.Hata || durum == IceAktarmaDurumu.IptalEdildiDurum -> {
            Button(onClick = { ekleme.dosya() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Başka dosya seç") }
        }
        durum is IceAktarmaDurumu.Bitti -> {
            OutlinedButton(
                onClick = {
                    IceAktarma.raporuKapat()
                    ekleme.dosya()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Başka kitap ekle") }
        }
    }
    if (suruyor) {
        OutlinedButton(onClick = { ekleme.dosya() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Sıraya ekle") }
    }
}

/**
 * Duraklat / Sürdür / İptal. Dosya kartının hemen altında durur: uzun adım listesinde alt çubuğun arkasında kalmaz.
 * Dokununca ekran aynı anda değişir; okumanın arkada kapanması beklenmez (3.0.2).
 */
@Composable
private fun IsDugmeleri(suruyor: Boolean) {
    val context = LocalContext.current
    val duraklatildi = !suruyor && IceAktarma.duraklatildi
    if (!suruyor && !duraklatildi) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        val boy = Modifier.weight(1f).heightIn(min = 48.dp)
        if (duraklatildi) {
            Button(onClick = { IceAktarma.surdur(context) }, modifier = boy) { Text("Sürdür") }
        } else if (IceAktarma.ocrSuruyor) {
            Button(onClick = { IceAktarma.duraklat() }, modifier = boy) { Text("Duraklat") }
        }
        OutlinedButton(onClick = { if (duraklatildi) IceAktarma.duraklatilaniBirak(context) else IceAktarma.iptal() }, modifier = boy) { Text("İptal") }
    }
}

/** Bildirim izni ekleme başlayınca bir kez sorulur (ilerleme ve "eklendi" bildirimi için); verilmezse ekleme yine çalışır. */
@Composable
private fun BildirimIzni() {
    val context = LocalContext.current
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val suruyor = IceAktarma.calisiyor
    LaunchedEffect(suruyor) {
        if (!suruyor) return@LaunchedEffect
        val p = context.getSharedPreferences("sistem", android.content.Context.MODE_PRIVATE)
        val ad = android.Manifest.permission.POST_NOTIFICATIONS
        if (context.checkSelfPermission(ad) != android.content.pm.PackageManager.PERMISSION_GRANTED && !p.getBoolean("bildirim_soruldu", false)) {
            p.edit().putBoolean("bildirim_soruldu", true).apply()
            izin.launch(ad)
        }
    }
}

/** Sırada bekleyen dosyalar; her biri sıradan çıkarılabilir. */
@Composable
private fun Kuyruk() {
    val l = IceAktarma.kuyruk
    if (l.isEmpty()) return
    AyarBasligi("Sırada · ${sayiYaz(l.size)}")
    if (l.size > 30) Not("İlk 30 gösteriliyor")
    AyarGrubuListe(l.take(30)) { b ->
        AyarSatiri(null, b.ad, sag = { MehazIconButton(MehazIcons.close, "${b.ad} dosyasını sıradan çıkar") { IceAktarma.kuyruktanCikar(b.no) } })
    }
}

/** Aynı seçimde biten dosyalar: eklenenler ve eklenemeyenler sebebiyle. */
@Composable
private fun SonucListesi(onOku: (String) -> Unit) {
    val l = IceAktarma.sonuclar
    if (l.isEmpty()) return
    AyarBasligi(if (l.all { !it.tamam }) "Eklenemeyenler" else "Bitenler")
    AyarGrubuListe(l) { s ->
        val kitap = s.kitap
        AyarSatiri(
            if (s.tamam) MehazIcons.check else MehazIcons.close, s.ad, s.aciklama,
            altRenk = if (s.tamam) null else MaterialTheme.colorScheme.error,
            onClick = if (kitap != null) ({ onOku(kitap) }) else null,
        )
    }
}

/** Üstte yüzde, dosya adı ve çubuk. */
@Composable
private fun IlerlemeKarti(durum: IceAktarmaDurumu, dosyaAdi: String?) {
    val oran = ilerlemeOrani(durum)
    val duraklatildi = IceAktarma.duraklatildi
    val hata = !duraklatildi && (durum is IceAktarmaDurumu.Hata || durum == IceAktarmaDurumu.IptalEdildiDurum)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.L.dp),
            verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        dosyaAdi ?: "Dosya",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Yalnız bu durum satırı canlı bölge: TalkBack ilerlemenin her adımında değil, durum değişince konuşur.
                    Text(
                        when (durum) {
                            is IceAktarmaDurumu.Bitti -> when {
                                durum.rapor.iptalEdildi -> "İptal edildi · ${sayiYaz(durum.rapor.eklenenKitap)} kitap eklendi"
                                durum.rapor.eklenenKitap > 0 -> "Eklendi"
                                durum.rapor.yenilenenKitap > 0 -> "Yenilendi"
                                else -> "Yeni kitap eklenmedi"
                            }
                            is IceAktarmaDurumu.Hata -> "Eklenemedi"
                            IceAktarmaDurumu.IptalEdildiDurum -> if (duraklatildi) "Duraklatıldı" else "İptal edildi"
                            else -> "Ekleniyor"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hata) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (IceAktarma.calisiyor) PilIsisi(Modifier.padding(horizontal = MehazTokens.Space.S.dp))
                if (!hata && !duraklatildi) {
                    Text(
                        oran?.let { "%${(it.coerceIn(0f, 1f) * 100).toInt()}" } ?: "…",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (!hata && !duraklatildi) DuzCubuk(oran)
        }
    }
}

/** ✓ adım listesi: her satırda durum simgesi, başlık, ayrıntı; süren adımda ince çubuk. */
@Composable
private fun AdimListesi(adimlar: List<Adim>) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = MehazTokens.Space.S.dp)) {
            adimlar.forEach { AdimSatiri(it) }
        }
    }
}

@Composable
private fun AdimSatiri(a: Adim) {
    val renk = MaterialTheme.colorScheme
    val baslikRengi = when (a.durum) {
        AdimDurumu.BEKLIYOR, AdimDurumu.ATLANDI -> renk.onSurfaceVariant
        AdimDurumu.HATA -> renk.error
        else -> renk.onSurface
    }
    val durumAdi = when (a.durum) {
        AdimDurumu.TAMAM -> "tamam"
        AdimDurumu.SURUYOR -> "sürüyor"
        AdimDurumu.BEKLIYOR -> "bekliyor"
        AdimDurumu.ATLANDI -> "gerekmedi"
        AdimDurumu.UYARI -> "uyarı"
        AdimDurumu.HATA -> "hata"
    }
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.S.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${a.baslik}, $durumAdi" + (a.ayrinti?.let { ". $it" } ?: "") },
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { AdimSimgesi(a.durum) }
        Spacer(Modifier.width(MehazTokens.Space.L.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(a.baslik, style = MaterialTheme.typography.bodyLarge, color = baslikRengi)
            if (!a.ayrinti.isNullOrBlank()) {
                Text(
                    a.ayrinti,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (a.durum == AdimDurumu.HATA) renk.error else renk.onSurfaceVariant,
                )
            }
            if (a.durum == AdimDurumu.SURUYOR && a.oran != null) DuzCubuk(a.oran, Modifier.padding(top = 4.dp))
        }
    }
}

/** ✓ tamam · ⟳ sürüyor · ○ bekliyor · – gerekmedi · ! uyarı · ✗ hata (simgeler tema rengiyle). */
@Composable
private fun AdimSimgesi(d: AdimDurumu) {
    val renk = MaterialTheme.colorScheme
    when (d) {
        AdimDurumu.TAMAM -> Icon(painterResource(MehazIcons.check), contentDescription = null, tint = renk.primary, modifier = Modifier.size(22.dp))
        AdimDurumu.SURUYOR -> CircularProgressIndicator(strokeWidth = 2.dp, color = renk.primary, modifier = Modifier.size(18.dp))
        AdimDurumu.BEKLIYOR -> Box(Modifier.size(16.dp).clip(CircleShape).border(1.5.dp, LocalMehazColors.current.border, CircleShape))
        AdimDurumu.ATLANDI -> Box(Modifier.width(12.dp).heightIn(min = 2.dp, max = 2.dp).background(renk.onSurfaceVariant, RoundedCornerShape(1.dp)))
        AdimDurumu.UYARI -> Icon(painterResource(MehazIcons.info), contentDescription = null, tint = LocalMehazColors.current.warning, modifier = Modifier.size(22.dp))
        AdimDurumu.HATA -> Icon(painterResource(MehazIcons.close), contentDescription = null, tint = renk.error, modifier = Modifier.size(22.dp))
    }
}

/** Eklenen belgenin künyesi: eser, müellif, ilim dalı ("otomatik" ya da öneri), dil. */
@Composable
private fun KunyeKarti(e: EklenenBelge) {
    AyarBasligi("Kaynak bilgileri")
    val satirlar = buildList<Pair<String, String>> {
        add("Eser" to e.baslik)
        add("Müellif" to (e.muellif ?: "Belirtilmemiş"))
        add(
            "İlim dalı" to when {
                e.dal != null -> dalAdi(e.dal) + if (e.dalOtomatik) " · otomatik" else ""
                e.dalOnerisi != null -> "Belirlenmemiş · öneri: ${dalAdi(e.dalOnerisi)}"
                else -> "Belirlenmemiş"
            },
        )
        add("Kaynak" to (when (e.tur) { "pdf" -> "PDF"; "md" -> "Markdown"; else -> "TXT" } + if (e.dil == "ar") " · Arapça" else " · Türkçe"))
    }
    AyarGrubuListe(satirlar) { (k, v) -> DegerSatiri(k, v) }
}

/** İlim dalı kimliğinden ad: "cat-04-07" → "Fıkıh › İlmihal". */
internal fun dalAdi(id: String): String {
    val ana = IlimDallari.all.firstOrNull { it.id == id.take(6) } ?: return id
    val alt = ana.children.firstOrNull { it.id == id }
    return if (alt != null) "${ana.title} › ${alt.title}" else ana.title
}
