package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.Kitaplik
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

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

    /** Konum kaydı gibi küçük yazmalar; okuyucu kapansa da iş yarıda kalmaz. */
    val yazici: ExecutorService = Executors.newSingleThreadExecutor()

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
