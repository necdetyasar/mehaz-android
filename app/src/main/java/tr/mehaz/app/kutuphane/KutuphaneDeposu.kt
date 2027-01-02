package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.SqliteHatasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.Kitaplik
import tr.mehaz.app.core.database.kitap.OkuyucuVerisi
import java.io.File
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * `library.db` bağlantıları (uygulama boyunca). İlk kullanımda açılır ve şema güncellenir;
 * yükseltme öncesi yedek `files/yedek/` altına yazılır (Görev 2.2a geçiş kuralı).
 * Ana iş parçacığında çağrılmamalıdır (dosya işi yapar).
 *
 * İki bağlantı vardır (Görev 2.3): [vt] içe aktarma ve kitap bilgisi düzenleme içindir; [okuma]
 * okuyucu ve raflar içindir. İçe aktarma bir kitabı yazarken (uzun işlem) okuyucu WAL sayesinde
 * beklemeden sayfa okur. Son konum ile okuyucunun ayar, yer imi, vurgu ve notları (Görev 2.4) da [okuma]
 * bağlantısından, [yazici] iş parçacığında yazılır.
 */
object KutuphaneDeposu {
    @Volatile private var acik: Veritabani? = null
    @Volatile private var okumaAcik: Veritabani? = null
    @Volatile private var aramaAcik: Veritabani? = null

    /** Konum kaydı gibi küçük yazmalar ve raf listesi okuması; okuyucu kapansa da iş yarıda kalmaz. */
    val yazici: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()

    /** Yazılmayı bekleyen son konumlar (kitap → sayfa no). Her kitap için yalnız sonuncusu tutulur. */
    private val bekleyenKonum = LinkedHashMap<String, Int>()
    private var bosaltmaPlanli = false

    /**
     * Son okunan sayfayı kaydeder. İçe aktarma bir kitabı yazarken (veritabanı yazmaya kilitli) yazma
     * başarısız olursa konum kaybolmaz: bellekte bekler ve birkaç saniye sonra yeniden denenir.
     * Sık sayfa çevirmede kuyruk birikmez; her kitap için yalnız son sayfa yazılır.
     */
    fun konumYaz(context: Context, kitapId: String, sayfaNo: Int) {
        val app = context.applicationContext
        synchronized(bekleyenKonum) {
            bekleyenKonum[kitapId] = sayfaNo
            if (bosaltmaPlanli) return
            bosaltmaPlanli = true
        }
        yazici.execute { bosalt(app) }
    }

    /** Henüz yazılamamış konum (okuyucu açılırken veritabanındakinden önce gelir). */
    fun bekleyenKonum(kitapId: String): Int? = synchronized(bekleyenKonum) { bekleyenKonum[kitapId] }

    /** Yazılmayı bekleyen okuyucu durumları (kitap → ayar, yer imi, vurgu, not); her kitabın yalnız sonuncusu, en yenisi en sonda. */
    private val bekleyenDurum = LinkedHashMap<String, String>()

    /** Yazmanın olmadığı ilk an; 0: sorun yok. Kullanıcı uyarıldıysa [uyarildi]. */
    private var olmayanBas = 0L
    private var uyarildi = false

    /**
     * Okuyucunun ayarlarını ve [kitap]ın işaretlerini veritabanına yazar (Görev 2.4; 4.3.0: yalnız o kitabınkileri, K106). Konum
     * gibi: yazılamazsa bellekte bekler ve yeniden denenir; arka arkaya gelen kayıtlarda yalnız sonuncusu yazılır.
     */
    fun durumYaz(context: Context, kitap: String, durumJson: String) {
        val app = context.applicationContext
        synchronized(bekleyenKonum) {
            bekleyenDurum.remove(kitap)
            bekleyenDurum[kitap] = durumJson
            if (bosaltmaPlanli) return
            bosaltmaPlanli = true
        }
        yazici.execute { bosalt(app) }
    }

