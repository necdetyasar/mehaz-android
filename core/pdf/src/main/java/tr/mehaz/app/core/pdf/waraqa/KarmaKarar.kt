package tr.mehaz.app.core.pdf.waraqa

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
}
