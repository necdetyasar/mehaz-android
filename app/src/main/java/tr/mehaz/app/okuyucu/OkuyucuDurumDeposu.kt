package tr.mehaz.app.okuyucu

import android.content.Context
import android.util.AtomicFile
import java.io.File

/**
 * Okuyucu durumu (ayarlar, son sayfa, yer imleri, vurgular, notlar).
 * Görev 2.1'de uygulamanın özel klasöründe tek JSON dosyasıdır; Görev 2.2'de veritabanına
 * geçiş (migration) ile taşınır, kaybolmaz. Yazma atomiktir: yarım dosya kalmaz.
 */
class OkuyucuDurumDeposu(context: Context) {
    private val dosya = AtomicFile(File(File(context.filesDir, "okuyucu").apply { mkdirs() }, "durum.json"))

    @Synchronized
    fun oku(): String? = try {
        if (dosya.baseFile.exists()) Kopru.kayitliDurum(dosya.readFully().toString(Charsets.UTF_8)) else null
    } catch (e: java.io.IOException) {
        null
    }

    /** [json] önceden [Kopru.durum] ile doğrulanmış olmalıdır. */
    @Synchronized
    fun yaz(json: String) {
        val akis = try {
            dosya.startWrite()
        } catch (e: java.io.IOException) {
            return
        }
        try {
            akis.write(json.toByteArray(Charsets.UTF_8))
            dosya.finishWrite(akis)
        } catch (e: java.io.IOException) {
            dosya.failWrite(akis)
        }
    }
}
