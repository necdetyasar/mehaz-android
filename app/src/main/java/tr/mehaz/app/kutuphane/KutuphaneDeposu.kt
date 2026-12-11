package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import java.io.File

/**
 * `library.db` bağlantısı (uygulama boyunca tek). İlk kullanımda açılır ve şema güncellenir;
 * yükseltme öncesi yedek `files/yedek/` altına yazılır (Görev 2.2a geçiş kuralı).
 * Ana iş parçacığında çağrılmamalıdır (dosya işi yapar).
 */
object KutuphaneDeposu {
    @Volatile private var acik: Veritabani? = null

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
}
