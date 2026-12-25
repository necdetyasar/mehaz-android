package tr.mehaz.app.kutuphane

import tr.mehaz.app.core.database.kitap.Bicimler
import java.util.Locale

/** Eklenen dosyanın türünü tanır (Android'e bağlı değildir; birim testi var). */
internal object DosyaTanima {
    /** Dosyanın türü: önce içerik imzası (%PDF), sonra adın uzantısı, sonra MIME; tanınmazsa null. */
    fun bul(ilkBaytlar: ByteArray, ad: String?, mime: String?): DosyaTuru? {
        if (ilkBaytlar.size >= 5 && String(ilkBaytlar, 0, 5, Charsets.ISO_8859_1) == "%PDF-") return DosyaTuru.PDF
        val uzanti = ad?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        val bas8 = String(ilkBaytlar, 0, minOf(ilkBaytlar.size, 64), Charsets.ISO_8859_1)
        // Görüntü imzaları: JPEG, PNG, WebP, HEIF/AVIF.
        if (ilkBaytlar.size >= 12) {
            val b0 = ilkBaytlar[0].toInt() and 255
            val b1 = ilkBaytlar[1].toInt() and 255
            val b2 = ilkBaytlar[2].toInt() and 255
            if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return DosyaTuru.GORSEL
            if (bas8.startsWith("\u0089PNG")) return DosyaTuru.GORSEL
            if (bas8.startsWith("RIFF") && bas8.substring(8, 12) == "WEBP") return DosyaTuru.GORSEL
            if (bas8.substring(4, 8) == "ftyp" && bas8.substring(8, 12) in setOf("heic", "heix", "mif1", "msf1", "avif", "hevc")) return DosyaTuru.GORSEL
        }
        // Zip: EPUB (ilk girdi "mimetype" = application/epub+zip) ya da DOCX.
        if (bas8.startsWith("PK\u0003\u0004")) {
            if (uzanti == "epub" || bas8.contains("application/epub+zip") || mime == "application/epub+zip") return DosyaTuru.EPUB
            if (uzanti == "docx" || mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document") return DosyaTuru.DOCX
            return null
        }
        if (Bicimler.openItiMi(String(ilkBaytlar, Charsets.UTF_8))) return DosyaTuru.OPENITI
        if (tr.mehaz.app.core.database.kitap.SamileDosyasi.samileMi(String(ilkBaytlar, Charsets.UTF_8))) return DosyaTuru.SAMILE
        when (uzanti) {
            "jpg", "jpeg", "png", "webp", "heic", "heif" -> return DosyaTuru.GORSEL
            "pdf" -> return DosyaTuru.PDF
            "html", "htm" -> return DosyaTuru.MEHAZ
            "md", "markdown" -> return DosyaTuru.MD
            "txt", "text" -> return DosyaTuru.TXT
        }
        when (mime?.lowercase(Locale.ROOT)) {
            "application/pdf" -> return DosyaTuru.PDF
            "text/html" -> return DosyaTuru.MEHAZ
            "text/markdown", "text/x-markdown" -> return DosyaTuru.MD
            "text/plain" -> return DosyaTuru.TXT
            "application/epub+zip" -> return DosyaTuru.EPUB
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> return DosyaTuru.DOCX
        }
        if (mime?.startsWith("image/") == true) return DosyaTuru.GORSEL
        val bas = String(ilkBaytlar, Charsets.ISO_8859_1).trimStart().lowercase(Locale.ROOT)
        if (bas.startsWith("<!doctype html") || bas.startsWith("<html")) return DosyaTuru.MEHAZ
        return null
    }
}
