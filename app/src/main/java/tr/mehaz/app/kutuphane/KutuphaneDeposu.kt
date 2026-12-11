package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.Kitaplik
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
 * beklemeden sayfa okur. Son konum da [okuma] bağlantısından, [yazici] iş parçacığında yazılır.
 */
object KutuphaneDeposu {
    @Volatile private var acik: Veritabani? = null
    @Volatile private var okumaAcik: Veritabani? = null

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

    private fun bosalt(app: Context) {
        val isler = synchronized(bekleyenKonum) { LinkedHashMap(bekleyenKonum) }
        var kalanVar = false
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
            if (kalanVar || bekleyenKonum.isNotEmpty()) {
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

    fun kitaplik(context: Context): Kitaplik = Kitaplik(okuma(context))
}
