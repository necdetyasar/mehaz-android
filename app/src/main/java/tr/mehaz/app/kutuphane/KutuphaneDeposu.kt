package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.Kitaplik
import tr.mehaz.app.core.database.kitap.OkuyucuVerisi
import tr.mehaz.app.okuyucu.OkuyucuDurumDeposu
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

    /** Yazılmayı bekleyen son okuyucu durumu (ayar, yer imi, vurgu, not); yalnız sonuncusu tutulur. */
    private var bekleyenDurum: String? = null

    /**
     * Okuyucunun ayar ve işaretlerini veritabanına yazar (Görev 2.4). Konum gibi: yazılamazsa bellekte
     * bekler ve yeniden denenir; arka arkaya gelen kayıtlarda yalnız sonuncusu yazılır.
     */
    fun durumYaz(context: Context, durumJson: String) {
        val app = context.applicationContext
        synchronized(bekleyenKonum) {
            bekleyenDurum = durumJson
            if (bosaltmaPlanli) return
            bosaltmaPlanli = true
        }
        yazici.execute { bosalt(app) }
    }

    /**
     * Okuyucuya gidecek kayıtlı durum. Yazılmayı bekleyen varsa o (en yenisi); yoksa veritabanındaki.
     * Eski sürümlerin `durum.json` dosyası varsa önce bir kez veritabanına taşınır ([OkuyucuDurumDeposu]).
     * [yazici] iş parçacığında çağrılmalıdır (yazmalarla aynı sıra).
     */
    fun okuyucuDurumuOku(app: Context, eskiDosya: OkuyucuDurumDeposu): String {
        synchronized(bekleyenKonum) { bekleyenDurum }?.let { return it }
        val veri = OkuyucuVerisi(okuma(app))
        eskiDosya.oku()?.let { eski ->
            // Taşınamazsa hata yukarı gider: okuyucu bu oturumda ayar ve işaret yazmaz (eksik veriyle
            // açılıp varsayılanları kaydetmesin); dosya yerinde kalır, sonraki açılışta yeniden denenir.
            val (y, v) = veri.dosyadanTasi(eski)
            eskiDosya.tasindi()
            Log.i("KutuphaneDeposu", "Eski okuyucu dosyası veritabanına taşındı: $y yer imi, $v vurgu")
        }
        return veri.oku()
    }

    /**
     * "Tüm verileri sıfırla" onaylanınca: önce yer imi, vurgu, not, ayar ve son okunan sayfaların bir kopyası
     * `files/yedek/okuyucu-sifirlama-<zaman>.json` dosyasına yazılır (CLAUDE.md: kullanıcı verisini kaybetme);
     * sonra son okunan sayfalar silinir (referans okuyucu `doReset` gibi: kitaplar kapakla açılır).
     * Yer imi, vurgu, not ve ayarları okuyucunun gönderdiği boş durum siler. [yazici] iş parçacığında çalışır;
     * sıfırlama kaydından önce sıraya girer. Kopya alınamazsa hiçbir şey silinmez, false döner.
     */
    fun sifirlamayaHazirla(app: Context): Boolean = try {
        val v = okuma(app)
        val durum = synchronized(bekleyenKonum) { bekleyenDurum } ?: OkuyucuVerisi(v).oku()
        val konumlar = LinkedHashMap<String, Any?>()
        v.sorgu("SELECT book_id, page_no FROM position ORDER BY book_id") { konumlar[it.metin(0) ?: ""] = it.int(1) }
        synchronized(bekleyenKonum) { bekleyenKonum.forEach { (k, n) -> konumlar[k] = n } }
        val json = "{\"durum\":$durum,\"konumlar\":${tr.mehaz.app.core.database.MiniJson.yaz(konumlar)}}"
        val klasor = File(app.filesDir, "yedek").apply { mkdirs() }
        val hedef = File(klasor, "okuyucu-sifirlama-${System.currentTimeMillis()}.json")
        val gecici = File(klasor, hedef.name + ".yaziliyor")
        gecici.writeText(json, Charsets.UTF_8)
        if (!gecici.renameTo(hedef)) throw java.io.IOException("yedek yerine taşınamadı")
        synchronized(bekleyenKonum) { bekleyenKonum.clear() }
        v.calistir("DELETE FROM position")
        true
    } catch (t: Throwable) {
        Log.e("KutuphaneDeposu", "Sıfırlama yedeği yazılamadı", t)
        false
    }

    /**
     * Defterim'de silme öncesi: okuyucunun yazılmayı bekleyen durumu önce yazılır; yoksa sonra yazılınca
     * silinen kayıt geri gelirdi. [yazici] iş parçacığında çağrılmalıdır. Yazılamazsa hata yukarı gider.
     */
    fun bekleyenDurumuYaz(app: Context) {
        val durum = synchronized(bekleyenKonum) { bekleyenDurum } ?: return
        OkuyucuVerisi(okuma(app)).yaz(durum)
        synchronized(bekleyenKonum) { if (bekleyenDurum === durum) bekleyenDurum = null }
    }

    /**
     * Yedek almadan önce (Görev 4.2): okuyucunun bekleyen kaydı ve son sayfalar hemen yazılır. [yazici]
     * iş parçacığında çağrılmalıdır. Yazılamazsa hata yukarı gider (yedek eksik alınmasın).
     */
    fun bekleyenleriYaz(app: Context) {
        bekleyenDurumuYaz(app)
        val isler = synchronized(bekleyenKonum) { LinkedHashMap(bekleyenKonum) }
        for ((id, no) in isler) {
            kitaplik(app).konumKaydet(id, no)
            synchronized(bekleyenKonum) { if (bekleyenKonum[id] == no) bekleyenKonum.remove(id) }
        }
    }

    private fun bosalt(app: Context) {
        val isler = synchronized(bekleyenKonum) { LinkedHashMap(bekleyenKonum) }
        var kalanVar = false
        val durum = synchronized(bekleyenKonum) { bekleyenDurum }
        if (durum != null) {
            val tamam = try {
                OkuyucuVerisi(okuma(app)).yaz(durum)
                true
            } catch (t: Throwable) {
                Log.w("KutuphaneDeposu", "Okuyucu kaydı şimdi yazılamadı; yeniden denenecek", t)
                false
            }
            synchronized(bekleyenKonum) {
                if (tamam && bekleyenDurum === durum) bekleyenDurum = null
                if (!tamam) kalanVar = true
            }
        }
        for ((id, no) in isler) {
            val tamam = try {
                kitaplik(app).konumKaydet(id, no)
                true
            } catch (t: Throwable) {
                Log.w("KutuphaneDeposu", "Son sayfa şimdi yazılamadı; yeniden denenecek", t)
                false
            }
            synchronized(bekleyenKonum) {
                // Bu arada daha yeni bir sayfa geldiyse o kalır.
                if (tamam && bekleyenKonum[id] == no) bekleyenKonum.remove(id)
                if (!tamam) kalanVar = true
            }
        }
        synchronized(bekleyenKonum) {
            if (kalanVar || bekleyenKonum.isNotEmpty() || bekleyenDurum != null) {
                yazici.schedule({ bosalt(app) }, if (kalanVar) 3L else 0L, TimeUnit.SECONDS)
            } else {
                bosaltmaPlanli = false
            }
        }
    }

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
