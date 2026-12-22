package tr.mehaz.app.kutuphane

import android.content.Context
import android.util.Log
import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrDuzeni
import tr.mehaz.app.core.pdf.OcrSatiri
import tr.mehaz.app.core.pdf.waraqa.KarmaKarar
import tr.mehaz.app.core.pdf.waraqa.SayfaDuzeltici
import tr.mehaz.app.core.pdf.waraqa.Waraqa
import tr.mehaz.app.core.pdf.waraqa.WaraqaOnnx
import java.io.Closeable
import java.io.File

/** Başka iş parçacığından kesilebilen okuma. */
fun interface Durdurulabilir { fun durdur() }

/**
 * Sayfa ya da satır görüntüsünü okuyan OCR motoru (3.0.0, K76). Dile göre seçilir ([ac]):
 * - Türkçe: Tesseract (Türkçe).
 * - Arapça: Waraqa (ONNX; satır bulucu + satır okuyucu). Açılamazsa Tesseract (Arapça).
 * - Karışık: Waraqa satırları bulur ve okur; Latin yazılı satır Tesseract'a (Türkçe) verilir.
 * Hiçbiri metin uydurmaz; sonuç "OCR – kontrol edilmedi" sayılır. İş parçacığı güvenli değildir.
 */
interface OcrOkuyucu : Closeable, Durdurulabilir {
    val dil: String
    /** Hangi motor (kayıt ve "Örnek sayfa dene" için): "tesseract", "waraqa", "waraqa+tesseract". */
    val motorAdi: String
    fun oku(g: GriGoruntu, tekSatir: Boolean = false): List<OcrSatiri>
    /** Süren okumayı keser (başka iş parçacığından); motor sonra yeniden kullanılmaz, kapatılır. */
    override fun durdur()

    companion object {
        private const val ETIKET = "MehazOcr"

        fun ac(context: Context, dil: String): OcrOkuyucu? {
            if (dil == OcrDuzeni.TURKCE) return OcrMotoru.ac(context, dil)?.let { TurkceOkuyucu(it) }
            val wq = WaraqaMotoru.ac(context)
            if (wq == null) {
                Log.w(ETIKET, "Waraqa açılamadı; Tesseract ile devam")
                return OcrMotoru.ac(context, dil)
            }
            if (dil == OcrDuzeni.ARAPCA) return WaraqaOkuyucu(wq, dil)
            val tess = OcrMotoru.ac(context, OcrDuzeni.TURKCE)
            if (tess == null) {
                wq.close()
                return OcrMotoru.ac(context, dil)
            }
            return KarmaOkuyucu(wq, tess, dil)
        }
    }
}

/** Türkçe sayfa: zemin, eğiklik ve bükülme düzeltilir, sonra Tesseract okur (3.0.2). */
class TurkceOkuyucu(private val tess: OcrMotoru) : OcrOkuyucu by tess {
    override fun oku(g: GriGoruntu, tekSatir: Boolean): List<OcrSatiri> =
        tess.oku(if (tekSatir) g else SayfaDuzeltici.duzelt(g), tekSatir)
}

/** Waraqa ile yalnız Arapça okuma. */
class WaraqaOkuyucu(private val wq: Waraqa, override val dil: String) : OcrOkuyucu {
    override val motorAdi = "waraqa"

    override fun oku(g: GriGoruntu, tekSatir: Boolean): List<OcrSatiri> {
        if (tekSatir) {
            val t = wq.satir(g)
            return if (t.metin.isEmpty()) emptyList()
            else listOf(OcrSatiri(t.metin, t.guven * 100f, 0, 0, g.genislik, g.yukseklik))
        }
        return wq.ocrSatirlari(wq.sayfa(g))
    }

    override fun durdur() = wq.durdur()
    override fun close() = wq.close()
}

/**
 * Dili bilinmeyen ya da karışık sayfa: Arapça satır Waraqa'dan, Latin yazılı satır Tesseract'tan (Türkçe). Güvenilir
 * tek Arapça satırı olmayan sayfa Türkçedir: bütünü Tesseract ile okunur, araya yanlış Arapça harf girmez (3.0.2).
 */
