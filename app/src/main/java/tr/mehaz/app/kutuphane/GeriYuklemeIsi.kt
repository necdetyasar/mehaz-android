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
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.database.yedek.GeriYukleme
import tr.mehaz.app.core.database.yedek.Yedek
import tr.mehaz.app.core.database.yedek.YedekHatasi
import tr.mehaz.app.core.database.yedek.YedekManifesti
import tr.mehaz.app.core.database.yedek.YedekSayilari
import java.io.File
import java.util.concurrent.Executors

/** Yedekten geri yükle bölümünün durumu (Görev 4.2b). */
sealed interface GeriYuklemeDurumu {
    data object Bos : GeriYuklemeDurumu
    data class Calisiyor(val asama: String, val islenen: Long, val toplam: Long) : GeriYuklemeDurumu
    /** Deneme gösterimi: hiçbir şey değişmedi; kullanıcı onaylarsa uygulanır. */
    data class Onizleme(
        val manifest: YedekManifesti,
        val plan: GeriYukleme.Plan,
        val ayarDegisecek: Boolean,
        /** Önceki deneme gösteriminden sonra veri değişti; bu yeni plandır, yeniden onay gerekir. */
        val degisti: Boolean = false,
    ) : GeriYuklemeDurumu
    data class Bitti(val sayilar: YedekSayilari, val oncekiKopya: String, val ayarlarYazilamadi: Boolean, val orijinalEksik: Boolean = false) : GeriYuklemeDurumu
    data class Hata(val mesaj: String) : GeriYuklemeDurumu
    data object Iptal : GeriYuklemeDurumu
}

/**
 * Yedekten geri yükleme (VERI.md "Yedek"): seçilen dosya baştan sona okunup doğrulanır (kopyası alınmaz), eski şemadaysa kopyada yükseltilir ve deneme gösterimi hazırlanır. Kullanıcı onaylayınca mevcut
 * veritabanının kopyası `files/yedek/` altına alınır, sonra değişiklik tek işlemde yapılır; tam yedekte en son telefonda
 * olmayan orijinal dosyalar alınır. Ağ kullanılmaz.
 */
object GeriYuklemeIsi {
    var durum: GeriYuklemeDurumu by mutableStateOf(GeriYuklemeDurumu.Bos)
        private set

    val calisiyor: Boolean get() = durum is GeriYuklemeDurumu.Calisiyor

