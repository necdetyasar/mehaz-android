package tr.mehaz.app.okuyucu

import java.io.File
import java.io.IOException

/**
 * Okuyucu durumu (ayarlar, yer imleri, vurgular, notlar): uygulamanın özel klasöründe tek JSON dosyası.
 * Son okunan sayfa Görev 2.3'ten beri veritabanındadır (`position`); ayar ve işaretler Görev 2.4'te
 * veritabanına geçiş (migration) ile taşınır, kaybolmaz.
 *
 * - Yazma atomiktir: önce geçici dosya, sonra yeniden adlandırma; yarım dosya kalmaz.
 * - Okunamayan veya doğrulamadan geçemeyen dosya silinmez: üzerine yazılmadan önce
 *   `durum.json.bozuk-<zaman>` olarak saklanır (CLAUDE.md: kullanıcı verisini kaybetme).
 */
class OkuyucuDurumDeposu(klasor: File, private val saat: () -> Long = System::currentTimeMillis) {
    private val klasor = klasor.apply { mkdirs() }
    private val dosya = File(this.klasor, "durum.json")
    private val gecici = File(this.klasor, "durum.json.yeni")

    /** Bozuk dosya yedeklenemediyse üzerine yazılmaz. */
    private var yazmaKapali = false

    @Synchronized
    fun oku(): String? {
        // Yarıda kalmış bir yazmanın geçici dosyası asıl dosyaya dokunmaz; atılır.
        if (gecici.exists()) gecici.delete()
        if (!dosya.exists()) return null
        val gecerli = try {
            Kopru.kayitliDurum(dosya.readText(Charsets.UTF_8))
        } catch (e: IOException) {
            null
        }
        if (gecerli == null) yedekle()
        return gecerli
    }

    /** [json] önceden [Kopru.durum] ile doğrulanmış olmalıdır. Başarısızsa false. */
    @Synchronized
    fun yaz(json: String): Boolean = if (yazmaKapali) false else try {
        gecici.writeText(json, Charsets.UTF_8)
        if (!gecici.renameTo(dosya)) throw IOException("yeniden adlandırılamadı")
        true
    } catch (e: IOException) {
        gecici.delete()
        false
    }

    private fun yedekle() {
        val yedek = File(klasor, "durum.json.bozuk-${saat()}")
        if (!dosya.renameTo(yedek)) {
            // Yeniden adlandırılamazsa kopyala; asıl dosya yine de yerinde kalır.
            try {
                dosya.copyTo(yedek, overwrite = true)
                dosya.delete()
            } catch (e: IOException) {
                // Kopyalanamadıysa dosyaya dokunulmaz ve üzerine yazılmaz.
                yazmaKapali = true
            }
        }
    }
}
