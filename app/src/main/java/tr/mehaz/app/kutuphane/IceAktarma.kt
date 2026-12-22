package tr.mehaz.app.kutuphane

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.pdf.PdfCozucu
import tr.mehaz.app.core.pdf.OcrDuzeni
import tr.mehaz.app.core.database.kitap.Bicimler
import tr.mehaz.app.core.database.kitap.BelgeIcerigi
import tr.mehaz.app.core.database.kitap.BelgeKitabi
import tr.mehaz.app.core.database.kitap.BelgeMetni
import tr.mehaz.app.core.database.kitap.BelgeYazici
import tr.mehaz.app.core.database.kitap.IceAktarici
import tr.mehaz.app.core.database.kitap.IceAktarmaRaporu
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.database.kitap.KitapDosyasiHatasi
import tr.mehaz.app.core.database.kitap.KitapSonucu
import tr.mehaz.app.core.database.kitap.KunyeTahmini
import tr.mehaz.app.core.database.kitap.KutuphaneOzeti
import tr.mehaz.app.core.database.kitap.kutuphaneOzeti
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.Executors

/** Kitap Ekle ekranının durumu. */
sealed interface IceAktarmaDurumu {
    data object Bos : IceAktarmaDurumu
    data class Kopyalaniyor(val okunanBayt: Long, val toplamBayt: Long?) : IceAktarmaDurumu
    data object Taraniyor : IceAktarmaDurumu
    data class Aktariliyor(val kitapSirasi: Int, val kitapSayisi: Int, val kitapAdi: String, val sayfa: Int, val toplamSayfa: Int) : IceAktarmaDurumu
    data class Bitti(val rapor: IceAktarmaRaporu) : IceAktarmaDurumu
    data class Hata(val mesaj: String) : IceAktarmaDurumu
    data object IptalEdildiDurum : IceAktarmaDurumu
}

/** İçe aktarma adımının durumu (K73: ✓ adım listesi). */
enum class AdimDurumu { BEKLIYOR, SURUYOR, TAMAM, ATLANDI, UYARI, HATA }

/** İçe aktarma ekranındaki bir satır: "✓ Dosya kopyalandı", "⟳ Sayfalar okunuyor 84/320" gibi. */
data class Adim(val anahtar: String, val baslik: String, val durum: AdimDurumu, val ayrinti: String? = null, val oran: Float? = null)

/** Eklenen belgenin künyesi (sonuç kartı için). */
data class EklenenBelge(
    val id: String,
    val baslik: String,
    val muellif: String?,
    val dal: String?,
    val dalOtomatik: Boolean,
    val dalOnerisi: String?,
    val dil: String,
    val tur: String,
)

/** Seçilen dosyanın türü. */
enum class DosyaTuru(val ad: String) {
    MEHAZ("Me'haz kütüphanesi (HTML)"),
    PDF("PDF"),
    TXT("Düz metin (TXT)"),
    MD("Markdown (MD)"),
    // 3.0.0 (K76, Görev 11.5)
    EPUB("EPUB"),
    DOCX("Word (DOCX)"),
    OPENITI("OpenITI mARkdown"),
    GORSEL("Fotoğraf"),
}

/**
 * Kitap ekleme işi (Görev 2.2c; 2.4.0 K73 ile TXT, MD ve metinli PDF). Tek iş parçacığında çalışır; durum
 * Compose'a ana iş parçacığından yazılır. Ekrandan çıkılsa da iş sürer (uygulama açık kaldıkça).
 * Seçilen dosya önce uygulamanın özel alanına kopyalanır (SHA-256 bu sırada hesaplanır), iş bitince silinir;
 * özgün dosya saklanmaz. Tür, dosyanın ilk baytlarından ve adından anlaşılır.
 */
object IceAktarma {
    var durum: IceAktarmaDurumu by mutableStateOf(IceAktarmaDurumu.Bos)
        private set
    var ozet: KutuphaneOzeti? by mutableStateOf(null)
        private set
    /** Adım listesi (✓ / ⟳ / ○ / – / ! / ✗). */
    var adimlar: List<Adim> by mutableStateOf(emptyList())
        private set
    /** Son eklenen belgenin künyesi; Kütüphane.html eklemesinde null. */
    var eklenen: EklenenBelge? by mutableStateOf(null)
        private set
    /** Seçilen dosyanın adı. */
    var dosyaAdi: String? by mutableStateOf(null)
        private set

    val calisiyor: Boolean
        get() = durum is IceAktarmaDurumu.Kopyalaniyor || durum is IceAktarmaDurumu.Taraniyor || durum is IceAktarmaDurumu.Aktariliyor

    /**
     * Tek bir ekleme işi. Duraklat ve İptal ekranı hemen değiştirir ([kes]); işçi arkada kendi işinin bayrağını görüp
     * durur. İptal edilmiş ya da yerine yenisi başlamış işin geç gelen ilerlemesi ekrana yazılmaz (3.0.2, K79).
     */
    private class Is(val uri: Uri?) {
        @Volatile var iptal = false
        @Volatile var duraklat = false
    }

    /** Ekranın gösterdiği iş (yalnız ana iş parçacığı). */
    private var aktif: Is? = null
    /** İşçinin şu an yürüttüğü iş. */
    @Volatile private var yurutulen: Is? = null
    private val iptalIstendi: Boolean get() = yurutulen?.iptal == true

    /** Ekleme sürüyor ya da kesilen iş arkada kapanıyor (geri yükleme ve kitap silme bu sırada başlamaz). */
    val mesgul: Boolean get() = calisiyor || yurutulen != null

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    /** İşçiden ekrana: iş hâlâ ekrandaki işse uygulanır; kesilmiş işten yalnız [son] (gerçek sonuç) alınır. */
    private fun ekrana(son: Boolean = false, islem: () -> Unit) {
        val i = yurutulen
        ana.post { if (i != null && aktif === i && (son || !i.iptal)) islem() }
    }

    private fun yaz(d: IceAktarmaDurumu) {
        val son = d is IceAktarmaDurumu.Bitti || d is IceAktarmaDurumu.Hata || d == IceAktarmaDurumu.IptalEdildiDurum
        ekrana(son) {
            // Duraklatma son anda gelip iş yine de bittiyse gerçek sonuç gösterilir.
            if (d !is IceAktarmaDurumu.IptalEdildiDurum) duraklatilan = null
            durum = d
        }
    }

    /** İşçi tarafındaki adım listesi; her değişiklikte kopyası ekrana gönderilir. */
    private class Adimlar {
        private val liste = ArrayList<Adim>()
        private var son = false
        private fun gonder() { val k = liste.toList(); ekrana(son) { adimlar = k } }
        /** İş bitti: liste, bu sırada İptal'e basılmış olsa da gösterilir (sonuç gerçektir). */
        fun bitti() { son = true; gonder() }
        fun ekle(anahtar: String, baslik: String, durum: AdimDurumu = AdimDurumu.BEKLIYOR, ayrinti: String? = null) {
            liste.removeAll { it.anahtar == anahtar }
            liste += Adim(anahtar, baslik, durum, ayrinti)
            gonder()
        }
        fun yaz(anahtar: String, baslik: String, durum: AdimDurumu, ayrinti: String? = null, oran: Float? = null) {
            val i = liste.indexOfFirst { it.anahtar == anahtar }
            val a = Adim(anahtar, baslik, durum, ayrinti, oran)
            if (i < 0) liste += a else liste[i] = a
            gonder()
        }
        /** Sürmekte olan adım hata olur; bekleyenler kaldırılır. */
        fun hata(mesaj: String) {
            son = true
            val i = liste.indexOfFirst { it.durum == AdimDurumu.SURUYOR }
            if (i >= 0) liste[i] = liste[i].copy(durum = AdimDurumu.HATA, ayrinti = mesaj, oran = null)
            else liste += Adim("hata", "Eklenemedi", AdimDurumu.HATA, mesaj)
            liste.removeAll { it.durum == AdimDurumu.BEKLIYOR }
            gonder()
        }
        fun iptal(mesaj: String? = null, duraklatildi: Boolean = false) {
            son = true
            val i = liste.indexOfFirst { it.durum == AdimDurumu.SURUYOR }
            if (i >= 0) liste[i] = liste[i].copy(durum = if (duraklatildi) AdimDurumu.UYARI else AdimDurumu.HATA, ayrinti = mesaj ?: "İptal edildi; yarım kalan kitap eklenmedi.", oran = null)
            liste.removeAll { it.durum == AdimDurumu.BEKLIYOR }
            gonder()
        }
    }

