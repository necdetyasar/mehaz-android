package tr.mehaz.app.kutuphane

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.database.kitap.KitapDosyasiHatasi
import java.io.File
import java.io.IOException

/** PDF şifreli; açmak için parola gerekir. */
class SifreliPdf : Exception("Şifreli PDF")

/**
 * PDF'in metin katmanını Android'in kendi PDF motoruyla (PdfRenderer, API 35 metin okuma) sayfa sayfa okur
 * (2.4.0, K73; PLAN 8.1/8.3). Ek kütüphane yok, ağ yok. Taranmış sayfada metin katmanı olmadığından boş metin döner;
 * OCR sonraki pakette. Arapça metnin sırası telefonda denenecek (8.1 denemesi).
 */
object PdfMetni {

    fun sayfaSayisi(dosya: File): Int = ac(dosya) { it.pageCount }

    /** Her sayfanın metni (satırlar \n ile). [ilerleme] okunan sayfa sayısıyla çağrılır. */
    fun oku(dosya: File, iptalMi: () -> Boolean, ilerleme: (okunan: Int, toplam: Int) -> Unit): List<String> = ac(dosya) { r ->
        val toplam = r.pageCount
        val sonuc = ArrayList<String>(toplam)
        for (i in 0 until toplam) {
            if (iptalMi()) throw IptalEdildi()
            val sayfa = r.openPage(i)
            try {
                val metin = runCatching { sayfa.textContents.joinToString("\n") { it.text } }.getOrDefault("")
                sonuc += metin
            } finally {
                sayfa.close()
            }
            if (i % 5 == 4 || i == toplam - 1) ilerleme(i + 1, toplam)
        }
        sonuc
    }

    private fun <T> ac(dosya: File, blok: (PdfRenderer) -> T): T {
        val pfd = ParcelFileDescriptor.open(dosya, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val r = try {
                PdfRenderer(pfd)
            } catch (e: SecurityException) {
                throw SifreliPdf()
            } catch (e: IOException) {
                throw KitapDosyasiHatasi("PDF açılamadı; dosya bozuk ya da desteklenmeyen biçimde olabilir.")
            }
            try {
                return blok(r)
            } finally {
                r.close()
            }
        } finally {
            pfd.close()
        }
    }
}
