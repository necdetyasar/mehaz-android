package tr.mehaz.app.okuyucu

import java.io.File
import java.io.IOException

/**
 * Eski sürümlerin (Görev 2.1–2.3) okuyucu dosyası `files/okuyucu/durum.json`: ayarlar, yer imleri,
 * vurgular, notlar. Görev 2.4'ten beri bunlar `library.db`'dedir; bu sınıf yalnız eski dosyayı bir kez
 * okuyup taşımaya yarar. Dosya silinmez: taşınınca `durum.json.tasindi-<zaman>` adıyla yedek kalır.
 *
 * Okunamayan veya doğrulamadan geçemeyen dosya silinmez: `durum.json.bozuk-<zaman>` olarak saklanır
 * (CLAUDE.md: kullanıcı verisini kaybetme).
 */
class OkuyucuDurumDeposu(klasor: File, private val saat: () -> Long = System::currentTimeMillis) {
    private val klasor = klasor.apply { mkdirs() }
    private val dosya = File(this.klasor, "durum.json")
    private val gecici = File(this.klasor, "durum.json.yeni")

    /** Taşınmamış eski dosya varsa doğrulanmış içeriği; yoksa veya bozuksa null. */
    @Synchronized
    fun oku(): String? {
        // Yarıda kalmış bir yazmanın geçici dosyası asıl dosyaya dokunmaz; atılır.
        if (gecici.exists()) gecici.delete()
        if (!dosya.exists()) return null
        val gecerli = try {
            Kopru.kayitliDurum(dosya.readText(Charsets.UTF_8))
        } catch (e: IOException) {
            // Geçici okuma hatası: dosya bozuk sayılmaz, yerinde kalır; sonraki açılışta yeniden denenir.
            return null
        }
        if (gecerli == null) kenaraKoy("bozuk")
        return gecerli
    }

    /** İçerik veritabanına taşındı: dosya yedek adıyla kenara konur, bir daha taşınmaz. */
    @Synchronized
    fun tasindi() = kenaraKoy("tasindi")

    private fun kenaraKoy(ek: String) {
        val yedek = File(klasor, "durum.json.$ek-${saat()}")
        if (!dosya.renameTo(yedek)) {
            // Yeniden adlandırılamazsa kopyala; kopyalanamazsa dosyaya dokunulmaz.
            try {
                dosya.copyTo(yedek, overwrite = true)
                dosya.delete()
            } catch (e: IOException) {
                Unit
            }
        }
    }
}