    /** Kütüphanedeki kitap/sayfa sayılarını veritabanından yeniler. */
    fun ozetiYenile(context: Context) {
        val app = context.applicationContext
        isci.execute {
            val o = runCatching { KutuphaneDeposu.vt(app).kutuphaneOzeti() }
                .onFailure { Log.e(ETIKET, "Kütüphane özeti okunamadı", it) }
                .getOrNull()
            ana.post { ozet = o }
        }
    }

    fun iptal() = kes(duraklat = false)

    /** Duraklat ve İptal: ekran aynı anda değişir, süren okuma kesilir; işçinin kapanması beklenmez. */
    private fun kes(duraklat: Boolean) {
        val i = aktif ?: return
        if (i.iptal || !calisiyor) return
        i.duraklat = duraklat && ocrAdimda && i.uri != null
        i.iptal = true
        val d = i.duraklat
        adimlar = adimlar.filter { it.durum != AdimDurumu.BEKLIYOR }.map {
            if (it.durum != AdimDurumu.SURUYOR) it
            else it.copy(durum = if (d) AdimDurumu.UYARI else AdimDurumu.HATA, ayrinti = if (d) DURAKLATILDI else "İptal edildi.", oran = null)
        }
        if (d) duraklatilan = i.uri
        ocrAdimda = false
        durum = IceAktarmaDurumu.IptalEdildiDurum
        PdfOcr.durdur()
    }

    /** Duraklatılmış eklemeden vazgeçer. Okunan sayfalar saklı kalır: aynı dosya yeniden seçilince atlanır. */
    fun duraklatilaniBirak() {
        if (duraklatilan == null) return
        duraklatilan = null
        aktif = null
        durum = IceAktarmaDurumu.Bos
        adimlar = emptyList()
        dosyaAdi = null
    }

    private const val DURAKLATILDI = "Duraklatıldı. OCR ile okunan sayfalar saklandı; Sürdür'e basınca kaldığı yerden devam eder."

    /** OCR sürüyor: "Duraklat" gösterilir (okunan sayfalar saklanır, [surdur] kaldığı yerden devam eder). */
    val ocrSuruyor: Boolean get() = calisiyor && ocrAdimda
    private var ocrAdimda by mutableStateOf(false)
    /** Duraklatılan dosya; [surdur] aynı dosyayı yeniden başlatır (OCR önbelleği okunmuş sayfaları atlar). */
    var duraklatilan: Uri? by mutableStateOf(null)
        private set
    fun duraklat() = kes(duraklat = true)

    /** Duraklatılan eklemeyi sürdürür; dosyaya artık erişilemiyorsa false (kullanıcı dosyayı yeniden seçer). */
    fun surdur(context: Context): Boolean {
        val u = duraklatilan ?: return false
        val erisilir = runCatching { context.contentResolver.openInputStream(u)?.use { true } ?: false }.getOrDefault(false)
        duraklatilan = null
        if (!erisilir) return false
        baslat(context, u)
        return true
    }

    /** Kitap Ekle ekranından çıkınca (Görev 4.2c): başarılı sonuçlar kaybolur, eklenemeyenler kalır. */
    fun basarililariKaldir() {
        when (val d = durum) {
            is IceAktarmaDurumu.Bitti -> {
                val kalan = d.rapor.kitaplar.filter { it.durum == KitapSonucu.Durum.HATA || it.durum == KitapSonucu.Durum.ATLANDI }
                if (kalan.isEmpty()) {
                    durum = IceAktarmaDurumu.Bos
                    adimlar = emptyList()
                    eklenen = null
                    dosyaAdi = null
                } else {
                    durum = IceAktarmaDurumu.Bitti(d.rapor.copy(kitaplar = kalan, temizlenenOge = 0, bilinmeyenBlok = 0))
                }
            }
            IceAktarmaDurumu.IptalEdildiDurum -> if (duraklatilan == null) { aktif = null; durum = IceAktarmaDurumu.Bos; adimlar = emptyList(); dosyaAdi = null }
            else -> Unit
        }
    }

    /** Bildirim için kısa ilerleme (metin, yapılan, toplam); yalnız OCR sürerken anlamlı. */
    @Volatile private var ocrOzeti: Triple<String, Int, Int>? = null

    fun bildirimOzeti(): Triple<String, Int, Int> = ocrOzeti ?: Triple(dosyaAdi ?: "Kitap ekleniyor", 0, 0)

    private fun sureYaz(saniye: Int): String = when {
        saniye >= 3600 -> "${saniye / 3600} sa ${(saniye % 3600) / 60} dk"
        saniye >= 60 -> "${(saniye + 30) / 60} dk"
        else -> "$saniye sn"
    }

    private val SAYI = NumberFormat.getIntegerInstance(Locale.forLanguageTag("tr"))
    private fun sayi(n: Number) = SAYI.format(n)

    private fun boyut(bayt: Long): String = when {
        bayt >= 1024L * 1024 -> String.format(Locale.forLanguageTag("tr"), "%.1f MB", bayt / (1024.0 * 1024))
        bayt >= 1024 -> "${sayi(bayt / 1024)} KB"
        else -> "${sayi(bayt)} bayt"
    }

    /** Dosyanın türü ([DosyaTanima]); tanınmazsa null. */
    internal fun turBul(ilkBaytlar: ByteArray, ad: String?, mime: String?): DosyaTuru? = DosyaTanima.bul(ilkBaytlar, ad, mime)

    /** Parolalı PDF: parola sorulan dosya (Görev 11.5). Parola hiçbir yere yazılmaz, yalnız o eklemede kullanılır. */
    var parolaBekleyen: Uri? by mutableStateOf(null)
        private set

    /** Parola sorulan PDF'i verilen parolayla yeniden ekler. */
    fun parolayla(context: Context, parola: String) {
        val u = parolaBekleyen ?: return
        baslat(context, u, parola)
    }