    /**
     * Okuyucuya gidecek kayıtlı durum: ayarlar ve [kitap]ın işaretleri. Yazılmayı bekleyen varsa o (en yenisi); yoksa
     * veritabanındaki. [yazici] iş parçacığında çağrılmalıdır (yazmalarla aynı sıra).
     */
    fun okuyucuDurumuOku(app: Context, kitap: String): String {
        val (buKitap, sonDurum) = synchronized(bekleyenKonum) { bekleyenDurum[kitap] to bekleyenDurum.values.lastOrNull() }
        val taban = buKitap ?: OkuyucuVerisi(okuma(app)).oku(kitap)
        if (sonDurum == null || sonDurum === buKitap) return taban
        // Ayarlar bütün kitaplarındır: en son kaydedilen, başka kitapta bekliyor olabilir.
        val ayar = (MiniJson.oku(sonDurum) as? Map<*, *>)?.get("prefs") ?: return taban
        val m = LinkedHashMap<String, Any?>()
        (MiniJson.oku(taban) as Map<*, *>).forEach { (k, v) -> m[k as String] = v }
        m["prefs"] = ayar
        return MiniJson.yaz(m)
    }

    /**
     * "Tüm verileri sıfırla" onaylanınca: önce bütün kitapların yer imi, vurgu, not ve son sayfaları ile ayarların bir kopyası
     * `files/yedek/okuyucu-sifirlama-<zaman>.json` dosyasına yazılır (CLAUDE.md: kullanıcı verisini kaybetme); sonra hepsi
     * silinir. [yazici] iş parçacığında çalışır. Kopya alınamazsa hiçbir şey silinmez, false döner.
     */
    fun sifirlamayaHazirla(app: Context): Boolean = try {
        bekleyenleriYaz(app)
        val v = okuma(app)
        val konumlar = LinkedHashMap<String, Any?>()
        v.sorgu("SELECT book_id, page_no FROM position ORDER BY book_id") { konumlar[it.metin(0) ?: ""] = it.int(1) }
        val json = "{\"durum\":${OkuyucuVerisi(v).oku()},\"konumlar\":${MiniJson.yaz(konumlar)}}"
        val klasor = File(app.filesDir, "yedek").apply { mkdirs() }
        val hedef = File(klasor, "okuyucu-sifirlama-${System.currentTimeMillis()}.json")
        val gecici = File(klasor, hedef.name + ".yaziliyor")
        gecici.writeText(json, Charsets.UTF_8)
        if (!gecici.renameTo(hedef)) throw java.io.IOException("yedek yerine taşınamadı")
        OkuyucuVerisi(v).sifirla()
        true
    } catch (t: Throwable) {
        Log.e("KutuphaneDeposu", "Sıfırlama yapılamadı", t)
        false
    }

    /**
     * Defterim'de silme öncesi: okuyucunun yazılmayı bekleyen durumu önce yazılır; yoksa sonra yazılınca
     * silinen kayıt geri gelirdi. [yazici] iş parçacığında çağrılmalıdır. Yazılamazsa hata yukarı gider.
     */
    fun bekleyenDurumuYaz(app: Context) {
        for ((kitap, durum) in synchronized(bekleyenKonum) { LinkedHashMap(bekleyenDurum) }) durumuYaz(app, kitap, durum)
    }

    private fun durumuYaz(app: Context, kitap: String, durum: String) {
        OkuyucuVerisi(okuma(app)).yaz(durum, kitap)
        synchronized(bekleyenKonum) { if (bekleyenDurum[kitap] === durum) bekleyenDurum.remove(kitap) }
    }

    private fun konumuYaz(app: Context, kitap: String, no: Int) {
        kitaplik(app).konumKaydet(kitap, no)
        // Bu arada daha yeni bir sayfa geldiyse o kalır.
        synchronized(bekleyenKonum) { if (bekleyenKonum[kitap] == no) bekleyenKonum.remove(kitap) }
    }

