package tr.mehaz.app.kutuphane

import tr.mehaz.app.core.database.kitap.BekleyenKitaplar
import tr.mehaz.app.core.database.kitap.SamileKitabi
import tr.mehaz.app.ag.Ag
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.IsiBekcisi
import tr.mehaz.app.PilIsisi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.sistem.HataKodlari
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
import tr.mehaz.app.core.database.kitap.SamileDosyasi
import tr.mehaz.app.core.database.kitap.SamileListesi
import tr.mehaz.app.core.database.kitap.KunyeTahmini
import tr.mehaz.app.core.database.kitap.KutuphaneOzeti
import tr.mehaz.app.core.database.kitap.kutuphaneOzeti
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicLong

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
    /** Me'haz kütüphanesi olmayan HTML sayfası (4.3.0). */
    HTML("HTML"),
    GORSEL("Fotoğraf"),
    /** Şamile arşivinin kitap dosyası (3.8.0, K95). */
    SAMILE("Şamile"),
}

/**
 * Kitap ekleme işi (Görev 2.2c; 2.4.0 K73 ile TXT, MD ve metinli PDF; 3.0.3 K80 ile sıra). Tek iş parçacığında çalışır;
 * durum Compose'a ana iş parçacığından yazılır. Ekrandan çıkılsa da iş sürer.
 *
 * Seçilen her dosya önce `files/sirada/<no>/` altına kopyalanır (SHA-256 bu sırada hesaplanır); böylece paylaşan
 * uygulamanın izni bitse, uygulama kapansa da iş sürdürülebilir. Kitap yazılınca kopya, orijinal dosya olarak saklanır
 * ([OzgunDosya]). Duraklatılan ya da uygulama kapanınca yarıda kalan iş, açılışta "Sürdür" ile gösterilir.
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
    /** Ekrandaki işin dosya adı. */
    var dosyaAdi: String? by mutableStateOf(null)
        private set

    /** Sırada bekleyen dosya. */
    data class Bekleyen(val no: Long, val ad: String, val samile: Int? = null, val depo: String? = null) {
        /** İneceği yer: deposundaki yolu ya da Şamile numarası; dosyadan eklenende null. */
        val kaynak: Any? get() = depo ?: samile
    }
    var kuyruk: List<Bekleyen> by mutableStateOf(emptyList())
        private set

    /** Aynı seçimde biten dosyaların sonuçları (birden çok dosyada liste olarak gösterilir). */
    data class DosyaSonucu(val ad: String, val aciklama: String, val tamam: Boolean, val kitap: String? = null)
    var sonuclar: List<DosyaSonucu> by mutableStateOf(emptyList())
        private set

    /** Ekrandaki iş bir Şamile kitabıysa numarası. */
    var samileNo: Int? by mutableStateOf(null)
        private set
    /** Ekrandaki iş kendi kitap deposundansa yolu. */
    var depoYolu: String? by mutableStateOf(null)
        private set

    val calisiyor: Boolean
        get() = durum is IceAktarmaDurumu.Kopyalaniyor || durum is IceAktarmaDurumu.Taraniyor || durum is IceAktarmaDurumu.Aktariliyor

    /** Dosyası sırası gelince hazırlanan iş (K97): çok kitap seçilince hepsi birden yer kaplamaz. */
    private sealed interface Kaynak {
        /** Şamile'den inecek ya da saklanan hâlinden açılacak kitap. */
        class Samile(val no: Int) : Kaynak
        /** Kendi kitap deposundan inecek ya da saklanan hâlinden açılacak dosya. */
        class Depo(val yol: String) : Kaynak
        /** Kaldırılmış kitabın saklanan orijinali. */
        class Ozgun(val sha: String) : Kaynak
        /** Seçilen klasördeki dosya (okuma izni kalıcı alınır). */
        class Klasordeki(val uri: Uri) : Kaynak
    }

    /**
     * Tek bir ekleme işi. Duraklat ve İptal ekranı hemen değiştirir ([kes]); işçi arkada kendi işinin bayrağını görüp
     * durur. İptal edilmiş ya da yerine yenisi başlamış işin geç gelen ilerlemesi ekrana yazılmaz (3.0.2, K79).
     */
    private class Is(val klasor: File, val uriler: List<Uri>, @Volatile var ad: String?, val kaynak: Kaynak? = null) {
        val no = SAYAC.incrementAndGet()
        @Volatile var iptal = false
        @Volatile var duraklat = false
        /** PDF parola istedi; dosyanın kopyası parola yazılana dek durur. */
        @Volatile var parolaIstendi = false
        var kopya: Future<*>? = null
        val dosyalar = ArrayList<File>()
        var sha = ""
        var mime: String? = null
        val adimlar = Adimlar(this)
    }

    private val SAYAC = AtomicLong()
    /** Ekranın gösterdiği iş, sırada bekleyenler (yalnız ana iş parçacığı). */
    private var aktif: Is? = null
    private val bekleyenler = ArrayDeque<Is>()
    /** İşçinin şu an yürüttüğü iş. */
    @Volatile private var yurutulen: Is? = null
    private val iptalIstendi: Boolean get() = yurutulen?.iptal == true

    /** Ekleme sürüyor ya da kesilen iş arkada kapanıyor (geri yükleme ve kitap silme bu sırada başlamaz). */
    val mesgul: Boolean get() = calisiyor || yurutulen != null

    private val isci = Executors.newSingleThreadExecutor()
    /** Kopyalama ayrı sırada: süren OCR beklenmeden bütün seçilen dosyalar hemen uygulamaya alınır. */
    private val kopyaci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())

    /** İşçiden ekrana: iş hâlâ ekrandaki işse uygulanır; kesilmiş işten yalnız [son] (gerçek sonuç) alınır. */
    private fun ekrana(son: Boolean = false, i: Is? = yurutulen, islem: () -> Unit) {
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

    /** İşin adım listesi; her değişiklikte kopyası ekrana gönderilir (iş ekrandaysa). */
    private class Adimlar(private val is_: Is) {
        /** Dosya Me'haz kütüphanesi değil, düz HTML sayfası çıktı. */
        @Volatile var html = false
        private val liste = ArrayList<Adim>()
        private var son = false
        @Synchronized fun gonder() { val k = liste.toList(); ekrana(son, is_) { adimlar = k } }
        /** Sürmekte olan adımın anahtarı (hata kaydı için). */
        @Synchronized fun suren(): String? = liste.firstOrNull { it.durum == AdimDurumu.SURUYOR }?.anahtar
        /** İş bitti: liste, bu sırada İptal'e basılmış olsa da gösterilir (sonuç gerçektir). */
        @Synchronized fun bitti() { son = true; gonder() }
        @Synchronized fun ekle(anahtar: String, baslik: String, durum: AdimDurumu = AdimDurumu.BEKLIYOR, ayrinti: String? = null) {
            liste.removeAll { it.anahtar == anahtar }
            liste += Adim(anahtar, baslik, durum, ayrinti)
            gonder()
        }
        @Synchronized fun yaz(anahtar: String, baslik: String, durum: AdimDurumu, ayrinti: String? = null, oran: Float? = null) {
            val i = liste.indexOfFirst { it.anahtar == anahtar }
            val a = Adim(anahtar, baslik, durum, ayrinti, oran)
            if (i < 0) liste += a else liste[i] = a
            gonder()
        }
        /** Sürmekte olan adım hata olur; bekleyenler kaldırılır. */
        @Synchronized fun hata(mesaj: String) {
            son = true
            val i = liste.indexOfFirst { it.durum == AdimDurumu.SURUYOR }
            if (i >= 0) liste[i] = liste[i].copy(durum = AdimDurumu.HATA, ayrinti = mesaj, oran = null)
            else liste += Adim("hata", "Eklenemedi", AdimDurumu.HATA, mesaj)
            liste.removeAll { it.durum == AdimDurumu.BEKLIYOR }
            gonder()
        }
        @Synchronized fun iptal(mesaj: String? = null, duraklatildi: Boolean = false) {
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

    // ---------------------------------------------------------------- sıra

    private fun siraKlasoru(app: Context) = File(app.filesDir, "sirada")

    private fun kuyrukYaz() { kuyruk = bekleyenler.map { Bekleyen(it.no, it.ad ?: "Dosya", (it.kaynak as? Kaynak.Samile)?.no, (it.kaynak as? Kaynak.Depo)?.yol) } }

    /** Süren ya da duraklatılmış indirmenin kaynağı ([Bekleyen.kaynak] gibi). */
    val surenKaynak: Any? get() = (depoYolu ?: samileNo).takeIf { calisiyor || duraklatildi }

    /** Sırada bekleyen ve süren indirmelerin kaynakları. */
    fun siradakiler(): Set<Any> = (kuyruk.map { it.kaynak } + surenKaynak).filterNotNull().toSet()

    /** Yedekteki listede olup telefonda bulunmayan kitapları kaynağından indirir; kitap, bilgisi ve kaldığı yerle geri gelir. */
    fun eksikEkle(context: Context, kitaplar: List<BekleyenKitaplar.Kitap>) {
        val var_ = siradakiler()
        siraya(context, kitaplar.filter { k -> (k.depoYolu ?: k.samile).let { it != null && it !in var_ } }.mapNotNull { k -> (k.depoYolu?.let { Kaynak.Depo(it) } ?: k.samile?.let { Kaynak.Samile(it) })?.to(k.baslik) })
    }

    /** Şamile kitaplarını indirip ekler; saklanan hâli duruyorsa internetsiz geri yükler. Sırada olan yinelenmez. */
    fun samileEkle(context: Context, kitaplar: List<SamileKitabi>) {
        val var_ = siradakiler()
        siraya(context, kitaplar.filter { it.no !in var_ }.map { Kaynak.Samile(it.no) to (it.turkceAd ?: it.ad) })
    }

    /** Kendi kitap deposundaki dosyaları indirip ekler ([samileEkle] gibi). */
    fun depoEkle(context: Context, kitaplar: List<DepoKitabi>) {
        val var_ = siradakiler()
        siraya(context, kitaplar.filter { it.yol !in var_ }.map { Kaynak.Depo(it.yol) to it.ad })
    }

    /** Kaldırılan kitabı saklanan orijinalinden yeniden ekler. */
    fun geriYukle(context: Context, o: OzgunDosya.Oge) =
        siraya(context, listOf((o.samile?.let { Kaynak.Samile(it) } ?: o.depo?.let { Kaynak.Depo(it) } ?: Kaynak.Ozgun(o.sha)) to (o.silinenBaslik ?: o.ad ?: "Kitap")))

    /** Klasördeki dosyalar (ad, adres); kopya sırası gelince alınır. */
    fun klasorEkle(context: Context, dosyalar: List<Pair<String, Uri>>) = siraya(context, dosyalar.map { (ad, u) -> Kaynak.Klasordeki(u) to ad })

    private fun siraya(context: Context, isler: List<Pair<Kaynak, String>>) {
        if (isler.isEmpty()) return
        val app = context.applicationContext
        if (!hazirMi()) return
        for ((k, ad) in isler) {
            val i = Is(yeniKlasor(app), listOfNotNull((k as? Kaynak.Klasordeki)?.uri), ad, k)
            i.kopya = kopyaci.submit {
                if (i.iptal) throw IptalEdildi()
                i.klasor.mkdirs()
                val m = linkedMapOf<String, Any?>("ad" to ad)
                when (k) {
                    is Kaynak.Samile -> m["samile"] = k.no
                    is Kaynak.Depo -> m["depo"] = k.yol
                    is Kaynak.Ozgun -> m["ozgun"] = k.sha
                    is Kaynak.Klasordeki -> m["uri"] = k.uri.toString()
                }
                bilgiYaz(i, m)
            }
            bekleyenler += i
        }
        kuyrukYaz()
        ilerlet(app)
    }

    private fun yeniKlasor(app: Context) = File(siraKlasoru(app), "%013d-%05d".format(Locale.ROOT, System.currentTimeMillis(), SIRA.incrementAndGet()))
    private val SIRA = AtomicLong()

    private fun bilgiYaz(i: Is, m: Map<String, Any?>) {
        val gecici = File(i.klasor, "$BILGI.tmp")
        gecici.writeText(MiniJson.yaz(m))
        if (!gecici.renameTo(File(i.klasor, BILGI))) throw java.io.IOException("Sıra bilgisi yazılamadı")
    }

    /** Yeni iş alınabilir mi; geri yükleme sürüyorsa ekranda söylenir. */
    private fun hazirMi(): Boolean {
        if (calisiyor || bekleyenler.isNotEmpty() || duraklatilan != null) return true
        parolayiBirak()
        sonuclar = emptyList()
        if (!GeriYuklemeIsi.calisiyor) return true
        val m = "Geri yükleme sürüyor."
        aktif = null
        adimlar = listOf(Adim("hata", "Eklenemedi", AdimDurumu.HATA, m))
        eklenen = null
        dosyaAdi = null
        durum = IceAktarmaDurumu.Hata(m)
        return false
    }

    /**
     * Seçilen ya da paylaşılan dosyaları ekler. Her dosya ayrı kitaptır; birden çok fotoğraf birlikte tek kitap olur
     * (her fotoğraf bir sayfa). Ekleme sürüyorsa sıraya girer. Ana iş parçacığında çağrılır.
     */
    fun ekle(context: Context, uriler: List<Uri>) {
        if (uriler.isEmpty()) return
        val app = context.applicationContext
        if (!hazirMi()) return
        val resimler = uriler.filter { u -> runCatching { app.contentResolver.getType(u) }.getOrNull()?.startsWith("image/") == true }
        val gruplar = if (resimler.size > 1) listOf(resimler) + (uriler - resimler.toSet()).map { listOf(it) } else uriler.map { listOf(it) }
        for (g in gruplar) {
            val i = Is(yeniKlasor(app), g, if (g.size > 1) "${g.size} fotoğraf" else null)
            i.kopya = kopyaci.submit { kopyala(app, i) }
            bekleyenler += i
        }
        kuyrukYaz()
        ilerlet(app)
    }

    /** Boştaysa sıradaki işi başlatır. */
    private fun ilerlet(app: Context) {
        if (calisiyor || duraklatilan != null) return
        val i = bekleyenler.removeFirstOrNull() ?: return
        kuyrukYaz()
        basla(app, i, null)
    }

    private fun basla(app: Context, i: Is, parola: String?) {
        aktif = i
        ocrAdimda = false
        duraklatilan = null
        parolaBekleyen = null
        durum = IceAktarmaDurumu.Kopyalaniyor(0, null)
        adimlar = emptyList()
        eklenen = null
        dosyaAdi = i.ad
        samileNo = (i.kaynak as? Kaynak.Samile)?.no
        depoYolu = (i.kaynak as? Kaynak.Depo)?.yol
        duraklamaSebebi = null
        // İndirme ve birden çok dosya uzun sürer: ekran kapansa da sıra ilerlesin.
        if (bekleyenler.isNotEmpty() || i.kaynak != null) IceAktarmaHizmeti.baslat(app)
        isci.execute { yurut(app, i, parola) }
    }

    fun kuyruktanCikar(no: Long) {
        val i = bekleyenler.firstOrNull { it.no == no } ?: return
        bekleyenler.remove(i)
        birak(i)
        kuyrukYaz()
    }

    /** Vazgeçilen işin kopyası, süren kopyalama durunca silinir. */
    private fun birak(i: Is) {
        i.iptal = true
        kopyaci.execute { i.klasor.deleteRecursively() }
    }

    /** İşçi bitirdi: sonuç listesine yazar, sıradakine geçer; sıra bittiyse ve uygulama önde değilse bildirir. */
    private fun bitti(app: Context, i: Is, sonuc: DosyaSonucu?) {
        if (i.parolaIstendi) {
            if (bekleyenler.isEmpty() && aktif === i) {
                parolaBekleyen = i
            } else {
                // Sıra bekletilmez: parolalı dosya sonradan tek başına eklenir.
                birak(i)
            }
        }
        // Parola bekleyen dosya henüz bitmiş sayılmaz.
        val l = if (sonuc != null) sonuclar + sonuc else sonuclar
        if (parolaBekleyen !== i) sonuclar = l
        if (duraklatilan != null || calisiyor) return
        if (bekleyenler.isNotEmpty()) { ilerlet(app); return }
        if (sonuc == null || l.isEmpty() || tr.mehaz.app.MainActivity.onde) return
        val tamam = l.count { it.tamam }
        val (baslik, metin) = when {
            l.size == 1 && tamam == 1 -> "Kitap ekleme bitti" to "${l[0].ad}: ${l[0].aciklama}"
            l.size == 1 -> "Kitap eklenemedi" to "${l[0].ad}: ${l[0].aciklama}"
            tamam == l.size -> "Kitap ekleme bitti" to "${l.size} dosyanın hepsi eklendi"
            else -> "Kitap ekleme bitti" to "$tamam dosya eklendi, ${l.size - tamam} dosya eklenemedi"
        }
        IceAktarmaHizmeti.sonucBildir(app, baslik, metin)
    }

    private const val BILGI = "bilgi.json"

    /** Dosyaları uygulamanın sıra klasörüne alır ([kopyaci]). Bilgi dosyası en son yazılır: yoksa kopya yarımdır. */
    private fun kopyala(app: Context, i: Is) {
        val a = i.adimlar
        val cok = i.uriler.size > 1
        if (i.iptal) throw IptalEdildi()
        i.klasor.mkdirs()
        val ozetler = StringBuilder()
        var ilkAd: String? = null
        var tekSha = ""
        a.ekle("dosya", if (cok) "Fotoğraflar kopyalanıyor" else "Dosya kopyalanıyor", AdimDurumu.SURUYOR)
        for ((k, u) in i.uriler.withIndex()) {
            var ad: String? = null
            var toplam: Long? = null
            app.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    if (!c.isNull(0)) ad = c.getString(0)
                    if (!c.isNull(1)) toplam = c.getLong(1)
                }
            }
            if (k == 0) {
                ilkAd = ad
                i.mime = runCatching { app.contentResolver.getType(u) }.getOrNull()
                if (!cok) {
                    i.ad = ad
                    ekrana(i = i) { dosyaAdi = ad }
                    ana.post { kuyrukYaz() }
                }
            }
            // Kopya (1×) + veritabanında açılmış sayfalar (yaklaşık 3×).
            val bosYer = minOf(app.filesDir.usableSpace, app.getDatabasePath("x").parentFile?.usableSpace ?: Long.MAX_VALUE)
            val t = toplam
            // PDF ve fotoğrafın metni dosyasından çok küçüktür.
            val gerek = t?.let { if (i.mime == "application/pdf" || ad?.endsWith(".pdf", ignoreCase = true) == true || i.mime?.startsWith("image/") == true) it + it / 4 else it * 4 }
            if (t != null && gerek!! > bosYer) throw KitapDosyasiHatasi("Yer yetmiyor: dosya ${boyut(t)}, ${boyut(gerek)} gerekir, boş ${boyut(bosYer)}.")
            val f = File(i.klasor, "%04d.bin".format(Locale.ROOT, k))
            tekSha = app.contentResolver.openInputStream(u)?.use { girdi ->
                IceAktarici.kopyalaVeOzetle(girdi, f, { i.iptal }) { n ->
                    if (!cok) {
                        ekrana(i = i) { if (durum is IceAktarmaDurumu.Kopyalaniyor) durum = IceAktarmaDurumu.Kopyalaniyor(n, t) }
                        a.yaz("dosya", "Dosya kopyalanıyor", AdimDurumu.SURUYOR, ad, t?.takeIf { it > 0 }?.let { n.toFloat() / it })
                    }
                }
            } ?: throw java.io.IOException("Dosya açılamadı")
            i.dosyalar += f
            ozetler.append(tekSha).append('\n')
            if (cok) {
                if (turBul(ilkBaytlar(f), ad, runCatching { app.contentResolver.getType(u) }.getOrNull()) != DosyaTuru.GORSEL) {
                    throw KitapDosyasiHatasi("${k + 1}. dosya fotoğraf değil; fotoğraflar birlikte, öbür dosyalar ayrı eklenir.")
                }
                a.yaz("dosya", "Fotoğraflar kopyalanıyor", AdimDurumu.SURUYOR, "${k + 1}/${i.uriler.size}", (k + 1f) / i.uriler.size)
            }
        }
        // Çok fotoğraflı kitabın özeti: fotoğrafların özetlerinin sırayla özeti (aynı fotoğraflar aynı sırayla → aynı kitap).
        i.sha = if (!cok) tekSha else java.security.MessageDigest.getInstance("SHA-256").digest(ozetler.toString().toByteArray())
            .joinToString("") { "%02x".format(it) }
        if (cok) i.ad = ilkAd?.substringBeforeLast('.')?.let { "$it ve ${i.uriler.size - 1} fotoğraf" } ?: "Fotoğraflar"
        bilgiYaz(i, linkedMapOf("ad" to i.ad, "sha" to i.sha, "mime" to i.mime, "sayi" to i.dosyalar.size))
    }

    /** Sırası gelen işin dosyasını hazırlar ([Kaynak]). */
    private fun hazirla(app: Context, i: Is) {
        val a = i.adimlar
        when (val k = i.kaynak!!) {
            is Kaynak.Klasordeki -> kopyala(app, i)
            is Kaynak.Ozgun -> {
                val o = OzgunDosya.bul(app, k.sha) ?: throw KitapDosyasiHatasi("Orijinal dosya bulunamadı.")
                i.dosyalar += o.dosyalar
                i.sha = k.sha
                i.mime = null
                o.ad?.let { i.ad = it }
            }
            is Kaynak.Samile -> {
                val sakli = OzgunDosya.samile(app, k.no)
                val f = if (sakli != null) saklidan(i, sakli) else {
                    val kitap = SamileKatalogu.liste(app).bul(k.no) ?: throw KitapDosyasiHatasi("Kitap listede yok.")
                    // Kendi deposu bağlıysa önce oradan; olmazsa arşivin açık adresinden.
                    indir(i, listOfNotNull(KitapDeposu.adres(app, kitap)?.let { it to KitapDeposu.anahtar(app).orEmpty() }, SamileListesi.adres(kitap) to ""))
                }
                yerBak(app, f)
            }
            is Kaynak.Depo -> {
                val sakli = OzgunDosya.depo(app, k.yol)
                i.ad = k.yol.substringAfterLast('/')
                if (sakli == null) {
                    val f = indir(i, listOf((KitapDeposu.adres(app, k.yol) ?: throw KitapDosyasiHatasi("Kitap deposu bağlı değil.")) to KitapDeposu.anahtar(app).orEmpty()))
                    if (k.yol.endsWith(".jsonl", ignoreCase = true)) yerBak(app, f)
                } else if (sakli.sikisik) {
                    yerBak(app, saklidan(i, sakli))
                } else {
                    i.dosyalar += sakli.dosyalar
                    i.sha = sakli.sha
                }
            }
        }
    }

    /** Sıkıştırılmış saklanan orijinali açar. */
    private fun saklidan(i: Is, o: OzgunDosya.Oge): File {
        val f = File(i.klasor, "0000.bin")
        i.adimlar.ekle("dosya", "Dosya açılıyor", AdimDurumu.SURUYOR)
        java.util.zip.GZIPInputStream(o.dosyalar.first().inputStream(), 1 shl 16).use { g -> i.sha = IceAktarici.kopyalaVeOzetle(g, f, { i.iptal }) { } }
        i.dosyalar += f
        return f
    }

    /** Sayfa sayfa yazılan metin veritabanında dosyanın birkaç katı yer tutar. */
    private fun yerBak(app: Context, f: File) {
        val bosYer = app.filesDir.usableSpace
        if (f.length() * 3 > bosYer) throw KitapDosyasiHatasi("Yer yetmiyor: ${boyut(f.length() * 3)} gerekir, boş ${boyut(bosYer)}.")
    }

    /** [adresler] (adres, anahtar) sırayla denenir; kopan indirme kaldığı yerden sürer. */
    private fun indir(i: Is, adresler: List<Pair<String, String>>): File {
        val a = i.adimlar
        val f = File(i.klasor, "0000.bin")
        a.ekle("dosya", "İndiriliyor", AdimDurumu.SURUYOR)
        fun birinden(): String? {
            for ((n, adres) in adresler.withIndex()) {
                try {
                    return Ag.indir(adres.first, f, adres.second, { i.iptal }) { inen, t ->
                        val yazi = "İndiriliyor · " + boyut(inen) + (t?.let { " / ${boyut(it)}" } ?: "")
                        ocrOzeti = Triple("${i.ad} · $yazi", if (t != null && t > 0) (inen * 100 / t).toInt() else 0, if (t != null) 100 else 0)
                        ekrana(i = i) { if (durum is IceAktarmaDurumu.Kopyalaniyor) durum = IceAktarmaDurumu.Kopyalaniyor(inen, t) }
                        a.yaz("dosya", yazi, AdimDurumu.SURUYOR, null, t?.takeIf { it > 0 }?.let { inen.toFloat() / it })
                    }
                } catch (e: java.io.IOException) {
                    if (n == adresler.lastIndex) throw e
                    Log.w(ETIKET, "Dosya ilk adresten inmedi", e)
                }
            }
            throw KitapDosyasiHatasi("İndirilemedi.")
        }
        for (deneme in 0..BEKLEMELER.size) {
            try {
                val beklenen = birinden()
                i.sha = ozet(f)
                if (beklenen != null && beklenen != i.sha) { f.delete(); throw Ag.AgSorunu("Dosya bozuk indi.") }
                break
            } catch (e: Ag.AgSorunu) {
                if (deneme == BEKLEMELER.size) throw e
                a.yaz("dosya", "Yeniden deneniyor", AdimDurumu.SURUYOR, e.message)
                val son = android.os.SystemClock.elapsedRealtime() + maxOf(BEKLEMELER[deneme], e.bekle) * 1000L
                while (android.os.SystemClock.elapsedRealtime() < son) { if (i.iptal) throw IptalEdildi(); Thread.sleep(200) }
            } catch (e: Ag.Verilmedi) {
                throw KitapDosyasiHatasi(if (e.durum == 401 || e.durum == 403) "Depo anahtarı geçersiz." else if (e.durum == 404) "Dosya depoda bulunamadı." else e.message!!)
            } catch (e: java.io.IOException) {
                throw KitapDosyasiHatasi(e.message ?: "İndirilemedi.")
            }
        }
        ocrOzeti = null
        i.dosyalar += f
        return f
    }

    private fun ozet(f: File): String {
        val m = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { g -> val b = ByteArray(1 shl 16); while (true) { val n = g.read(b); if (n < 0) break; m.update(b, 0, n) } }
        return m.digest().joinToString("") { "%02x".format(it) }
    }

    /** Kopan indirme bu aralıklarla (sn) yeniden denenir; sonra iş duraklar, sıra bozulmaz. */
    private val BEKLEMELER = intArrayOf(5, 20)

    /** Diskte hazır duran iş (duraklatılmış, yarıda kalmış, parola bekleyen); kopya eksikse null. */
    private fun diskten(klasor: File): Is? = runCatching {
        val m = MiniJson.oku(File(klasor, BILGI).readText()) as Map<*, *>
        val kaynak = (m["samile"] as? Number)?.let { Kaynak.Samile(it.toInt()) } ?: (m["depo"] as? String)?.let { Kaynak.Depo(it) } ?: (m["ozgun"] as? String)?.let { Kaynak.Ozgun(it) } ?: (m["uri"] as? String)?.let { Kaynak.Klasordeki(Uri.parse(it)) }
        if (kaynak != null) return@runCatching Is(klasor, listOfNotNull((kaynak as? Kaynak.Klasordeki)?.uri), m["ad"] as? String, kaynak)
        val i = Is(klasor, emptyList(), m["ad"] as? String)
        i.sha = m["sha"] as String
        i.mime = m["mime"] as? String
        for (k in 0 until (m["sayi"] as Number).toInt()) i.dosyalar += File(klasor, "%04d.bin".format(Locale.ROOT, k)).also { check(it.isFile) }
        i
    }.getOrNull()

    private var acilisBakildi = false

    /** Uygulama açılınca bir kez: yarıda kalan iş "Duraklatıldı" olarak döner, bekleyenler sırada durur. */
    fun acilista(context: Context) {
        if (acilisBakildi) return
        acilisBakildi = true
        val klasorler = siraKlasoru(context.applicationContext).listFiles().orEmpty().filter { it.isDirectory }.sortedBy { it.name }
        val isler = klasorler.mapNotNull { k -> diskten(k) ?: run { kopyaci.execute { k.deleteRecursively() }; null } }
        val ilk = isler.firstOrNull() ?: return
        aktif = ilk
        duraklatilan = ilk
        dosyaAdi = ilk.ad
        samileNo = (ilk.kaynak as? Kaynak.Samile)?.no
        depoYolu = (ilk.kaynak as? Kaynak.Depo)?.yol
        durum = IceAktarmaDurumu.IptalEdildiDurum
        adimlar = listOf(
            Adim("dosya", "Dosya hazır", AdimDurumu.TAMAM, ilk.ad),
            Adim("ocr", "Yarıda kaldı", AdimDurumu.UYARI, "Uygulama kapanınca durdu."),
        )
        bekleyenler += isler.drop(1)
        kuyrukYaz()
    }

    // ---------------------------------------------------------------- durdurma

    fun iptal() = kes(duraklat = false)

    /** Duraklat ve İptal: ekran aynı anda değişir, süren okuma kesilir; işçinin kapanması beklenmez. İptal sırayı da boşaltır. */
    private fun kes(duraklat: Boolean) {
        val i = aktif ?: return
        if (i.iptal || !calisiyor) return
        i.duraklat = duraklat && ocrAdimda
        i.iptal = true
        val d = i.duraklat
        adimlar = adimlar.filter { it.durum != AdimDurumu.BEKLIYOR }.map {
            if (it.durum != AdimDurumu.SURUYOR) it
            else it.copy(durum = if (d) AdimDurumu.UYARI else AdimDurumu.HATA, ayrinti = if (d) duraklatmaYazisi() else "İptal edildi.", oran = null)
        }
        if (d) duraklatilan = i else {
            bekleyenler.forEach { birak(it) }
            bekleyenler.clear()
            kuyrukYaz()
        }
        ocrAdimda = false
        durum = IceAktarmaDurumu.IptalEdildiDurum
        PdfOcr.durdur()
    }

    /** Duraklatılmış eklemeden vazgeçer; sırada dosya varsa ona geçer. OCR ile okunan sayfalar bir süre daha saklanır. */
    fun duraklatilaniBirak(context: Context) {
        val i = duraklatilan ?: return
        duraklatilan = null
        aktif = null
        durum = IceAktarmaDurumu.Bos
        adimlar = emptyList()
        dosyaAdi = null
        // İşçi bu işi henüz kapatıyor olabilir: silme onun arkasına girer.
        isci.execute { i.klasor.deleteRecursively() }
        ilerlet(context.applicationContext)
    }

    private const val DURAKLATILDI = "Okunan sayfalar saklandı."

    private fun duraklatmaYazisi() = if (ocrOnbellekli) DURAKLATILDI else "Sürdürünce fotoğraflar baştan okunur."

    /** OCR sürüyor: "Duraklat" gösterilir (okunan sayfalar saklanır, [surdur] kaldığı yerden devam eder). */
    val ocrSuruyor: Boolean get() = calisiyor && ocrAdimda
    private var ocrAdimda by mutableStateOf(false)
    private var duraklatilan: Is? by mutableStateOf(null)
    /** İş duraklatıldı (ya da uygulama kapanınca yarıda kaldı); "Sürdür" gösterilir. */
    val duraklatildi: Boolean get() = duraklatilan != null
    fun duraklat() = kes(duraklat = true)
    /** Kendiliğinden durdu (bağlantı yok gibi); Kütüphane satırında "Duraklatıldı" yerine görünür. */
    var duraklamaSebebi: String? by mutableStateOf(null)
        private set

    /** Duraklatılan eklemeyi sürdürür (OCR önbelleği okunmuş sayfaları atlar). */
    fun surdur(context: Context) {
        val i = duraklatilan ?: return
        duraklatilan = null
        val yeni = diskten(i.klasor)
        if (yeni == null) {
            val m = "Yarım dosya bulunamadı; yeniden seç."
            aktif = null
            adimlar = listOf(Adim("hata", "Eklenemedi", AdimDurumu.HATA, m))
            durum = IceAktarmaDurumu.Hata(m)
            return
        }
        basla(context.applicationContext, yeni, null)
    }

    /** Kitap Ekle ekranından çıkınca (Görev 4.2c): başarılı sonuçlar kaybolur, eklenemeyenler kalır. */
    fun basarililariKaldir() {
        if (!calisiyor && bekleyenler.isEmpty()) sonuclar = sonuclar.filter { !it.tamam }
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

    /** Kütüphane'deki hata satırı kapatıldı: sonuç ve parola bekleyen kopya bırakılır (3.3.1, K86). */
    fun sonucuKapat() {
        if (calisiyor || duraklatilan != null) return
        parolayiBirak()
        sonuclar = emptyList()
        aktif = null
        durum = IceAktarmaDurumu.Bos
        adimlar = emptyList()
        eklenen = null
        dosyaAdi = null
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

    private fun ilkBaytlar(f: File): ByteArray {
        val ilk = ByteArray(64)
        return ilk.copyOf(f.inputStream().use { it.read(ilk) }.coerceAtLeast(0))
    }

    /** Parolalı PDF: parola sorulan iş (Görev 11.5). Parola hiçbir yere yazılmaz, yalnız o eklemede kullanılır. */
    private var parolaBekleyen: Is? by mutableStateOf(null)
    val parolaGerekli: Boolean get() = parolaBekleyen != null

    /** Parola sorulan PDF'i verilen parolayla yeniden ekler. */
    fun parolayla(context: Context, parola: String) {
        val i = parolaBekleyen ?: return
        if (calisiyor) return
        val yeni = diskten(i.klasor) ?: return
        basla(context.applicationContext, yeni, parola)
    }

    private fun parolayiBirak() {
        parolaBekleyen?.let { birak(it) }
        parolaBekleyen = null
    }

    // ---------------------------------------------------------------- yürütme

    private fun yurut(app: Context, is_: Is, parola: String?) {
        yurutulen = is_
        val a = is_.adimlar
        a.gonder()
        var tur: DosyaTuru? = null
        var kalsin = false
        var sonuc: DosyaSonucu? = null
        fun hata(e: Throwable, m: String, kaydet: Boolean = true) {
            if (kaydet) {
                Log.e(ETIKET, "İçe aktarma hatası", e)
                Sistem.olay(
                    app, "ICE_AKTARMA_HATASI",
                    buildMap {
                        put("adim", HataKodlari.adimNo(a.suren()))
                        put("tur", HataKodlari.turNo(tur?.name))
                        put("bos_mb", app.filesDir.usableSpace / (1024 * 1024))
                        if (e is OutOfMemoryError) put("bellek_yetersiz", 1L)
                    },
                    e,
                )
            }
            a.hata(m)
            yaz(IceAktarmaDurumu.Hata(m))
            sonuc = DosyaSonucu(is_.ad ?: "Dosya", m, false)
        }
        var pil: PilOlcumu? = null
        try {
            try {
                is_.kopya?.get()
            } catch (e: ExecutionException) {
                throw e.cause ?: e
            }
            if (is_.iptal) throw IptalEdildi()
            if (is_.kaynak != null) hazirla(app, is_)
            if (is_.iptal) throw IptalEdildi()
            val dosya = is_.dosyalar.first()
            val sha = is_.sha
            val ad = is_.ad
            val cok = is_.dosyalar.size > 1
            a.yaz(
                "dosya", if (cok) "Fotoğraflar kopyalandı" else "Dosya kopyalandı", AdimDurumu.TAMAM,
                if (cok) "${sayi(is_.dosyalar.size)} fotoğraf" else listOfNotNull(ad, boyut(dosya.length())).joinToString(" · "),
            )
            val t = if (cok) DosyaTuru.GORSEL else turBul(ilkBaytlar(dosya), ad, is_.mime)
                ?: throw KitapDosyasiHatasi("Bu tür eklenemiyor. Olanlar: PDF, EPUB, DOCX, TXT, MD, OpenITI, Şamile, fotoğraf, Me'haz HTML.")
            tur = t
            yaz(IceAktarmaDurumu.Taraniyor)
            pil = PilOlcumu(app)
            val rapor = when (t) {
                DosyaTuru.MEHAZ -> mehaz(app, dosya, sha, ad ?: "Adsız.html", a)
                DosyaTuru.TXT, DosyaTuru.MD -> metin(app, dosya, sha, ad ?: "Adsız.txt", t, a)
                DosyaTuru.PDF -> pdf(app, dosya, sha, ad ?: "Adsız.pdf", a, parola)
                DosyaTuru.EPUB, DosyaTuru.DOCX, DosyaTuru.OPENITI, DosyaTuru.HTML -> bicim(app, dosya, sha, ad ?: "Adsız", t, a)
                DosyaTuru.SAMILE -> samile(app, is_, a)
                DosyaTuru.GORSEL -> gorsel(app, is_.dosyalar, sha, ad ?: "Fotoğraf", a)
            }
            // Şamile dosyası [samile] içinde sıkıştırılıp saklanır; Me'haz kütüphanesinin kitapları tek dosyanın parçası değildir.
            if (t != DosyaTuru.SAMILE && (t != DosyaTuru.MEHAZ || a.html)) rapor.kitaplar.firstOrNull()?.let { ozgunuSakla(app, is_, t, it, a) }
            if (rapor.eklenenKitap > 0) Sistem.olay(app, "KITAP_EKLENDI", mapOf("kitap" to rapor.eklenenKitap.toLong(), "sayfa" to rapor.eklenenSayfa.toLong()))
            if (rapor.kitaplar.any { it.durum == KitapSonucu.Durum.HATA }) Sistem.olay(app, "ICE_AKTARMA_HATASI", mapOf("adim" to HataKodlari.adimNo("yaz"), "tur" to HataKodlari.turNo(t.name)))
            a.bitti()
            yaz(IceAktarmaDurumu.Bitti(rapor))
            sonuc = ozetle(is_, rapor)
        } catch (e: IptalEdildi) {
            kalsin = is_.duraklat
            kesildi(a)
        } catch (e: SifreliPdf) {
            kalsin = true
            is_.parolaIstendi = true
            hata(
                e,
                if (parola == null) "PDF parolalı." else "Parola tutmadı.",
                kaydet = false,
            )
        } catch (e: Ag.AgSorunu) {
            // Sıradaki kitaplar da inemez: iş ve sıra durur, "Sürdür" ile kaldığı yerden gider.
            kalsin = !is_.iptal
            val m = e.message ?: "Bağlantı koptu."
            a.iptal(m, duraklatildi = true)
            ana.post {
                if (aktif === is_ && !is_.iptal) {
                    duraklatilan = is_
                    duraklamaSebebi = m
                    durum = IceAktarmaDurumu.IptalEdildiDurum
                }
            }
        } catch (e: KitapDosyasiHatasi) {
            hata(e, e.message ?: "Dosya okunamadı.")
        } catch (e: Throwable) {
            when {
                // Okuma motoru ortasında kesilince kendi hatasıyla döner; bu bir sorun değil, istenen durdurmadır.
                is_.iptal -> { kalsin = is_.duraklat; kesildi(a) }
                e is OutOfMemoryError -> hata(e, "Bellek yetmedi; kitap eklenmedi.")
                else -> hata(e, "Beklenmeyen sorun; kitap eklenmedi.")
            }
        } finally {
            pil?.yaz()
            sogutuluyor = false
            ocrOzeti = null
            ekrana(son = true) { ocrAdimda = false }
            if (!kalsin) is_.klasor.deleteRecursively()
            yurutulen = null
            val o = runCatching { KutuphaneDeposu.vt(app).kutuphaneOzeti() }.getOrNull()
            val s = sonuc
            ana.post {
                ozet = o
                bitti(app, is_, s)
            }
            // Yeni kitaplar raflarda görünsün (Görev 2.3).
            Kitaplar.yenile(app)
            // Yeni kitaplar arama dizinine eklenir (Görev 3.1).
            tr.mehaz.app.dizin.Dizinler.degisti(app)
        }
    }

    private fun ozetle(i: Is, r: IceAktarmaRaporu): DosyaSonucu {
        val k = r.kitaplar.singleOrNull()
        val ad = k?.baslik ?: i.ad ?: "Dosya"
        return when {
            r.kitaplar.size > 1 && r.kitaplar.all { it.durum == KitapSonucu.Durum.ZATEN_VAR } -> DosyaSonucu(i.ad ?: ad, "Zaten kütüphanede", true, r.kitaplar[0].id)
            r.kitaplar.size > 1 -> DosyaSonucu(ad, "${sayi(r.eklenenKitap)} kitap eklendi", r.kitaplar.none { it.durum == KitapSonucu.Durum.HATA })
            k == null -> DosyaSonucu(ad, "Yeni kitap eklenmedi", !r.iptalEdildi)
            else -> when (k.durum) {
                KitapSonucu.Durum.EKLENDI -> DosyaSonucu(ad, "${sayi(k.sayfaSayisi)} sayfa eklendi", true, k.id)
                KitapSonucu.Durum.YENILENDI -> DosyaSonucu(ad, "Yenilendi", true, k.id)
                KitapSonucu.Durum.ZATEN_VAR -> DosyaSonucu(ad, "Zaten kütüphanede", true, k.id)
                else -> DosyaSonucu(ad, k.aciklama ?: "Eklenemedi", false)
            }
        }
    }

    /** Kitap kütüphanede: seçilen dosya orijinal olarak saklanır (bütün türler; parolalı PDF parolalı hâliyle). */
    private fun ozgunuSakla(app: Context, i: Is, tur: DosyaTuru, k: KitapSonucu, a: Adimlar) {
        if (k.durum != KitapSonucu.Durum.EKLENDI && k.durum != KitapSonucu.Durum.YENILENDI && k.durum != KitapSonucu.Durum.ZATEN_VAR) return
        a.yaz("ozgun", "Orijinal dosya saklanıyor", AdimDurumu.SURUYOR)
        when (OzgunDosya.sakla(app, i.sha, i.dosyalar, tur, i.ad, (i.kaynak as? Kaynak.Depo)?.yol)) {
            OzgunDosya.Sonuc.SAKLANDI -> a.yaz(
                "ozgun", if (k.durum == KitapSonucu.Durum.ZATEN_VAR) "Orijinal dosya bağlandı" else "Orijinal dosya saklandı", AdimDurumu.TAMAM,
            )
            OzgunDosya.Sonuc.ZATEN -> a.yaz("ozgun", "Orijinal dosya zaten saklı", AdimDurumu.ATLANDI)
            OzgunDosya.Sonuc.OLMADI -> {
                Sistem.olay(app, "OZGUN_SAKLANAMADI", mapOf("tur" to HataKodlari.turNo(tur.name), "bos_mb" to app.filesDir.usableSpace / (1024 * 1024)))
                a.yaz("ozgun", "Orijinal dosya saklanamadı", AdimDurumu.UYARI, "Yer yetmedi; kitap yine eklendi.")
            }
        }
    }

    /** İşçi durdu: son iletiyi yazar (ekran zaten [kes] ile değişmiştir). */
    private fun kesildi(a: Adimlar) {
        val ocrVardi = ocrOzeti != null
        if (yurutulen?.duraklat == true) a.iptal(duraklatmaYazisi(), duraklatildi = true)
        else a.iptal(if (ocrVardi && ocrOnbellekli) "Kitap eklenmedi; okunan sayfalar saklandı." else null)
        yaz(IceAktarmaDurumu.IptalEdildiDurum)
    }

    /** Süren OCR'ın sayfaları önbelleğe yazılıyor (PDF); fotoğrafta yazılmaz. */
    @Volatile private var ocrOnbellekli = false

    // ---------------------------------------------------------------- Kütüphane.html

    private fun mehaz(app: Context, dosya: File, sha: String, ad: String, a: Adimlar): IceAktarmaRaporu {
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
            // Me'haz kütüphanesi değilse düz HTML belgesidir (4.3.0); başka bozukluklarda ileti olduğu gibi.
            if (e.message?.startsWith("Bu dosya bir Me'haz kütüphanesi değil") != true) throw e
            a.html = true
            return bicim(app, dosya, sha, ad, DosyaTuru.HTML, a)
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
        if (dosya.length() > EN_BUYUK_METIN) throw KitapDosyasiHatasi("Metin dosyası çok büyük (en çok 20 MB).")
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
        val dil = BelgeMetni.dilBul(cozulmus.metin)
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
            DosyaTuru.HTML -> {
                if (dosya.length() > EN_BUYUK_METIN) throw KitapDosyasiHatasi("Metin dosyası çok büyük (en çok 20 MB).")
                Bicimler.htmlBelgesiMd(BelgeMetni.coz(dosya.readBytes()).metin)
            }
            else -> {
                if (dosya.length() > EN_BUYUK_METIN) throw KitapDosyasiHatasi("Metin dosyası çok büyük (en çok 20 MB).")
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
        return kitapYaz(app, sha, ad, "md", BelgeMetni.dilBul(md), icerik, a, metinSurumu = if (tur == DosyaTuru.EPUB) Bicimler.EPUB_METIN_SURUMU else 1)
    }

    // ---------------------------------------------------------------- Şamile (3.8.0, K95)

    /** Şamile dosyası: ad, müellif, dal ve baskı uygulamadaki listeden gelir; her cilt ayrı kitaptır. */
    private fun samile(app: Context, i: Is, a: Adimlar): IceAktarmaRaporu {
        val turAdi = if (i.kaynak is Kaynak.Depo) "Kitap" else DosyaTuru.SAMILE.ad
        a.ekle("tur", "Tür: $turAdi", AdimDurumu.SURUYOR)
        a.ekle("yaz", "Kütüphaneye yazılacak")
        a.ekle("dizin", "Arama dizinine eklenecek")
        val d = SamileDosyasi.tara(i.dosyalar.first()) { i.iptal }
        val depo = (i.kaynak as? Kaynak.Depo)?.let { DepoKitabi(it.yol, 0) }
        val k = if (depo == null) SamileKatalogu.liste(app).bul(d.kitapNo) else null
        val baslik = depo?.ad ?: k?.turkceAd ?: k?.ad ?: "Şamile ${d.kitapNo}"
        i.ad = baslik
        ekrana(i = i) { dosyaAdi = baslik }
        val toplam = d.ciltler.sumOf { it.sayfaSayisi }
        a.yaz("tur", "Tür: $turAdi", AdimDurumu.TAMAM, (if (d.ciltler.size > 1) "${sayi(d.ciltler.size)} cilt · " else "") + "${sayi(toplam)} sayfa")
        val sonuclar = ArrayList<KitapSonucu>()
        var biten = 0
        for ((n, c) in d.ciltler.withIndex()) {
            val icerik = d.icerik(c) { i.iptal }
            // Tek ciltte dosyanın özeti, çok ciltte cilt başına ayrı özet: aynı dosya yeniden eklenince kopya oluşmaz.
            val sha = if (d.ciltler.size == 1) i.sha else java.security.MessageDigest.getInstance("SHA-256").digest("${i.sha}/$n".toByteArray()).joinToString("") { "%02x".format(it) }
            val dal = depo?.dal ?: k?.let { SamileListesi.DALLAR[it.dal]?.dal }
            val dil = BelgeMetni.dilBul(icerik.sayfalar.asSequence().take(40).flatMap { it.bloklar }.joinToString(" ") { it[1] })
            val kitap = BelgeKitabi(
                baslik = baslik, muellif = depo?.muellif ?: k?.muellif, dil = dil.yazi, kurtce = dil.kurtce || depo?.dil == "ku", depoYolu = depo?.yol,
                dal = dal, dalOtomatik = false, kaynakTuru = "md", kaynakAdi = depo?.yol?.substringAfterLast('/') ?: SamileListesi.kaynakAdi(d.kitapNo), icerik = icerik,
                arapcaBaslik = k?.ad?.takeIf { it != baslik }, cilt = c.ad, baski = k?.baski, birim = if (c.sirali) "sıra" else null,
            )
            val once = biten
            sonuclar += BelgeYazici(KutuphaneDeposu.vt(app)).yaz(kitap, sha, { i.iptal }) { s ->
                yaz(IceAktarmaDurumu.Aktariliyor(n + 1, d.ciltler.size, baslik, once + s, toplam))
                a.yaz("yaz", "Kütüphaneye yazılıyor", AdimDurumu.SURUYOR, "${sayi(once + s)}/${sayi(toplam)} sayfa", (once + s).toFloat() / toplam.coerceAtLeast(1))
            }
            biten += c.sayfaSayisi
        }
        a.yaz("ozgun", "Orijinal dosya saklanıyor", AdimDurumu.SURUYOR)
        if (OzgunDosya.sikistirSakla(app, i.sha, i.dosyalar.first(), baslik, samile = d.kitapNo.takeIf { depo == null }, depo = depo?.yol) == OzgunDosya.Sonuc.OLMADI) a.yaz("ozgun", "Orijinal dosya saklanamadı", AdimDurumu.UYARI)
        else a.yaz("ozgun", "Orijinal dosya saklandı", AdimDurumu.TAMAM)
        if (sonuclar.all { it.durum == KitapSonucu.Durum.ZATEN_VAR }) {
            a.yaz("yaz", "Bu kitap zaten kütüphanede", AdimDurumu.UYARI)
            a.yaz("dizin", "Arama dizini değişmedi", AdimDurumu.ATLANDI)
        } else {
            a.yaz("yaz", "Kütüphaneye eklendi", AdimDurumu.TAMAM, "${sayi(toplam)} sayfa")
            a.yaz("dizin", "Arama dizini arka planda hazırlanıyor", AdimDurumu.TAMAM, "Bitince kitap Araştır'da aranabilir olur.")
        }
        return IceAktarmaRaporu(sonuclar, false, 0, 0)
    }

    // ---------------------------------------------------------------- Fotoğraf (Görev 11.5)

    /** Fotoğrafları OCR ile okuyup kitap yazar (her fotoğraf bir sayfa; metin "OCR – kontrol edilmedi"). */
    /** Isındığı için ara verdi (3.5.0, K92): [IceAktarmaHizmeti] bu sırada işlemciyi uyanık tutmaz. */
    @Volatile var sogutuluyor = false
        private set

    /** Isınınca satır ve bildirim "Soğuyor · 41°" der (3.3.2, K87); [yazi] null: iş sürüyor. */
    private fun soguyor(baslik: String, yazi: String?, a: Adimlar, once: Triple<String, Int, Int>?) {
        sogutuluyor = yazi != null
        ocrOzeti = if (yazi == null) once else Triple(yazi, once?.second ?: 0, once?.third ?: 0)
        val oran = once?.takeIf { it.third > 0 }?.let { it.second.toFloat() / it.third }
        a.yaz("ocr", baslik, AdimDurumu.SURUYOR, yazi ?: once?.takeIf { it.third > 0 }?.let { "${sayi(it.second)}/${sayi(it.third)}" }, oran)
    }

    private fun gorsel(app: Context, dosyalar: List<File>, sha: String, ad: String, a: Adimlar): IceAktarmaRaporu {
        ocrOnbellekli = false
        a.yaz("tur", "Tür: Fotoğraf · ${sayi(dosyalar.size)} sayfa", AdimDurumu.TAMAM)
        zatenGuncel(app, sha, a)?.let { return it }
        a.ekle("ocr", "OCR ile okunacak", AdimDurumu.SURUYOR, "Motor açılıyor")
        a.ekle("duzen", "Paragraflar ve başlıklar düzenlenecek")
        a.ekle("kunye", "Kaynak bilgileri hazırlanacak")
        a.ekle("yaz", "Kütüphaneye yazılacak")
        a.ekle("dizin", "Arama dizinine eklenecek")
        IceAktarmaHizmeti.baslat(app)
        val motor = OcrOkuyucu.ac(app, OcrDuzeni.TURKCE_ARAPCA)
            ?: run {
                Sistem.olay(app, "OCR_HATASI", mapOf("motor" to 1L))
                throw KitapDosyasiHatasi("OCR motoru açılamadı; fotoğraflar okunamadı.")
            }
        val sayfalar = ArrayList<List<BelgeMetni.PdfSatiri>>()
        val guvenler = ArrayList<Int?>()
        val bas = android.os.SystemClock.elapsedRealtime()
        val bekci = IsiBekcisi({ PilIsisi.oku(app) })
        var sonIs = 0L
        PdfOcr.calisan(motor)
        try {
            val m = motor
            for ((i, f) in dosyalar.withIndex()) {
                if (iptalIstendi) throw IptalEdildi()
                ocrOzeti = Triple("OCR · ${sayi(i)}/${sayi(dosyalar.size)}", i, dosyalar.size)
                a.yaz("ocr", "OCR ile okunuyor", AdimDurumu.SURUYOR, "${sayi(i)}/${sayi(dosyalar.size)} fotoğraf", i.toFloat() / dosyalar.size)
                yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, i, dosyalar.size * 2))
                val ozet = ocrOzeti
                bekci.nefes(sonIs, { iptalIstendi }) { y -> soguyor("OCR ile okunuyor", y, a, ozet) }
                if (iptalIstendi) throw IptalEdildi()
                val isBasi = android.os.SystemClock.elapsedRealtime()
                val g = try {
                    Gorsel.gri(f)
                } catch (e: Exception) {
                    throw KitapDosyasiHatasi("${i + 1}. fotoğraf açılamadı (bozuk ya da desteklenmeyen biçim).")
                }
                val d = OcrDuzeni.duzenle(m.oku(g))
                sayfalar += d.satirlar.map { BelgeMetni.PdfSatiri(it.metin, it.baslik, it.paragrafBasi) }
                guvenler += d.guven
                sonIs = android.os.SystemClock.elapsedRealtime() - isBasi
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
        val dil = BelgeMetni.dilBul(sayfalar.joinToString("\n") { s -> s.joinToString("\n") { it.metin } })
        // Kaynak türü "pdf": OCR'lı sayfa düzeni taranmış PDF'inkiyle aynıdır (şemadaki izinli türler: txt, md, pdf).
        return kitapYaz(app, sha, ad, "pdf", dil, sonuc.icerik, a, sayfaYariIlerleme = dosyalar.size, metinSurumu = BelgeMetni.PDF_METIN_SURUMU)
    }

    // ---------------------------------------------------------------- PDF

    private fun pdf(app: Context, dosya: File, sha: String, ad: String, a: Adimlar, parola: String? = null): IceAktarmaRaporu {
        val toplam = PdfMetni.sayfaSayisi(dosya, parola)
        if (toplam <= 0) throw KitapDosyasiHatasi("PDF'te sayfa yok.")
        a.yaz("tur", "Tür: PDF · ${sayi(toplam)} sayfa", AdimDurumu.TAMAM)
        ocrOnbellekli = true
        zatenGuncel(app, sha, a)?.let { return it }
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
                val bekci = IsiBekcisi({ PilIsisi.oku(app) })
                var sonOzet = ocrOzeti
                val sonuc = PdfOcr.calistir(app, dosya, sha, okunan, isler, { iptalIstendi }, parola, isiBekle = { is_ ->
                    bekci.nefes(is_, { iptalIstendi }) { y -> soguyor("OCR · $ne", y, a, sonOzet) }
                }) { yapilan, toplamIs, kalan ->
                    val sure = kalan?.let { " · yaklaşık ${sureYaz(it)} kaldı" }.orEmpty()
                    ocrOzeti = Triple("OCR · ${sayi(yapilan)}/${sayi(toplamIs)}$sure", yapilan, toplamIs)
                    sonOzet = ocrOzeti
                    yaz(IceAktarmaDurumu.Aktariliyor(1, 1, ad, yapilan, toplamIs))
                    a.yaz("ocr", "OCR · $ne", AdimDurumu.SURUYOR, "${sayi(yapilan)}/${sayi(toplamIs)}$sure", yapilan.toFloat() / toplamIs.coerceAtLeast(1))
                }
                if (sonuc == null) {
                    ocrKullanilamadi = true
                    Sistem.olay(app, "OCR_HATASI", mapOf("motor" to 1L))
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
        val dil = BelgeMetni.dilBul((0 until minOf(n, 200)).joinToString("\n") { k -> girdi.sayfalar[k].joinToString("\n") { it.metin } })
        // Yedek motorla (PdfRenderer) okunan kitap 2.4.0 metniyle aynıdır: sürüm 1 kalır, pdfium dönünce yenilenebilir.
        // OCR yapılamadıysa sürüm 2 (A2) kalır: OCR çalışınca aynı dosya yeniden eklenip yenilenebilir.
        val surum = when {
            okunan.yedekMotor -> 1
            ocrKullanilamadi -> 2
            else -> BelgeMetni.PDF_METIN_SURUMU
        }
        val rapor = kitapYaz(app, sha, ad, "pdf", dil, sonuc.icerik, a, sayfaYariIlerleme = toplam, metinSurumu = surum)
        // Kitap yazıldı (ya da zaten vardı): OCR önbelleği silinir. Yazılamadıysa kalır: aynı dosya yeniden seçilince OCR emeği kaybolmaz.
        val k = rapor.kitaplar.firstOrNull()
        if (k != null && k.durum != KitapSonucu.Durum.HATA) PdfOcr.onbellegiSil(app, sha)
        return rapor
    }

    /**
     * 3.0.0 (11.6): bu PDF ya da fotoğraflar kütüphanede güncel metinle zaten varsa (ör. yedekten dönen kitap) yeniden
     * okunmaz, OCR yapılmaz; yalnız orijinal dosya bağlanır ([ozgunuSakla]). Kitap yoksa ya da eski sürümle eklenmişse
     * null (normal ekleme ya da yerinde yenileme sürer).
     */
    private fun zatenGuncel(app: Context, sha: String, a: Adimlar): IceAktarmaRaporu? {
        class Var(val id: String, val baslik: String, val surum: Int)
        val v = KutuphaneDeposu.vt(app).tek(
            "SELECT id, title, text_revision FROM book WHERE source_sha256=? AND source_kind='pdf' LIMIT 1", sha,
        ) { Var(it.metin(0) ?: "", it.metin(1) ?: "", it.int(2)) } ?: return null
        if (v.surum < BelgeMetni.PDF_METIN_SURUMU) return null
        a.yaz("yaz", "Bu dosya zaten kütüphanede", AdimDurumu.UYARI, "${v.baslik} · yeniden okunmadı, kopya oluşturulmadı")
        a.yaz("dizin", "Arama dizini değişmedi", AdimDurumu.ATLANDI)
        return IceAktarmaRaporu(listOf(KitapSonucu(v.id, v.baslik, 0, KitapSonucu.Durum.ZATEN_VAR, "Bu dosya daha önce eklenmiş; kopya oluşturulmadı.")), false, 0, 0)
    }

    // ---------------------------------------------------------------- ortak: künye ve yazma

    private fun kitapYaz(
        app: Context,
        sha: String,
        ad: String,
        kaynakTuru: String,
        dil: BelgeMetni.Dil,
        icerik: BelgeIcerigi,
        a: Adimlar,
        sayfaYariIlerleme: Int? = null,
        metinSurumu: Int = 1,
    ): IceAktarmaRaporu {
        // Kendi deposundaki kitabın adını, müellifini ve dalını dosyanın yeri söyler; yalnız bilinmeyen dal tahmin edilir.
        val depo = (yurutulen?.kaynak as? Kaynak.Depo)?.let { DepoKitabi(it.yol, 0) }
        val kunye = KunyeTahmini.tahmin(ad, icerik.ilkBaslik, icerik.icindekiler.map { it.baslik }).let { t ->
            if (depo == null) t else t.copy(baslik = depo.ad, muellif = depo.muellif, dal = depo.dal ?: t.dal, dalOnerisi = if (depo.dal != null) null else t.dalOnerisi)
        }
        val dalOtomatik = kunye.dal != null && depo?.dal == null
        val dalAdi = kunye.dal?.let { dalAdi(it) }
        a.yaz(
            "kunye", "Kaynak bilgileri hazır", AdimDurumu.TAMAM,
            listOfNotNull(
                kunye.baslik,
                kunye.muellif,
                when {
                    dalAdi != null -> if (dalOtomatik) "$dalAdi (otomatik)" else dalAdi
                    kunye.dalOnerisi != null -> "Dalı belirlenmemiş · öneri: ${dalAdi(kunye.dalOnerisi!!)}"
                    else -> "Dalı belirlenmemiş"
                },
                tr.mehaz.app.AramaSuzgeci.dilAdi(dil.kod).takeIf { dil.kod != "tr" },
            ).joinToString(" · "),
        )
        val toplam = icerik.sayfalar.size
        a.yaz("yaz", "Kütüphaneye yazılıyor", AdimDurumu.SURUYOR, "0/${sayi(toplam)} sayfa", 0f)
        val kitap = BelgeKitabi(
            baslik = kunye.baslik, muellif = kunye.muellif, dil = dil.yazi, dal = kunye.dal, dalOtomatik = dalOtomatik,
            kaynakTuru = kaynakTuru, kaynakAdi = ad, icerik = icerik,
            metinSurumu = metinSurumu, kurtce = dil.kurtce || depo?.dil == "ku", depoYolu = depo?.yol,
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
                ekrana(son = true) { eklenen = EklenenBelge(sonuc.id, sonuc.baslik, null, null, false, null, dil.kod, kaynakTuru) }
            }
            else -> {
                a.yaz("yaz", "Kütüphaneye eklendi", AdimDurumu.TAMAM, "${sayi(sonuc.sayfaSayisi)} sayfa")
                // 3.0.0 (K76): Arapça kitaplar da Araştır'da aranır.
                a.yaz("dizin", "Arama dizini arka planda hazırlanıyor", AdimDurumu.TAMAM, "Bitince kitap Araştır'da aranabilir olur.")
                ekrana(son = true) {
                    eklenen = EklenenBelge(sonuc.id, sonuc.baslik, kunye.muellif, kunye.dal, dalOtomatik, kunye.dalOnerisi, dil.kod, kaynakTuru)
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
        if (!calisiyor && duraklatilan == null) {
            parolayiBirak()
            sonuclar = emptyList()
            aktif = null
            durum = IceAktarmaDurumu.Bos
            adimlar = emptyList()
            eklenen = null
            dosyaAdi = null
        }
    }

    private const val ETIKET = "MehazIceAktarma"
}