    fun baslat(context: Context, uri: Uri, parola: String? = null) {
        if (calisiyor) return
        parolaBekleyen = null
        if (GeriYuklemeIsi.calisiyor) {
            val m = "Yedekten geri yükleme sürüyor; bitince yeniden deneyin."
            adimlar = listOf(Adim("hata", "Eklenemedi", AdimDurumu.HATA, m))
            eklenen = null
            durum = IceAktarmaDurumu.Hata(m)
            return
        }
        val app = context.applicationContext
        val is_ = Is(uri)
        aktif = is_
        ocrAdimda = false
        duraklatilan = null
        durum = IceAktarmaDurumu.Kopyalaniyor(0, null)
        adimlar = emptyList()
        eklenen = null
        dosyaAdi = null
        isci.execute {
            yurutulen = is_
            val klasor = File(app.cacheDir, "ice-aktarma")
            val gecici = File(klasor, "kaynak.bin")
            val a = Adimlar()
            try {
                var ad: String? = null
                var toplam: Long? = null
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        if (!c.isNull(0)) ad = c.getString(0)
                        if (!c.isNull(1)) toplam = c.getLong(1)
                    }
                }
                val mime = runCatching { app.contentResolver.getType(uri) }.getOrNull()
                ekrana { dosyaAdi = ad }
                a.ekle("dosya", "Dosya kopyalanıyor", AdimDurumu.SURUYOR, ad)
                // Geçici kopya (1×) + veritabanında açılmış sayfalar (yaklaşık 3×).
                val bosYer = minOf(app.cacheDir.usableSpace, app.getDatabasePath("x").parentFile?.usableSpace ?: Long.MAX_VALUE)
                val t = toplam
                if (t != null && t * 4 > bosYer) {
                    throw KitapDosyasiHatasi("Telefonda yeterli boş yer yok: dosyanın yaklaşık dört katı kadar yer gerekir.")
                }
                klasor.mkdirs()
                val sha = app.contentResolver.openInputStream(uri)?.use { girdi ->
                    IceAktarici.kopyalaVeOzetle(girdi, gecici, { iptalIstendi }) { n ->
                        yaz(IceAktarmaDurumu.Kopyalaniyor(n, toplam))
                        a.yaz("dosya", "Dosya kopyalanıyor", AdimDurumu.SURUYOR, ad, t?.takeIf { it > 0 }?.let { n.toFloat() / it })
                    }
                } ?: throw java.io.IOException("Dosya açılamadı")
                a.yaz("dosya", "Dosya kopyalandı", AdimDurumu.TAMAM, listOfNotNull(ad, boyut(gecici.length())).joinToString(" · "))

                val ilk = ByteArray(64)
                val okunan = gecici.inputStream().use { it.read(ilk) }.coerceAtLeast(0)
                val tur = turBul(ilk.copyOf(okunan), ad, mime)
                    ?: throw KitapDosyasiHatasi("Bu dosya türü eklenemiyor. Eklenebilenler: PDF, EPUB, Word (DOCX), TXT, MD, OpenITI, fotoğraf (JPEG, PNG, WebP, HEIC) ve Me'haz kütüphane dosyası (HTML).")
                yaz(IceAktarmaDurumu.Taraniyor)
                val rapor = when (tur) {
                    DosyaTuru.MEHAZ -> mehaz(app, gecici, sha, a)
                    DosyaTuru.TXT, DosyaTuru.MD -> metin(app, gecici, sha, ad ?: "Adsız.txt", tur, a)
                    DosyaTuru.PDF -> pdf(app, gecici, sha, ad ?: "Adsız.pdf", a, parola)
                    DosyaTuru.EPUB, DosyaTuru.DOCX, DosyaTuru.OPENITI -> bicim(app, gecici, sha, ad ?: "Adsız", tur, a)
                    DosyaTuru.GORSEL -> gorsel(app, listOf(gecici), sha, ad ?: "Fotoğraf", a)
                }
                if (rapor.eklenenKitap > 0) Sistem.olay(app, "KITAP_EKLENDI", mapOf("kitap" to rapor.eklenenKitap.toLong(), "sayfa" to rapor.eklenenSayfa.toLong()))
                if (rapor.kitaplar.any { it.durum == KitapSonucu.Durum.HATA }) Sistem.olay(app, "ICE_AKTARMA_HATASI")
                a.bitti()
                yaz(IceAktarmaDurumu.Bitti(rapor))
            } catch (e: IptalEdildi) {
                kesildi(a)
            } catch (e: SifreliPdf) {
                ekrana { parolaBekleyen = uri }
                val m = if (parola == null) "Bu PDF parolayla korunuyor. Parolayı yazıp Aç'a basın; parola saklanmaz."
                else "Parola tutmadı. Yeniden deneyin."
                a.hata(m)
                yaz(IceAktarmaDurumu.Hata(m))
            } catch (e: KitapDosyasiHatasi) {
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                val m = e.message ?: "Dosya okunamadı."
                a.hata(m)
                yaz(IceAktarmaDurumu.Hata(m))
            } catch (e: OutOfMemoryError) {
                Log.e(ETIKET, "İçe aktarma: bellek yetersiz", e)
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                val m = "Bellek yetersiz kaldı; içe aktarma durdu. Eklenen kitaplar korunur."
                a.hata(m)
                yaz(IceAktarmaDurumu.Hata(m))
            } catch (e: Exception) {
                // Okuma motoru ortasında kesilince kendi hatasıyla döner; bu bir sorun değil, istenen durdurmadır.
                if (iptalIstendi) { kesildi(a); return@execute }
                Log.e(ETIKET, "İçe aktarma hatası", e)
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                val m = "Beklenmeyen bir sorun oldu, içe aktarma durdu. Eklenen kitaplar korunur."
                a.hata(m)
                yaz(IceAktarmaDurumu.Hata(m))
            } finally {
                ocrOzeti = null
                ekrana(son = true) { ocrAdimda = false }
                gecici.delete()
                yurutulen = null
                val o = runCatching { KutuphaneDeposu.vt(app).kutuphaneOzeti() }.getOrNull()
                ana.post { ozet = o }
                // Yeni kitaplar raflarda görünsün (Görev 2.3).
                Kitaplar.yenile(app)
                // Yeni kitaplar arama dizinine eklenir (Görev 3.1).
                tr.mehaz.app.dizin.Dizinler.degisti(app)
            }
        }
    }

    /** İşçi durdu: son iletiyi yazar (ekran zaten [kes] ile değişmiştir). */
    private fun kesildi(a: Adimlar) {
        val ocrVardi = ocrOzeti != null
        if (yurutulen?.duraklat == true) a.iptal(DURAKLATILDI, duraklatildi = true)
        else a.iptal(if (ocrVardi && yurutulen?.uri != null) "İptal edildi; kitap eklenmedi. OCR ile okunan sayfalar saklandı: aynı dosyayı yeniden seçince kaldığı yerden sürer." else null)
        yaz(IceAktarmaDurumu.IptalEdildiDurum)
    }

    // ---------------------------------------------------------------- Kütüphane.html

    private fun mehaz(app: Context, dosya: File, sha: String, a: Adimlar): IceAktarmaRaporu {
        a.yaz("tur", "Tür: ${DosyaTuru.MEHAZ.ad}", AdimDurumu.TAMAM)
        a.ekle("yaz", "Kitaplar ekleniyor", AdimDurumu.SURUYOR, "Kitap listesi okunuyor")
        a.ekle("dizin", "Arama dizinine eklenecek")
        val rapor = try {
            IceAktarici(KutuphaneDeposu.vt(app)).aktar(dosya, sha, { iptalIstendi }) { i ->
                yaz(IceAktarmaDurumu.Aktariliyor(i.kitapSirasi, i.kitapSayisi, i.kitapAdi, i.islenenSayfa, i.toplamSayfa))
                a.yaz(
                    "yaz", "Kitaplar ekleniyor", AdimDurumu.SURUYOR,
                    "Kitap ${i.kitapSirasi}/${i.kitapSayisi} · ${i.kitapAdi} · ${sayi(i.islenenSayfa)}/${sayi(i.toplamSayfa)} sayfa",
                    if (i.toplamSayfa > 0) i.islenenSayfa.toFloat() / i.toplamSayfa else null,
                )
            }
        } catch (e: KitapDosyasiHatasi) {
            // HTML ama Me'haz kütüphanesi değilse bunu söyle; başka bozukluklarda ileti olduğu gibi.
            val m = e.message ?: "Dosya okunamadı."
            throw KitapDosyasiHatasi(if (m.startsWith("Bu dosya bir Me'haz kütüphanesi değil")) "$m Başka HTML sayfaları sonraki pakette eklenebilecek." else m)
        }
        if (rapor.iptalEdildi) {
            // Tamamlanan kitaplar kalır; yarım kitap geri alındı. Rapor yine gösterilir.
            a.yaz(
                "yaz", "İptal edildi", AdimDurumu.HATA,
                "${sayi(rapor.eklenenKitap)} kitap · ${sayi(rapor.eklenenSayfa)} sayfa eklendi; yarım kalan kitap eklenmedi.",
            )
            a.yaz("dizin", if (rapor.eklenenKitap > 0) "Arama dizini arka planda hazırlanıyor" else "Arama dizini değişmedi", if (rapor.eklenenKitap > 0) AdimDurumu.TAMAM else AdimDurumu.ATLANDI)
            return rapor
        }
        val hataVar = rapor.kitaplar.any { it.durum == KitapSonucu.Durum.HATA || it.durum == KitapSonucu.Durum.ATLANDI }
        a.yaz(
            "yaz", if (rapor.eklenenKitap > 0) "Kitaplar eklendi" else "Yeni kitap eklenmedi",
            if (hataVar) AdimDurumu.UYARI else AdimDurumu.TAMAM,
            "${sayi(rapor.eklenenKitap)} kitap · ${sayi(rapor.eklenenSayfa)} sayfa",
        )
        a.yaz("dizin", if (rapor.eklenenKitap > 0) "Arama dizini arka planda hazırlanıyor" else "Arama dizini değişmedi", AdimDurumu.TAMAM)
        return rapor
    }

    // ---------------------------------------------------------------- TXT ve MD

    private const val EN_BUYUK_METIN = 20L * 1024 * 1024

    private fun metin(app: Context, dosya: File, sha: String, ad: String, tur: DosyaTuru, a: Adimlar): IceAktarmaRaporu {
        if (dosya.length() > EN_BUYUK_METIN) throw KitapDosyasiHatasi("Metin dosyası çok büyük (en çok 20 MB). Dosyayı bölüp ayrı ayrı ekleyin.")
        a.ekle("tur", "Tür: ${tur.ad}", AdimDurumu.SURUYOR)
        a.ekle("duzen", "Sayfalara bölünecek")
        a.ekle("kunye", "Kaynak bilgileri hazırlanacak")
        a.ekle("yaz", "Kütüphaneye yazılacak")
        a.ekle("dizin", "Arama dizinine eklenecek")
        val cozulmus = BelgeMetni.coz(dosya.readBytes())
        if (iptalIstendi) throw IptalEdildi()
        val harf = cozulmus.metin.count { it.isLetter() }
        if (harf == 0) throw KitapDosyasiHatasi("Dosyada okunabilir metin yok.")
        a.yaz("tur", "Tür: ${tur.ad}", AdimDurumu.TAMAM, "Karakter kodlaması ${cozulmus.kodlama} · ${sayi(cozulmus.metin.length)} harf")
        a.yaz("duzen", "Sayfalara bölünüyor", AdimDurumu.SURUYOR)
        val icerik = if (tur == DosyaTuru.MD) BelgeMetni.md(cozulmus.metin) else BelgeMetni.txt(cozulmus.metin)
        if (icerik.sayfalar.isEmpty()) throw KitapDosyasiHatasi("Dosyada okunabilir metin yok.")
        a.yaz(
            "duzen", "Sayfalara bölündü", AdimDurumu.TAMAM,
            "${sayi(icerik.sayfalar.size)} sayfa" + if (icerik.icindekiler.isNotEmpty()) " · ${sayi(icerik.icindekiler.size)} başlık" else " · başlık bulunamadı",
        )
        val dil = BelgeMetni.dil(cozulmus.metin)
        return kitapYaz(app, sha, ad, if (tur == DosyaTuru.MD) "md" else "txt", dil, icerik, a)
    }

    // ---------------------------------------------------------------- EPUB, DOCX, OpenITI (Görev 11.5)

    private fun bicim(app: Context, dosya: File, sha: String, ad: String, tur: DosyaTuru, a: Adimlar): IceAktarmaRaporu {
        a.ekle("tur", "Tür: ${tur.ad}", AdimDurumu.SURUYOR)
        a.ekle("duzen", "Sayfalara bölünecek")
        a.ekle("kunye", "Kaynak bilgileri hazırlanacak")
        a.ekle("yaz", "Kütüphaneye yazılacak")
        a.ekle("dizin", "Arama dizinine eklenecek")
        val md = when (tur) {
            DosyaTuru.EPUB -> Bicimler.epubMd(dosya)
            DosyaTuru.DOCX -> Bicimler.docxMd(dosya)
            else -> {
                if (dosya.length() > EN_BUYUK_METIN) throw KitapDosyasiHatasi("Metin dosyası çok büyük (en çok 20 MB). Dosyayı bölüp ayrı ayrı ekleyin.")
                Bicimler.openItiMd(BelgeMetni.coz(dosya.readBytes()).metin)
            }
        }
        if (iptalIstendi) throw IptalEdildi()
        if (md.none { it.isLetter() }) throw KitapDosyasiHatasi("Dosyada okunabilir metin yok.")
        a.yaz("tur", "Tür: ${tur.ad}", AdimDurumu.TAMAM, "${sayi(md.length)} harf")
        a.yaz("duzen", "Sayfalara bölünüyor", AdimDurumu.SURUYOR)
        val icerik = BelgeMetni.md(md)
        if (icerik.sayfalar.isEmpty()) throw KitapDosyasiHatasi("Dosyada okunabilir metin yok.")
        a.yaz(
            "duzen", "Sayfalara bölündü", AdimDurumu.TAMAM,
            "${sayi(icerik.sayfalar.size)} sayfa" + if (icerik.icindekiler.isNotEmpty()) " · ${sayi(icerik.icindekiler.size)} başlık" else " · başlık bulunamadı",
        )
        // Kaynak türü: Markdown'a çevrildiği için "md" (şemadaki izinli türler: txt, md, pdf).
        return kitapYaz(app, sha, ad, "md", BelgeMetni.dil(md), icerik, a, metinSurumu = if (tur == DosyaTuru.EPUB) Bicimler.EPUB_METIN_SURUMU else 1)
    }

    // ---------------------------------------------------------------- Fotoğraf (Görev 11.5)

    /** Birden çok fotoğrafı (galeri ya da kamera) tek kitap olarak ekler: her fotoğraf bir sayfa, OCR ile okunur. */
    fun baslatGorseller(context: Context, uriler: List<Uri>) {
        if (uriler.isEmpty()) return
        if (uriler.size == 1) { baslat(context, uriler[0]); return }
        if (calisiyor) return
        if (GeriYuklemeIsi.calisiyor) {
            val m = "Yedekten geri yükleme sürüyor; bitince yeniden deneyin."
            adimlar = listOf(Adim("hata", "Eklenemedi", AdimDurumu.HATA, m))
            eklenen = null
            durum = IceAktarmaDurumu.Hata(m)
            return
        }
        val app = context.applicationContext
        val is_ = Is(null)
        aktif = is_
        ocrAdimda = false
        duraklatilan = null
        parolaBekleyen = null
        durum = IceAktarmaDurumu.Kopyalaniyor(0, null)
        adimlar = emptyList()
        eklenen = null
        dosyaAdi = "${uriler.size} fotoğraf"
        isci.execute {
            yurutulen = is_
            val klasor = File(app.cacheDir, "ice-aktarma")
            val dosyalar = ArrayList<File>()
            val a = Adimlar()
            try {
                klasor.mkdirs()
                a.ekle("dosya", "Fotoğraflar kopyalanıyor", AdimDurumu.SURUYOR, "0/${uriler.size}")
                val ozetler = StringBuilder()
                var ilkAd: String? = null
                for ((i, u) in uriler.withIndex()) {
                    if (iptalIstendi) throw IptalEdildi()
                    var ad: String? = null
                    app.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst() && !c.isNull(0)) ad = c.getString(0) }
                    if (ilkAd == null) ilkAd = ad
                    val f = File(klasor, "gorsel-$i.bin")
                    val sha = app.contentResolver.openInputStream(u)?.use { IceAktarici.kopyalaVeOzetle(it, f, { iptalIstendi }) {} }
                        ?: throw java.io.IOException("Fotoğraf açılamadı")
                    dosyalar += f
                    val ilk = ByteArray(64)
                    val n = f.inputStream().use { it.read(ilk) }.coerceAtLeast(0)
                    if (turBul(ilk.copyOf(n), ad, runCatching { app.contentResolver.getType(u) }.getOrNull()) != DosyaTuru.GORSEL) {
                        throw KitapDosyasiHatasi("Birden çok dosya yalnız fotoğraf olarak eklenebilir; \"${ad ?: "dosya ${i + 1}"}\" fotoğraf değil.")
                    }
                    ozetler.append(sha).append('\n')
                    a.yaz("dosya", "Fotoğraflar kopyalanıyor", AdimDurumu.SURUYOR, "${i + 1}/${uriler.size}", (i + 1f) / uriler.size)
                }
                a.yaz("dosya", "Fotoğraflar kopyalandı", AdimDurumu.TAMAM, "${sayi(uriler.size)} fotoğraf")
                // Kitabın özeti: fotoğrafların özetlerinin sırayla özeti (aynı fotoğraflar aynı sırayla → aynı kitap).
                val sha = java.security.MessageDigest.getInstance("SHA-256").digest(ozetler.toString().toByteArray())
                    .joinToString("") { "%02x".format(it) }
                yaz(IceAktarmaDurumu.Taraniyor)
                val ad = ilkAd?.substringBeforeLast('.')?.let { "$it ve ${uriler.size - 1} fotoğraf" } ?: "Fotoğraflar"
                val rapor = gorsel(app, dosyalar, sha, ad, a)
                if (rapor.eklenenKitap > 0) Sistem.olay(app, "KITAP_EKLENDI", mapOf("kitap" to rapor.eklenenKitap.toLong(), "sayfa" to rapor.eklenenSayfa.toLong()))
                a.bitti()
                yaz(IceAktarmaDurumu.Bitti(rapor))
            } catch (e: IptalEdildi) {
                kesildi(a)
            } catch (e: KitapDosyasiHatasi) {
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                val m = e.message ?: "Fotoğraflar okunamadı."
                a.hata(m)
                yaz(IceAktarmaDurumu.Hata(m))
            } catch (e: Throwable) {
                if (iptalIstendi) { kesildi(a); return@execute }
                Log.e(ETIKET, "Fotoğraf ekleme hatası", e)
                Sistem.olay(app, "ICE_AKTARMA_HATASI")
                val m = if (e is OutOfMemoryError) "Bellek yetersiz kaldı; daha az fotoğrafla deneyin." else "Beklenmeyen bir sorun oldu, ekleme durdu."
                a.hata(m)
                yaz(IceAktarmaDurumu.Hata(m))
            } finally {
                ocrOzeti = null
                dosyalar.forEach { it.delete() }
                yurutulen = null
                val o = runCatching { KutuphaneDeposu.vt(app).kutuphaneOzeti() }.getOrNull()
                ana.post { ozet = o }
                Kitaplar.yenile(app)
                tr.mehaz.app.dizin.Dizinler.degisti(app)
            }
        }
    }

    /** Fotoğrafları OCR ile okuyup kitap yazar (her fotoğraf bir sayfa; metin "OCR – kontrol edilmedi"). */
    private fun gorsel(app: Context, dosyalar: List<File>, sha: String, ad: String, a: Adimlar): IceAktarmaRaporu {
        a.yaz("tur", "Tür: Fotoğraf · ${sayi(dosyalar.size)} sayfa", AdimDurumu.TAMAM)
        a.ekle("ocr", "OCR ile okunacak", AdimDurumu.SURUYOR, "Motor açılıyor")
        a.ekle("duzen", "Paragraflar ve başlıklar düzenlenecek")
        a.ekle("kunye", "Kaynak bilgileri hazırlanacak")
        a.ekle("yaz", "Kütüphaneye yazılacak")
        a.ekle("dizin", "Arama dizinine eklenecek")
        IceAktarmaHizmeti.baslat(app)
        val motor = OcrOkuyucu.ac(app, OcrDuzeni.TURKCE_ARAPCA)
            ?: throw KitapDosyasiHatasi("OCR motoru açılamadı; fotoğraflar okunamadı.")
        val sayfalar = ArrayList<List<BelgeMetni.PdfSatiri>>()
        val guvenler = ArrayList<Int?>()
        val bas = android.os.SystemClock.elapsedRealtime()
        PdfOcr.calisan(motor)
        try {
            val m = motor
            for ((i, f) in dosyalar.withIndex()) {
                if (iptalIstendi) throw IptalEdildi()
                ocrOzeti = Triple("OCR · ${sayi(i)}/${sayi(dosyalar.size)}", i, dosyalar.size)
                a.yaz("ocr", "OCR ile okunuyor", AdimDurumu.SURUYOR, "${sayi(i)}/${sayi(dosyalar.size)} fotoğraf", i.toFloat() / dosyalar.size)
                yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, i, dosyalar.size * 2))
                val g = try {
                    Gorsel.gri(f)
                } catch (e: Exception) {
                    throw KitapDosyasiHatasi("${i + 1}. fotoğraf açılamadı (bozuk ya da desteklenmeyen biçim).")
                }
                val d = OcrDuzeni.duzenle(m.oku(g))
                sayfalar += d.satirlar.map { BelgeMetni.PdfSatiri(it.metin, it.baslik, it.paragrafBasi) }
                guvenler += d.guven
                if (iptalIstendi) throw IptalEdildi()
            }
        } finally {
            PdfOcr.calisan(null)
            motor.close()
        }
        val okunan = sayfalar.count { s -> s.sumOf { l -> l.metin.count { it.isLetterOrDigit() } } >= 20 }
        if (okunan == 0) throw KitapDosyasiHatasi("Fotoğraflarda okunabilir yazı bulunamadı; kitap eklenmedi.")
        val ortalama = guvenler.filterNotNull().filter { it > 0 }.let { if (it.isEmpty()) 0 else it.sum() / it.size }
        val saniye = ((android.os.SystemClock.elapsedRealtime() - bas) / 1000).toInt()
        a.yaz(
            "ocr", "OCR tamamlandı", if (ortalama in 1..59) AdimDurumu.UYARI else AdimDurumu.TAMAM,
            listOfNotNull("${sayi(okunan)}/${sayi(dosyalar.size)} sayfada yazı bulundu", "ortalama güven %$ortalama", if (saniye >= 5) sureYaz(saniye) else null, "OCR – kontrol edilmedi").joinToString(" · "),
        )
        a.yaz("duzen", "Paragraflar ve başlıklar düzenleniyor", AdimDurumu.SURUYOR)
        val sonuc = BelgeMetni.pdf(BelgeMetni.PdfGirdisi(sayfalar, ocrGuveni = guvenler.map { it ?: 0 }))
        a.yaz("duzen", "Paragraflar ve başlıklar düzenlendi", AdimDurumu.TAMAM, if (sonuc.icerik.icindekiler.isNotEmpty()) "${sayi(sonuc.icerik.icindekiler.size)} başlık" else "başlık bulunamadı")
        val dil = BelgeMetni.dil(sayfalar.joinToString("\n") { s -> s.joinToString("\n") { it.metin } })
        // Kaynak türü "pdf": OCR'lı sayfa düzeni taranmış PDF'inkiyle aynıdır (şemadaki izinli türler: txt, md, pdf).
        return kitapYaz(app, sha, ad, "pdf", dil, sonuc.icerik, a, sayfaYariIlerleme = dosyalar.size, metinSurumu = BelgeMetni.PDF_METIN_SURUMU)
    }

    // ---------------------------------------------------------------- PDF

    private fun pdf(app: Context, dosya: File, sha: String, ad: String, a: Adimlar, parola: String? = null): IceAktarmaRaporu {
        val toplam = PdfMetni.sayfaSayisi(dosya, parola)
        if (toplam <= 0) throw KitapDosyasiHatasi("PDF'te sayfa yok.")
        a.yaz("tur", "Tür: PDF · ${sayi(toplam)} sayfa", AdimDurumu.TAMAM)
        ozgunuBagla(app, dosya, sha, a, parola)?.let { return it }
        a.ekle("metin", "Sayfalar okunuyor", AdimDurumu.SURUYOR, "0/${sayi(toplam)}")
        a.ekle("ocr", "OCR denetlenecek")
        a.ekle("arapca", "Yazı tipleri denetlenecek")
        a.ekle("duzen", "Paragraflar ve başlıklar düzenlenecek")
        a.ekle("kunye", "Kaynak bilgileri hazırlanacak")
        a.ekle("yaz", "Kütüphaneye yazılacak")
        a.ekle("dizin", "Arama dizinine eklenecek")
        // İlerleme: okuma toplamın yarısı, yazma öbür yarısı.
        var ogretmen: YaziTipiOgretmeni? = null
        val okunan = PdfMetni.oku(
            dosya, { iptalIstendi },
            parola = parola,
            ilerleme = 
{ n, t ->
                yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, n, t * 2))
                a.yaz("metin", "Sayfalar okunuyor", AdimDurumu.SURUYOR, "${sayi(n)}/${sayi(t)}", n.toFloat() / t)
            },
            ogretmen = { b ->
                // Görev 11.4: Arapça yazı tipi varsa birkaç örnek sayfa OCR ile okunur, PDF'in harfleri sınanır.
                YaziTipiOgretmeni(app, b) { k ->
                    a.yaz("arapca", "Yazı tipleri denetleniyor (OCR ile örnek sayfa)", AdimDurumu.SURUYOR, "${sayi(k)}/${PdfCozucu.OGRENME_SAYFA}", k.toFloat() / PdfCozucu.OGRENME_SAYFA)
                }.also { ogretmen = it }
            },
        )
        val n = okunan.sayfaSayisi
        a.yaz("metin", "Sayfalar okundu", AdimDurumu.TAMAM, "${sayi(n)} sayfa")
        var girdi = okunan.girdi
        var ocrKullanilamadi = false
        var ocrSatir = 0
        val isler = PdfOcr.isler(okunan)
        val zatenGuncel = KutuphaneDeposu.vt(app).tek(
            "SELECT 1 FROM book WHERE source_sha256=? AND source_kind='pdf' AND text_revision>=?", sha, BelgeMetni.PDF_METIN_SURUMU,
        ) { true } ?: false
        when {
            isler.bos -> a.yaz("ocr", "OCR gerekmedi", AdimDurumu.ATLANDI, "Bütün sayfalarda metin var")
            zatenGuncel -> a.yaz("ocr", "OCR atlandı", AdimDurumu.ATLANDI, "Bu dosya zaten kütüphanede")
            okunan.yedekMotor -> {
                ocrKullanilamadi = true
                a.yaz("ocr", "OCR yapılamadı", AdimDurumu.UYARI, "PDF motoru yüklenemedi; metni olmayan sayfalar boş kalır.")
            }
            else -> {
                val onceden = PdfOcr.onbellekSayisi(app, sha)
                val ne = listOfNotNull(
                    isler.sayfalar.size.takeIf { it > 0 }?.let { "${sayi(it)} taranmış sayfa" },
                    isler.satirlar.size.takeIf { it > 0 }?.let { "${sayi(it)} okunamayan satır" },
                ).joinToString(" · ")
                a.yaz("ocr", "OCR · $ne", AdimDurumu.SURUYOR, if (onceden > 0) "Önceki yarım işten ${sayi(onceden)} parça hazır; kaldığı yerden sürüyor" else "Başlıyor…", 0f)
                ocrOzeti = Triple("OCR · $ne", 0, isler.toplam)
                ekrana { ocrAdimda = true }
                IceAktarmaHizmeti.baslat(app)
                val bas = android.os.SystemClock.elapsedRealtime()
                val sonuc = PdfOcr.calistir(app, dosya, sha, okunan, isler, { iptalIstendi }, parola) { yapilan, toplamIs, kalan ->
                    val sure = kalan?.let { " · yaklaşık ${sureYaz(it)} kaldı" }.orEmpty()
                    ocrOzeti = Triple("OCR · ${sayi(yapilan)}/${sayi(toplamIs)}$sure", yapilan, toplamIs)
                    yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, yapilan, toplamIs))
                    a.yaz("ocr", "OCR · $ne", AdimDurumu.SURUYOR, "${sayi(yapilan)}/${sayi(toplamIs)}$sure", yapilan.toFloat() / toplamIs.coerceAtLeast(1))
                }
                if (sonuc == null) {
                    ocrKullanilamadi = true
                    a.yaz("ocr", "OCR yapılamadı", AdimDurumu.UYARI, "OCR motoru açılamadı; metni olmayan sayfalar boş kalır. Kitap yine eklenir.")
                } else {
                    girdi = sonuc.girdi
                    ocrSatir = sonuc.okunanSatir
                    val saniye = ((android.os.SystemClock.elapsedRealtime() - bas) / 1000).toInt()
                    val ayrinti = listOfNotNull(
                        sonuc.okunanSayfa.takeIf { it > 0 }?.let { "${sayi(it)} sayfa okundu" },
                        sonuc.bosKalan.takeIf { it > 0 }?.let { "${sayi(it)} sayfada yazı bulunamadı" },
                        sonuc.okunanSatir.takeIf { it > 0 }?.let { "${sayi(it)} satır okundu" },
                        sonuc.birakilanSatir.takeIf { it > 0 }?.let { "${sayi(it)} satır okunamadı (işaretli kaldı)" },
                        if (sonuc.okunanSayfa + sonuc.okunanSatir > 0) "ortalama güven %${sonuc.ortalamaGuven}" else null,
                        "dil: " + when (sonuc.dil) { "tur" -> "Türkçe"; "ara" -> "Arapça"; else -> "Türkçe + Arapça" },
                        if (saniye >= 5) sureYaz(saniye) else null,
                        "OCR – kontrol edilmedi",
                    ).joinToString(" · ")
                    val uyari = sonuc.okunanSayfa + sonuc.okunanSatir == 0 || sonuc.ortalamaGuven in 1..59
                    a.yaz("ocr", if (sonuc.okunanSayfa + sonuc.okunanSatir > 0) "OCR tamamlandı" else "OCR yazı bulamadı", if (uyari) AdimDurumu.UYARI else AdimDurumu.TAMAM, ayrinti)
                }
            }
        }
        val metinli = (0 until n).count { i -> girdi.sayfalar[i].sumOf { s -> s.metin.count { it.isLetterOrDigit() } } >= 20 }
        // Zaten kütüphanedeki taranmış PDF'te OCR atlandığı için metin yoktur; hata değil, "zaten var" sonucuna gidilir.
        if (metinli == 0 && okunan.okunamayanYaziTipi.isEmpty() && !zatenGuncel) {
            throw KitapDosyasiHatasi(
                if (ocrKullanilamadi) "Bu PDF taranmış görünüyor ve OCR yapılamadı; kitap eklenmedi."
                else "PDF'in hiçbir sayfasında okunabilir yazı bulunamadı (resim ya da boş sayfalar olabilir); kitap eklenmedi.",
            )
        }
        if (iptalIstendi) throw IptalEdildi()
        a.yaz("duzen", "Paragraflar ve başlıklar düzenleniyor", AdimDurumu.SURUYOR)
        val sonuc = BelgeMetni.pdf(girdi)
        if (iptalIstendi) throw IptalEdildi()
        val ogrenilen = okunan.cozum?.rapor?.ogrenilenYaziTipleri.orEmpty()
        val sinanan = ogretmen?.okunanSayfa ?: 0
        okunan.cozum?.rapor?.ogrenmeKaydi?.forEach { Log.i(ETIKET, "Yazı tipi öğrenme: $it") }
        val ogrenmeNotu = ogrenilen.takeIf { it.isNotEmpty() }?.let { "${sayi(it.size)} yazı tipinin harfleri örnek sayfalarla öğrenildi" }
        when {
            okunan.yedekMotor -> a.yaz("arapca", "Yazı tipleri denetlenemedi", AdimDurumu.UYARI, "PDF motoru yüklenemedi; Android'in kendi PDF okuyucusu kullanıldı. Arapça sırası bozuk olabilir.")
            okunan.okunamayanYaziTipi.isNotEmpty() || sonuc.okunamayanParca > 0 -> a.yaz(
                "arapca", "Bazı yazılar okunamadı", AdimDurumu.UYARI,
                listOfNotNull(
                    ogrenmeNotu,
                    okunan.cozulenYaziTipi.takeIf { it.isNotEmpty() }?.let { "${sayi(it.size)} eski Arapça yazı tipi çözüldü" },
                    when {
                        sonuc.okunamayanParca > 0 -> "${sayi(sonuc.okunamayanParca)} yerde tanınmayan yazı tipi; yerlerine \"OCR bekliyor\" işareti kondu"
                        ocrSatir > 0 -> "${sayi(okunan.okunamayanYaziTipi.size)} yazı tipi tanınmadı; yazıları OCR ile okundu"
                        else -> "${sayi(okunan.okunamayanYaziTipi.size)} yazı tipi tanınmadı (bu kitapta metni yok)"
                    },
                ).joinToString(" · "),
            )
            ogrenilen.isNotEmpty() -> a.yaz("arapca", "Yazı tipi öğrenildi", AdimDurumu.TAMAM, "$ogrenmeNotu (OCR ile ${sayi(sinanan)} örnek sayfa)")
            okunan.cozulenYaziTipi.isNotEmpty() -> a.yaz("arapca", "Eski Arapça yazı tipi çözüldü", AdimDurumu.TAMAM, "${sayi(okunan.cozulenYaziTipi.size)} yazı tipi Unicode'a çevrildi")
            sinanan > 0 -> a.yaz("arapca", "Yazı tipleri düzgün", AdimDurumu.TAMAM, "PDF'in harfleri OCR ile ${sayi(sinanan)} örnek sayfada sınandı")
            else -> a.yaz("arapca", "Yazı tipleri düzgün", AdimDurumu.ATLANDI, "Onarım gerekmedi")
        }
        a.yaz(
            "duzen", "Paragraflar ve başlıklar düzenlendi", AdimDurumu.TAMAM,
            listOfNotNull(
                sonuc.atilanSatir.takeIf { it > 0 }?.let { "${sayi(it)} üst/alt bilgi ve sayfa no satırı ayıklandı" },
                when {
                    sonuc.icindekilerYerImlerinden -> "içindekiler PDF'in yer imlerinden (${sayi(sonuc.icerik.icindekiler.size)})"
                    sonuc.icerik.icindekiler.isNotEmpty() -> "${sayi(sonuc.icerik.icindekiler.size)} başlık"
                    else -> "başlık bulunamadı"
                },
                if (okunan.girdi.etiketler != null) "basılı sayfa numaraları alındı" else null,
            ).joinToString(" · "),
        )
        val dil = BelgeMetni.dil((0 until minOf(n, 200)).joinToString("\n") { k -> girdi.sayfalar[k].joinToString("\n") { it.metin } })
        // Yedek motorla (PdfRenderer) okunan kitap 2.4.0 metniyle aynıdır: sürüm 1 kalır, pdfium dönünce yenilenebilir.
        // OCR yapılamadıysa sürüm 2 (A2) kalır: OCR çalışınca aynı dosya yeniden eklenip yenilenebilir.
        val surum = when {
            okunan.yedekMotor -> 1
            ocrKullanilamadi -> 2
            else -> BelgeMetni.PDF_METIN_SURUMU
        }
        val rapor = kitapYaz(app, sha, ad, "pdf", dil, sonuc.icerik, a, sayfaYariIlerleme = toplam, metinSurumu = surum)
        // Kitap yazıldı (ya da zaten vardı): OCR önbelleği silinir; özgün PDF "Özgün sayfa" görünümü için saklanır.
        // Yazılamadıysa önbellek kalır: aynı dosya yeniden seçilince OCR emeği kaybolmaz.
        val k = rapor.kitaplar.firstOrNull()
        if (k != null && k.durum != KitapSonucu.Durum.HATA) {
            PdfOcr.onbellegiSil(app, sha)
            // Parolalı PDF'in özgün sayfası her açılışta parola isterdi; parola saklanmadığı için özgün dosya da saklanmaz.
            if (parola == null) OzgunPdf.sakla(app, sha, dosya)
        }
        return rapor
    }

    /**
     * 3.0.0 (11.6): bu PDF kütüphanede güncel metinle zaten varsa (ör. yedekten dönen kitap) yeniden okunmaz, OCR
     * yapılmaz: yalnız özgün dosya "Özgün sayfa" görünümü için bağlanır. Kitap yoksa ya da eski sürümle eklenmişse
     * null (normal ekleme ya da yerinde yenileme sürer).
     */
    private fun ozgunuBagla(app: Context, dosya: File, sha: String, a: Adimlar, parola: String?): IceAktarmaRaporu? {
        class Var(val id: String, val baslik: String, val surum: Int)
        val v = KutuphaneDeposu.vt(app).tek(
            "SELECT id, title, text_revision FROM book WHERE source_sha256=? AND source_kind='pdf' LIMIT 1", sha,
        ) { Var(it.metin(0) ?: "", it.metin(1) ?: "", it.int(2)) } ?: return null
        if (v.surum < BelgeMetni.PDF_METIN_SURUMU) return null
        val oncedenVar = OzgunPdf.dosya(app, sha) != null
        if (parola == null) OzgunPdf.sakla(app, sha, dosya)
        val bagli = OzgunPdf.dosya(app, sha) != null
        listOf("metin", "ocr", "arapca", "duzen", "kunye").forEach { a.yaz(it, "Gerekmedi", AdimDurumu.ATLANDI) }
        when {
            oncedenVar -> a.yaz("yaz", "Bu dosya zaten kütüphanede", AdimDurumu.UYARI, "${v.baslik} · kopya oluşturulmadı; özgün dosya zaten bağlı")
            bagli -> a.yaz("yaz", "Özgün dosya bağlandı", AdimDurumu.TAMAM, "${v.baslik} · okuyucuda \"Özgün sayfa\" artık açılır; kitabın metni, notları ve vurguları değişmedi")
            parola != null -> a.yaz("yaz", "Bu dosya zaten kütüphanede", AdimDurumu.UYARI, "${v.baslik} · parolalı PDF'in özgün dosyası saklanmaz")
            else -> a.yaz("yaz", "Bu dosya zaten kütüphanede", AdimDurumu.UYARI, "${v.baslik} · özgün dosya bağlanamadı (telefonda yer az olabilir)")
        }
        a.yaz("dizin", "Arama dizini değişmedi", AdimDurumu.ATLANDI)
        val sonuc = KitapSonucu(v.id, v.baslik, 0, KitapSonucu.Durum.ZATEN_VAR, if (bagli && !oncedenVar) "Özgün dosya bağlandı." else "Bu dosya daha önce eklenmiş; kopya oluşturulmadı.")
        return IceAktarmaRaporu(listOf(sonuc), false, 0, 0)
    }

    // ---------------------------------------------------------------- ortak: künye ve yazma

    private fun kitapYaz(
        app: Context,
        sha: String,
        ad: String,
        kaynakTuru: String,
        dil: String,
        icerik: BelgeIcerigi,
        a: Adimlar,
        sayfaYariIlerleme: Int? = null,
        metinSurumu: Int = 1,
    ): IceAktarmaRaporu {
        val kunye = KunyeTahmini.tahmin(ad, icerik.ilkBaslik, icerik.icindekiler.map { it.baslik })
        val dalAdi = kunye.dal?.let { dalAdi(it) }
        a.yaz(
            "kunye", "Kaynak bilgileri hazır", AdimDurumu.TAMAM,
            listOfNotNull(
                kunye.baslik,
                kunye.muellif,
                when {
                    dalAdi != null -> "$dalAdi (otomatik)"
                    kunye.dalOnerisi != null -> "Dalı belirlenmemiş · öneri: ${dalAdi(kunye.dalOnerisi!!)}"
                    else -> "Dalı belirlenmemiş"
                },
                if (dil == "ar") "Arapça" else null,
            ).joinToString(" · "),
        )
        val toplam = icerik.sayfalar.size
        a.yaz("yaz", "Kütüphaneye yazılıyor", AdimDurumu.SURUYOR, "0/${sayi(toplam)} sayfa", 0f)
        val kitap = BelgeKitabi(
            baslik = kunye.baslik, muellif = kunye.muellif, dil = dil, dal = kunye.dal, dalOtomatik = kunye.dal != null,
            kaynakTuru = kaynakTuru, kaynakAdi = ad, icerik = icerik,
            metinSurumu = metinSurumu,
        )
        val sonuc = BelgeYazici(KutuphaneDeposu.vt(app)).yaz(kitap, sha, { iptalIstendi }) { n ->
            if (sayfaYariIlerleme != null) {
                yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, sayfaYariIlerleme + n * sayfaYariIlerleme / toplam.coerceAtLeast(1), sayfaYariIlerleme * 2))
            } else {
                yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, n, toplam))
            }
            a.yaz("yaz", "Kütüphaneye yazılıyor", AdimDurumu.SURUYOR, "${sayi(n)}/${sayi(toplam)} sayfa", n.toFloat() / toplam.coerceAtLeast(1))
        }
        when (sonuc.durum) {
            KitapSonucu.Durum.ZATEN_VAR -> {
                a.yaz("yaz", "Bu dosya zaten kütüphanede", AdimDurumu.UYARI, "${sonuc.baslik} · ${sonuc.aciklama ?: "kopya oluşturulmadı"}")
                a.yaz("dizin", "Arama dizini değişmedi", AdimDurumu.ATLANDI)
            }
            KitapSonucu.Durum.YENILENDI -> {
                // Aynı PDF eski okuyucuyla eklenmişti: kitap yerinde yenilendi (ad, dal, yer imi, not korunur).
                a.yaz("kunye", "Kaynak bilgileri korundu", AdimDurumu.ATLANDI, "Kitabın adı, müellifi ve dalı değiştirilmedi")
                a.yaz("yaz", "Kitap yenilendi", AdimDurumu.TAMAM, "${sonuc.baslik} · ${sayi(sonuc.sayfaSayisi)} sayfa · yer imleri ve notlar korundu; metni değişen vurgular Defterim'de işaretli")
                a.yaz("dizin", "Arama dizini arka planda yenileniyor", AdimDurumu.TAMAM)
                // "Kitabı aç" kartı: künye kartı kitabın kayıtlı bilgilerini gösterir (tahmin değil).
                ekrana(son = true) { eklenen = EklenenBelge(sonuc.id, sonuc.baslik, null, null, false, null, dil, kaynakTuru) }
            }
            else -> {
                a.yaz("yaz", "Kütüphaneye eklendi", AdimDurumu.TAMAM, "${sayi(sonuc.sayfaSayisi)} sayfa")
                // 3.0.0 (K76): Arapça kitaplar da Araştır'da aranır.
                a.yaz("dizin", "Arama dizini arka planda hazırlanıyor", AdimDurumu.TAMAM, "Bitince kitap Araştır'da aranabilir olur.")
                ekrana(son = true) {
                    eklenen = EklenenBelge(sonuc.id, sonuc.baslik, kunye.muellif, kunye.dal, kunye.dal != null, kunye.dalOnerisi, dil, kaynakTuru)
                }
            }
        }
        return IceAktarmaRaporu(listOf(sonuc), false, 0, 0)
    }

    /** İlim dalı kimliğinden ad: "cat-04-07" → "Fıkıh › İlmihal". */
    private fun dalAdi(id: String): String {
        val ana = tr.mehaz.app.IlimDallari.all.firstOrNull { it.id == id.take(6) } ?: return id
        val alt = ana.children.firstOrNull { it.id == id }
        return if (alt != null) "${ana.title} › ${alt.title}" else ana.title
    }

    fun raporuKapat() {
        if (!calisiyor) {
            aktif = null
            durum = IceAktarmaDurumu.Bos
            adimlar = emptyList()
            eklenen = null
            dosyaAdi = null
        }
    }

    private const val ETIKET = "MehazIceAktarma"
}