class KarmaOkuyucu(private val wq: Waraqa, private val tess: OcrMotoru, override val dil: String) : OcrOkuyucu {
    override val motorAdi = "waraqa+tesseract"

    override fun oku(g: GriGoruntu, tekSatir: Boolean): List<OcrSatiri> {
        if (tekSatir) {
            val t = wq.satir(g)
            if (t.metin.isNotEmpty() && !KarmaKarar.latinSatirMi(t.metin)) {
                return listOf(OcrSatiri(t.metin, t.guven * 100f, 0, 0, g.genislik, g.yukseklik))
            }
            return tess.oku(g, tekSatir = true)
        }
        val s = wq.sayfa(g)
        val arap = wq.ocrSatirlari(s)
        if (KarmaKarar.turkceSayfaMi(arap)) return tess.oku(s.goruntu)
        val latinVar = arap.any { KarmaKarar.latinSatirMi(it.metin) }
        return arap.mapIndexed { i, satir ->
            if (!KarmaKarar.latinSatirMi(satir.metin)) {
                // Güveni düşük "Arapça" satır Türkçe olabilir: Tesseract emin biçimde Latin okursa o alınır.
                if (!latinVar || satir.guven >= KarmaKarar.GUVENLI_ARAPCA) return@mapIndexed satir
                val t = tess.oku(wq.satirGoruntusu(s, i), tekSatir = true)
                val metin = t.joinToString(" ") { it.metin }
                val guven = if (t.isEmpty()) 0f else t.map { it.guven }.average().toFloat()
                if (guven >= 70f && KarmaKarar.latinSatirMi(metin)) satir.copy(metin = metin, guven = guven) else satir
            } else {
                val t = tess.oku(wq.satirGoruntusu(s, i), tekSatir = true)
                if (t.isEmpty()) satir.copy(metin = "", guven = 0f)
                else satir.copy(
                    metin = t.joinToString(" ") { it.metin },
                    guven = t.map { it.guven }.average().toFloat(),
                )
            }
        }
    }

    override fun durdur() {
        wq.durdur()
        tess.durdur()
    }

    override fun close() {
        wq.close()
        tess.close()
    }
}

/**
 * Waraqa model dosyalarını (APK varlıkları: assets/waraqa) uygulamanın özel klasörüne bir kez kopyalar ve açar.
 * Kopya özeti (SHA-256) denetlenir; tutmazsa motor açılmaz.
 */
object WaraqaMotoru {
    private const val ETIKET = "MehazWaraqa"
    private val DOSYALAR = listOf(WaraqaOnnx.Dosya.OKUYUCU_INT8, WaraqaOnnx.Dosya.SATIR_BULUCU)

    fun klasor(context: Context) = File(context.filesDir, "waraqa")

    fun ac(context: Context): Waraqa? = try {
        val k = hazirla(context)
        val isSayisi = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        Waraqa(WaraqaOnnx.ac(File(k, WaraqaOnnx.Dosya.OKUYUCU_INT8.ad), File(k, WaraqaOnnx.Dosya.SATIR_BULUCU.ad), isSayisi, ozetDenetle = false))
    } catch (e: Throwable) {
        Log.e(ETIKET, "Waraqa açılamadı", e)
        null
    }

    @Synchronized
    private fun hazirla(context: Context): File {
        val k = klasor(context).apply { mkdirs() }
        val isaret = File(k, "veri.txt")
        val kimlik = DOSYALAR.joinToString(",") { it.ozet }
        if (isaret.isFile && isaret.readText() == kimlik && DOSYALAR.all { File(k, it.ad).isFile }) return k
        isaret.delete()
        for (d in DOSYALAR) {
            val gecici = File(k, "${d.ad}.tmp")
            context.assets.open("waraqa/${d.ad}").use { g -> gecici.outputStream().use { g.copyTo(it) } }
            if (WaraqaOnnx.ozet(gecici) != d.ozet) {
                gecici.delete()
                throw WaraqaOnnx.ModelHatasi("${d.ad} özeti tutmadı")
            }
            val f = File(k, d.ad)
            f.delete()
            if (!gecici.renameTo(f)) throw java.io.IOException("${d.ad} kopyalanamadı")
        }
        isaret.writeText(kimlik)
        return k
    }
}
