package tr.mehaz.app.kutuphane

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Eklenen PDF'in özgün dosyası (Paket B, K75; PLAN 8.4 "Özgün PDF sayfası görünümü"). OCR'lı sayfayı özgün
 * görüntüsüyle karşılaştırmak için uygulamanın özel klasöründe saklanır (dosya özetiyle adlandırılır); kitap
 * silinince silinir. Yedeğe girmez (kitap dosyası); yedekten dönen kitapta özgün sayfa, aynı PDF yeniden seçilince bağlanır
 * (3.0.0, 11.6: kitap güncelse yeniden okunmaz, yalnız dosya saklanır; okuyucu o zamana dek "Özgün dosya yok" der).
 */
object OzgunPdf {
    private const val ETIKET = "MehazOzgunPdf"

    private fun klasor(app: Context) = File(app.filesDir, "ozgun")

    fun dosya(app: Context, sha: String): File? = File(klasor(app), "$sha.pdf").takeIf { it.isFile }

    /** [kaynak] geçici kopyadan saklar; zaten varsa dokunmaz. Yer yoksa ya da kopya olmazsa sessizce vazgeçer. */
    fun sakla(app: Context, sha: String, kaynak: File) {
        if (!sha.matches(Regex("^[0-9a-f]{64}$"))) return
        val d = klasor(app).apply { mkdirs() }
        val hedef = File(d, "$sha.pdf")
        if (hedef.isFile && hedef.length() == kaynak.length()) return
        try {
            if (d.usableSpace < kaynak.length() * 2) return
            val gecici = File(d, "$sha.tmp")
            kaynak.copyTo(gecici, overwrite = true)
            if (!gecici.renameTo(hedef)) gecici.delete()
        } catch (e: Exception) {
            Log.w(ETIKET, "Özgün PDF saklanamadı", e)
        }
    }

    fun sil(app: Context, sha: String) {
        if (!sha.matches(Regex("^[0-9a-f]{64}$"))) return
        File(klasor(app), "$sha.pdf").delete()
    }
}
