package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.OcrSatiri
import tr.mehaz.app.core.pdf.Yazi

/**
 * Karışık (Türkçe + Arapça) sayfada satır başına motor seçimi (3.0.0, K76). Waraqa'nın alfabesinde Türkçe harfler
 * (ç, ğ, ı, ş, İ) yoktur; Waraqa'nın Latin harfle okuduğu satır Türkçe sayılır ve Tesseract'a (Türkçe) verilir.
 */
object KarmaKarar {
    /** Satırdaki Arapça harf payı (Arapça + Latin harfler içinde); harf yoksa 0. */
    fun arapPayi(metin: String): Float {
        var arap = 0
        var latin = 0
        metin.codePoints().forEach { c -> if (Yazi.arapHarfMi(c)) arap++ else if (Yazi.latinHarfMi(c)) latin++ }
        return if (arap + latin == 0) 0f else arap.toFloat() / (arap + latin)
    }

    /** Waraqa'nın okuduğu satır Latin yazılı mı (Tesseract'a gidecek). */
    fun latinSatirMi(metin: String): Boolean {
        var latin = 0
        metin.codePoints().forEach { c -> if (Yazi.latinHarfMi(c)) latin++ }
        return latin >= 2 && arapPayi(metin) < 0.5f
    }

    /** Waraqa'nın bu güvenin (0–100) altında Arapça okuduğu satır, karışık sayfada yanlış okunmuş Türkçe olabilir. */
    const val GUVENLI_ARAPCA = 85f

    /** Sayfa yalnız Türkçe mi: Latin satırlar var, güvenilir (en az dört harfli) Arapça satır yok. */
    fun turkceSayfaMi(satirlar: List<OcrSatiri>): Boolean {
        if (satirlar.count { latinSatirMi(it.metin) } < 3) return false
        return satirlar.none { s ->
            !latinSatirMi(s.metin) && s.guven >= GUVENLI_ARAPCA && s.metin.codePoints().filter { Yazi.arapHarfMi(it) }.count() >= 4
        }
    }
}
