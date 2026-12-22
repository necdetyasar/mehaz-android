package tr.mehaz.app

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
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

/**
 * İçe aktarma (Kitap ekle) ekranı (2.4.0, K73): dosya seçilir, işlem adım adım ✓ listesiyle izlenir, sonunda
 * künye (eser, müellif, otomatik ilim dalı) gösterilir; "Kitabı aç" ve "Bilgileri düzenle". Ekrandan çıkılsa da iş sürer.
 */
@Composable
internal fun ColumnScope.KitapEkleSayfasi(onBack: () -> Unit, onOku: (String) -> Unit) {
    val context = LocalContext.current
    val durum = IceAktarma.durum
    var duzenle by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { IceAktarma.basarililariKaldir() } }
    BildirimIzni()
    // 3.0.3 (K80): birden çok dosya seçilebilir; her biri sırayla ayrı kitap olarak eklenir.
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uriler ->
        IceAktarma.ekle(context, uriler)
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
    fun cek() {
        val u = Kamera.yeniDosya(context, ilk = cekilenler.isEmpty())
        bekleyenCekim = u.toString()
        runCatching { kamera.launch(u) }.onFailure { bekleyenCekim = null }
    }
    val eklenen = IceAktarma.eklenen

    // Bilgileri düzenle: aynı sayfada kitap düzenleme (Kütüphane'dekiyle aynı).
    val duzenlenecek = eklenen?.let { e -> Kitaplar.kitap(e.id) }
    if (duzenle && duzenlenecek != null) {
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
            else -> "İçe aktarma"
        },
        onBack,
    )

    if (cekilenler.isNotEmpty() && !suruyor) {
        KameraOturumu(
            sayi = cekilenler.size,
            onDaha = { cek() },
            onEkle = {
                val l = cekilenler.map { android.net.Uri.parse(it) }
                cekilenler = emptyList()
                IceAktarma.ekle(context, l)
            },
            onVazgec = { cekilenler = emptyList(); Kamera.temizle(context) },
        )
        return
    }

    if (durum == IceAktarmaDurumu.Bos) {
        SonucListesi(onOku)
        BosDurum(
            onSec = { secici.launch(KITAP_TURLERI) },
            onGaleri = { galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onKamera = { cek() },
        )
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
            Not("Parola saklanmaz. PDF parolalı hâliyle saklanır; okuyucuda \"Özgün sayfa\"yı açınca parola yeniden sorulur.", Modifier.padding(horizontal = MehazTokens.Space.XS.dp))
            OutlinedButton(onClick = { secici.launch(KITAP_TURLERI) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Başka dosya seç") }
        }
        IceAktarma.duraklatildi -> Unit
        durum is IceAktarmaDurumu.Hata || durum == IceAktarmaDurumu.IptalEdildiDurum -> {
            Button(onClick = { secici.launch(KITAP_TURLERI) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Başka dosya seç") }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Kütüphaneye dön") }
        }
        durum is IceAktarmaDurumu.Bitti -> {
            OutlinedButton(
                onClick = {
                    IceAktarma.raporuKapat()
                    secici.launch(KITAP_TURLERI)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Başka kitap ekle") }
        }
    }
    if (suruyor) {
        OutlinedButton(onClick = { secici.launch(KITAP_TURLERI) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Sıraya dosya ekle") }
        Not("Ekrandan çıkabilirsin; ekleme arka planda sürer, bitince bildirim gelir.", Modifier.padding(horizontal = MehazTokens.Space.XS.dp))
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
    androidx.compose.runtime.LaunchedEffect(suruyor) {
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
    AyarGrubuListe(l) { b ->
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

/** Kamerayla sayfa sayfa çekim: her çekimden sonra "bir sayfa daha" ya da "kitap olarak ekle". */
@Composable
private fun KameraOturumu(sayi: Int, onDaha: () -> Unit, onEkle: () -> Unit, onVazgec: () -> Unit) {
    Text(
        "$sayi sayfa çekildi. Sayfaları sırayla çekin; bitince kitap olarak ekleyin. Fotoğraflar yalnız telefonda kalır.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MehazTokens.Space.XS.dp),
    )
    Button(onClick = onDaha, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Bir sayfa daha çek") }
    OutlinedButton(onClick = onEkle, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Kitap olarak ekle ($sayi sayfa)") }
    OutlinedButton(onClick = onVazgec, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Vazgeç") }
}

/** Henüz dosya seçilmedi: ne eklenebilir, ne geliyor. */
@Composable
private fun BosDurum(onSec: () -> Unit, onGaleri: () -> Unit, onKamera: () -> Unit) {
    Text(
        "Bir ya da birkaç dosya seç; sırayla kütüphaneye eklenir. Başka uygulamadan da \"Paylaş\" ya da \"Birlikte aç\" ile Me'haz'ı seçebilirsin. Hiçbir şey internete gönderilmez.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MehazTokens.Space.XS.dp),
    )
    AyarBasligi("Eklenebilen dosyalar")
    AyarGrubu(
        { AyarSatiri(MehazIcons.copy, "Metinli PDF", "Sayfalardaki yazı okunur; PDF sayfa numaraları korunur") },
        { AyarSatiri(MehazIcons.edit, "TXT ve Markdown (MD)", "Paragraf ve başlıklarla sayfalara bölünür") },
        { AyarSatiri(MehazIcons.library, "EPUB ve Word (DOCX)", "Bölüm başlıkları İçindekiler olur (kopya korumalı EPUB eklenemez)") },
        { AyarSatiri(MehazIcons.library, "OpenITI mARkdown", "Klasik Arapça metin külliyatının dosyaları; başlık düzeyleri korunur") },
        { AyarSatiri(MehazIcons.search, "Fotoğraf", "Galeriden ya da kamerayla; her fotoğraf bir sayfa, OCR ile okunur") },
        { AyarSatiri(MehazIcons.library, "Me'haz kütüphanesi (HTML)", "Kütüphane dosyasındaki bütün kitaplar") },
        // Paket B (K75): taranmış sayfalar telefonda OCR ile okunur; metin "OCR – kontrol edilmedi" etiketini taşır.
        { AyarSatiri(MehazIcons.search, "Taranmış PDF", "Sayfalar telefonda OCR ile okunur (Türkçe, Arapça); uzun kitap birkaç dakika sürer") },
    )
    Button(onClick = onSec, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(painterResource(MehazIcons.plus), contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text("Dosya seç")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onGaleri, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Fotoğraflardan") }
        OutlinedButton(onClick = onKamera, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Kamerayla çek") }
    }
    Not(
        "Eser adı ve müellif dosya adından, ilim dalı başlıktaki kelimelerden kendiliğinden önerilir; sonradan değiştirebilirsin.",
        Modifier.padding(horizontal = MehazTokens.Space.XS.dp),
    )
}

/** Üstte yüzde, dosya adı ve çubuk. */
@Composable
private fun IlerlemeKarti(durum: IceAktarmaDurumu, dosyaAdi: String?) {
    val oran: Float? = when (durum) {
        is IceAktarmaDurumu.Kopyalaniyor -> durum.toplamBayt?.takeIf { it > 0 }?.let { durum.okunanBayt.toFloat() / it }
        is IceAktarmaDurumu.Aktariliyor -> if (durum.toplamSayfa > 0) durum.sayfa.toFloat() / durum.toplamSayfa else null
        is IceAktarmaDurumu.Bitti -> 1f
        else -> null
    }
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
    Not(
        "Eser adı ve müellif dosya adından ya da ilk başlıktan alındı" +
            (if (e.dalOtomatik) ", ilim dalı başlıktaki kelimelerden seçildi" else "") +
            ". Doğru değilse \"Bilgileri düzenle\"den değiştir; kaydedince onaylanmış sayılır.",
        Modifier.padding(horizontal = MehazTokens.Space.XS.dp),
    )
}

/** İlim dalı kimliğinden ad: "cat-04-07" → "Fıkıh › İlmihal". */
internal fun dalAdi(id: String): String {
    val ana = IlimDallari.all.firstOrNull { it.id == id.take(6) } ?: return id
    val alt = ana.children.firstOrNull { it.id == id }
    return if (alt != null) "${ana.title} › ${alt.title}" else ana.title
}