    @Volatile private var iptalIstendi = false
    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())
    @Volatile private var acik: Yedek.AcilmisYedek? = null
    @Volatile private var kaynak: Uri? = null

    private fun yaz(d: GeriYuklemeDurumu) = ana.post { durum = d }
    private fun klasor(app: Context) = File(app.cacheDir, "geri-yukleme")

    fun iptal() {
        iptalIstendi = true
    }

    /** Deneme gösteriminden vazgeç veya sonucu kapat: geçici dosyalar silinir, hiçbir şey değişmez. */
    fun kapat(context: Context) {
        if (calisiyor) return
        val app = context.applicationContext
        durum = GeriYuklemeDurumu.Bos
        isci.execute {
            acik = null
            klasor(app).deleteRecursively()
        }
    }

    /** Dosyayı denetler ve deneme gösterimini hazırlar. */
    fun ac(context: Context, uri: Uri) {
        if (calisiyor) return
        val app = context.applicationContext
        if (IceAktarma.mesgul || YedekIsi.calisiyor) {
            durum = GeriYuklemeDurumu.Hata("Başka iş sürüyor; bitince dene.")
            return
        }
        iptalIstendi = false
        durum = GeriYuklemeDurumu.Calisiyor(DOGRULAMA, 0, 0)
        isci.execute {
            val k = klasor(app)
            try {
                acik = null
                k.deleteRecursively()
                k.mkdirs()
                val toplam = app.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
                } ?: 0L
                val girdi = app.contentResolver.openInputStream(uri) ?: throw YedekHatasi("Dosya açılamadı.")
                val y = girdi.use { g ->
                    Yedek.ac(g, File(k, "acik"), { iptalIstendi }, bosYer = { app.cacheDir.usableSpace }, boyut = toplam) { i ->
                        yaz(GeriYuklemeDurumu.Calisiyor(i.asama, i.islenen, i.toplam))
                    }
                }
                if (iptalIstendi) throw IptalEdildi()
                yaz(GeriYuklemeDurumu.Calisiyor("Deneme gösterimi hazırlanıyor", 0, 0))
                val gelecek = OzgunDosya.yedektenGelecekler(app, y.manifest)
                val ekYer = y.manifest.dosyalar.sumOf { if (it.yol in gelecek) it.boyut else 0L }
                val g = GeriYukleme(KutuphaneDeposu.vt(app))
                g.hazirla(y.vt)
                val plan = KutuphaneDeposu.yazici.submit(
                    java.util.concurrent.Callable {
                        KutuphaneDeposu.bekleyenleriYaz(app)
                        g.plan(y.vt, y.manifest.kapsam).let { it.copy(gerekenYer = it.gerekenYer + ekYer) }
                    },
                ).get()
                if (iptalIstendi) throw IptalEdildi()
                acik = y
                kaynak = uri
                yaz(GeriYuklemeDurumu.Onizleme(y.manifest, plan, AyarYedegi.farkliMi(app, y.ayarlarJson)))
            } catch (e: Throwable) {
                k.deleteRecursively()
                yaz(hata(e, "Yedek açılamadı"))
            }
        }
    }

    /** Deneme gösterimi onaylandı: önce mevcut verinin kopyası, sonra tek işlemde değiştirme. */
    fun uygula(context: Context) {
        val d = durum as? GeriYuklemeDurumu.Onizleme ?: return
        val app = context.applicationContext
        if (IceAktarma.mesgul || YedekIsi.calisiyor) {
            durum = GeriYuklemeDurumu.Hata("Başka iş sürüyor; bitince dene.")
            return
        }
        iptalIstendi = false
        durum = GeriYuklemeDurumu.Calisiyor("Şimdiki verinin kopyası alınıyor, sonra yedek uygulanıyor", 0, 0)
        isci.execute {
            val y = acik
            var sakla = false
            try {
                if (y == null) throw YedekHatasi("Süre doldu; dosyayı yeniden seç.")
                val vt = KutuphaneDeposu.vt(app)
                val yer = vt.dosya?.parentFile?.usableSpace ?: Long.MAX_VALUE
                if (yer < d.plan.gerekenYer) {
                    throw YedekHatasi("Yer yetmiyor: ${d.plan.gerekenYer / 1048576 + 1} MB gerekir. Hiçbir veri değişmedi.")
                }
                val damga = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())
                val onceki = File(File(app.filesDir, "yedek"), "geri-yukleme-oncesi-$damga.db")
                // Okuyucunun yazmalarıyla aynı sırada: bekleyen kayıt önce yazılır, araya yazma girmez.
                val sayilar = KutuphaneDeposu.yazici.submit(
                    java.util.concurrent.Callable {
                        KutuphaneDeposu.bekleyenleriYaz(app)
                        GeriYukleme(vt).uygula(y.vt, y.manifest.kapsam, onceki, onaylanan = d.plan)
                    },
                ).get()
                // Kütüphane geri geldi; ayarlar yazılamazsa bu ayrıca bildirilir (kütüphane geri alınmaz).
                val ayarHatasi = runCatching { AyarYedegi.uygula(app, y.ayarlarJson) }
                    .onFailure { Log.e(ETIKET, "Ayarlar geri yüklenemedi", it) }
                    .isFailure
                Sistem.olay(app, "GERI_YUKLENDI", mapOf("tam" to if (y.manifest.kapsam == tr.mehaz.app.core.database.yedek.YedekKapsami.TAM) 1L else 0L))
                val orijinalEksik = runCatching { orijinalleriAl(app, y.manifest) }.onFailure { Log.e(ETIKET, "Orijinal dosyalar alınamadı", it) }.isFailure
                Sistem.eskiKopyalariSil(app)
                yaz(GeriYuklemeDurumu.Bitti(sayilar, "files/yedek/${onceki.name}", ayarHatasi, orijinalEksik))
            } catch (e: Throwable) {
                val degisti = (e as? java.util.concurrent.ExecutionException)?.cause as? GeriYukleme.PlanDegisti
                if (degisti != null && y != null) {
                    // Bu arada veri değişti: hiçbir şey yapılmadı; yeni deneme gösterimi yeniden onaya sunulur.
                    sakla = true
                    yaz(GeriYuklemeDurumu.Onizleme(y.manifest, degisti.yeni.copy(gerekenYer = d.plan.gerekenYer), AyarYedegi.farkliMi(app, y.ayarlarJson), degisti = true))
                } else {
                    val h = hata(e, "Yedek uygulanamadı")
                    if (h is GeriYuklemeDurumu.Hata) Sistem.olay(app, "GERI_YUKLEME_HATASI")
                    yaz(h)
                }
            } finally {
                if (!sakla) {
                    acik = null
                    klasor(app).deleteRecursively()
                }
                // Raflar, Defterim, kütüphane özeti ve arama dizini yeni veriyle.
                Kitaplar.yenile(app)
                Defterim.yenile(app)
                EskiSorular.yenile(app)
                IceAktarma.ozetiYenile(app)
                tr.mehaz.app.dizin.Dizinler.degisti(app)
            }
        }
    }

    private fun orijinalleriAl(app: Context, m: YedekManifesti) {
        val gelecek = OzgunDosya.yedektenGelecekler(app, m)
        if (gelecek.isEmpty()) return
        try {
            val girdi = kaynak?.let { app.contentResolver.openInputStream(it) } ?: throw YedekHatasi("Yedek dosyası yeniden açılamadı.")
            val n = girdi.use { g ->
                Yedek.ekleriAl(g, m, bosYer = { app.filesDir.usableSpace }, ilerleme = { i -> yaz(GeriYuklemeDurumu.Calisiyor(i.asama, i.islenen, i.toplam)) }) { gelecek[it.yol] }
            }
            if (n < gelecek.size) throw YedekHatasi("Orijinal dosyaların hepsi alınamadı.")
        } finally {
            OzgunDosya.eksikFotograflariSil(gelecek)
        }
    }

    private fun hata(e: Throwable, baslik: String): GeriYuklemeDurumu {
        val k = (e as? java.util.concurrent.ExecutionException)?.cause ?: e
        return when (k) {
            is IptalEdildi -> GeriYuklemeDurumu.Iptal
            is YedekHatasi -> GeriYuklemeDurumu.Hata(k.message ?: "$baslik.")
            is tr.mehaz.app.core.database.SemaYeniHatasi ->
                GeriYuklemeDurumu.Hata("Yedek daha yeni bir sürümden; uygulamayı güncelle.")
            else -> {
                Log.e(ETIKET, baslik, k)
                GeriYuklemeDurumu.Hata("$baslik. Hiçbir veri değişmedi.")
            }
        }
    }

    /** Yalnız bu aşamada vazgeçilebilir. */
    const val DOGRULAMA = "Yedek doğrulanıyor"
    private const val ETIKET = "MehazGeriYukleme"
}
