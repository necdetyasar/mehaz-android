package tr.mehaz.app.kutuphane

import android.content.Context
import android.util.Log
import com.googlecode.tesseract.android.TessBaseAPI
import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrSatiri
import java.io.File

/**
 * Tesseract OCR motoru (Paket B, K75): Tesseract4Android 4.9.0 + tessdata_fast (Türkçe, Arapça). Ağ yok; dil verisi
 * APK'nın içindedir (assets/tessdata) ve ilk kullanımda uygulamanın özel klasörüne kopyalanır (motor dosya yolu ister).
 * Motor yalnız sayfadaki yazıyı okur; metin üretmez, çıktısı "OCR – kontrol edilmedi" sayılır.
 * İş parçacığı güvenli değildir: tek iş parçacığında kullanılır, işi bitince [close].
 */
class OcrMotoru private constructor(private val api: TessBaseAPI, override val dil: String) : OcrOkuyucu {

    override val motorAdi = "tesseract"

    /**
     * Görüntüdeki satırlar. [tekSatir]: görüntü tek bir satırdır (okunamayan satırın kırpılmış bölgesi).
     * Döner: satırlar (metin, güven, kutu, paragraf başı).
     */
    override fun oku(g: GriGoruntu, tekSatir: Boolean): List<OcrSatiri> {
        if (durdu) return emptyList()
        api.setPageSegMode(if (tekSatir) TessBaseAPI.PageSegMode.PSM_SINGLE_LINE else TessBaseAPI.PageSegMode.PSM_AUTO)
        api.setImage(g.piksel, g.genislik, g.yukseklik, 1, g.genislik)
        // Tanıma getHOCRText ile çalıştırılır ([durdur] yalnız bu yolla keser); sonuçlar yineleyiciden satır satır okunur.
        api.getHOCRText(0) ?: return emptyList()
        val sonuc = ArrayList<OcrSatiri>()
        val it = api.resultIterator ?: return emptyList()
        try {
            it.begin()
            do {
                val metin = it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE) ?: continue
                val r = it.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                sonuc += OcrSatiri(
                    metin = metin.trim(),
                    guven = it.confidence(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE),
                    sol = r.left, ust = r.top, sag = r.right, alt = r.bottom,
                    paragrafBasi = it.isAtBeginningOf(TessBaseAPI.PageIteratorLevel.RIL_PARA),
                )
            } while (it.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
        } finally {
            it.delete()
            api.clear()
        }
        return sonuc
    }

    /** Sürmekte olan tanımayı keser (başka iş parçacığından çağrılabilir). */
    override fun durdur() {
        durdu = true
        runCatching { api.stop() }
    }

    @Volatile private var durdu = false

    override fun close() = api.recycle()

    companion object {
        private const val ETIKET = "MehazOcr"
        private val DILLER = listOf("tur", "ara")

        /** Dil verisini (gerekirse) kopyalar ve motoru [dil] ile ("tur", "ara", "tur+ara") açar. Açılamazsa null. */
        fun ac(context: Context, dil: String): OcrMotoru? {
            val kok = File(context.filesDir, "tesseract")
            try {
                veriyiHazirla(context, File(kok, "tessdata"))
            } catch (e: Exception) {
                Log.e(ETIKET, "OCR dil verisi hazırlanamadı", e)
                return null
            }
            return try {
                val api = TessBaseAPI()
                if (!api.init(kok.absolutePath, dil, TessBaseAPI.OEM_LSTM_ONLY)) {
                    api.recycle()
                    null
                } else {
                    // Sözlük düzeltmesi kapalı değil; yalnız boşlukların korunması istenir (Arapçada kelime arası).
                    api.setVariable("preserve_interword_spaces", "1")
                    OcrMotoru(api, dil)
                }
            } catch (e: Throwable) {
                // Yerel kütüphane yüklenemedi ya da bellek yetmedi.
                Log.e(ETIKET, "OCR motoru açılamadı", e)
                null
            }
        }

        /** Dil verisinin kimliği (tessdata_fast commit'i, app/build.gradle.kts ile aynı); değişince yeniden kopyalanır. */
        private const val VERI_KIMLIGI = "tessdata_fast 87416418657359cb625c412a48b6e1d6d41c29bd"

        /** Varlıklardaki dil dosyalarını kopyalar; yarım kopya .tmp ile, tamamlanma işaret dosyasıyla anlaşılır. */
        @Synchronized
        private fun veriyiHazirla(context: Context, hedef: File) {
            hedef.mkdirs()
            val isaret = File(hedef, "veri.txt")
            if (isaret.isFile && isaret.readText() == VERI_KIMLIGI && DILLER.all { File(hedef, "$it.traineddata").isFile }) return
            isaret.delete()
            for (d in DILLER) {
                val ad = "$d.traineddata"
                val gecici = File(hedef, "$ad.tmp")
                context.assets.open("tessdata/$ad").use { g -> gecici.outputStream().use { g.copyTo(it) } }
                val f = File(hedef, ad)
                f.delete()
                if (!gecici.renameTo(f)) throw java.io.IOException("$ad kopyalanamadı")
            }
            isaret.writeText(VERI_KIMLIGI)
        }
    }
}
