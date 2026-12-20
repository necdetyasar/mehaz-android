package tr.mehaz.app.core.pdf

/**
 * pdfium JNI köprüsü (mehaz_pdf_jni.c). Doğrudan kullanılmaz; [PdfBelgesi] tek kilitle sarar.
 * Android'de kütüphaneler APK'dan yüklenir; birim testinde yolları sistem özellikleri verir.
 */
internal object PdfYerel {
    @Volatile private var hazir = false

    @Synchronized
    fun yukleGerekirse() {
        if (hazir) return
        val kopru = System.getProperty("mehaz.pdf.kopru")
        val pdfiumYolu = System.getProperty("mehaz.pdfium")
        val hata = if (kopru != null && pdfiumYolu != null) {
            System.load(kopru)
            yukle(pdfiumYolu)
        } else {
            // Önce pdfium uygulamanın kendi ad alanına yüklenir; dlopen aynı adla onu bulur
            // (sistemdeki PdfRenderer'ın pdfium'u uygulamaya açık değildir, karışmaz).
            System.loadLibrary("pdfium")
            System.loadLibrary("mehaz_pdf")
            yukle("libpdfium.so")
        }
        if (hata != null) throw UnsatisfiedLinkError("pdfium yüklenemedi: $hata")
        hazir = true
    }

    @JvmStatic external fun yukle(yol: String): String?
    @JvmStatic external fun ac(yol: String, parola: String?, hata: IntArray): Long
    @JvmStatic external fun kapat(belge: Long)
    @JvmStatic external fun sayfaSayisi(belge: Long): Int
    @JvmStatic external fun glifler(belge: Long, sayfa: Int): Array<Any?>?
    @JvmStatic external fun sayfaEtiketi(belge: Long, sayfa: Int): String?
    @JvmStatic external fun yerImleri(belge: Long): Array<Any?>?
    @JvmStatic external fun goruntu(belge: Long, sayfa: Int, olcek: Float, sol: Int, ust: Int, gen: Int, yuk: Int): ByteArray?
    @JvmStatic external fun sayfaBoyutu(belge: Long, sayfa: Int): FloatArray?
}