    /**
     * Yedek almadan önce (Görev 4.2): okuyucunun bekleyen kaydı ve son sayfalar hemen yazılır. [yazici]
     * iş parçacığında çağrılmalıdır. Yazılamazsa hata yukarı gider (yedek eksik alınmasın).
     */
    fun bekleyenleriYaz(app: Context) {
        bekleyenDurumuYaz(app)
        for ((id, no) in synchronized(bekleyenKonum) { LinkedHashMap(bekleyenKonum) }) konumuYaz(app, id, no)
    }

    private fun bosalt(app: Context) {
        // Her kayıt ayrı denenir: biri yazılamazsa öbürleri beklemesin.
        var hata: Throwable? = null
        fun dene(is_: () -> Unit) {
            try { is_() } catch (t: Throwable) {
                Log.w("KutuphaneDeposu", "Okuyucu kaydı şimdi yazılamadı; yeniden denenecek", t)
                hata = hata ?: t
            }
        }
        for ((kitap, durum) in synchronized(bekleyenKonum) { LinkedHashMap(bekleyenDurum) }) dene { durumuYaz(app, kitap, durum) }
        for ((kitap, no) in synchronized(bekleyenKonum) { LinkedHashMap(bekleyenKonum) }) dene { konumuYaz(app, kitap, no) }
        bildir(app, hata)
        synchronized(bekleyenKonum) {
            if (hata != null || bekleyenKonum.isNotEmpty() || bekleyenDurum.isNotEmpty()) {
                yazici.schedule({ bosalt(app) }, if (hata != null) 3L else 0L, TimeUnit.SECONDS)
            } else {
                bosaltmaPlanli = false
            }
        }
    }

    /** Kayıt uzun süre yazılamazsa kullanıcı bir kez uyarılır (F12); içe aktarma sırasındaki kısa bekleme uyarı değildir. */
    private fun bildir(app: Context, hata: Throwable?) {
        if (hata == null) { olmayanBas = 0L; uyarildi = false; return }
        val simdi = android.os.SystemClock.elapsedRealtime()
        if (olmayanBas == 0L) olmayanBas = simdi
        val yerYok = (hata as? SqliteHatasi)?.birincilKod == YER_YOK
        if (uyarildi || !yerYok && simdi - olmayanBas < UYARI_SURESI) return
        uyarildi = true
        Sistem.olay(app, "KAYIT_BEKLIYOR")
        uyar(app, if (yerYok) "Telefonda yer yok; notlar kaydedilemedi." else "Notlar henüz kaydedilemedi; deneniyor.")
    }

    internal fun uyar(app: Context, mesaj: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(app, mesaj, android.widget.Toast.LENGTH_LONG).show() }
    }

    /** SQLITE_FULL. */
    private const val YER_YOK = 13
    private const val UYARI_SURESI = 20_000L

    fun vt(context: Context): Veritabani {
        acik?.let { return it }
        synchronized(this) {
            acik?.let { return it }
            val app = context.applicationContext
            val v = KutuphaneSemasi.ac(app.getDatabasePath(KutuphaneSemasi.DOSYA_ADI), File(app.filesDir, "yedek"))
            acik = v
            return v
        }
    }

    /** İkinci bağlantı; şema güncellemesi [vt] açılırken yapılmış olur. */
    fun okuma(context: Context): Veritabani {
        okumaAcik?.let { return it }
        synchronized(this) {
            okumaAcik?.let { return it }
            val app = context.applicationContext
            vt(app)
            val v = Veritabani.ac(app.getDatabasePath(KutuphaneSemasi.DOSYA_ADI))
            okumaAcik = v
            return v
        }
    }

    /** Araştır'daki Lafız araması için üçüncü bağlantı (Görev 3.2): arama okuyucuyu ve rafları bekletmez. */
    fun arama(context: Context): Veritabani {
        aramaAcik?.let { return it }
        synchronized(this) {
            aramaAcik?.let { return it }
            val app = context.applicationContext
            vt(app)
            val v = Veritabani.ac(app.getDatabasePath(KutuphaneSemasi.DOSYA_ADI))
            aramaAcik = v
            return v
        }
    }

    fun kitaplik(context: Context): Kitaplik = Kitaplik(okuma(context))
}
